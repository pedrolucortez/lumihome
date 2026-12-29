package com.personalcontrol.center.integrations.spotify

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.SpotifyDao
import com.personalcontrol.center.core.database.SpotifyPlaybackEntity
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.database.SyncStatusEntity
import com.personalcontrol.center.core.synchronization.SyncState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

object SpotifyArtworkResolver {
    fun normalizeArtworkUri(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("spotify:image:", ignoreCase = true) ->
                "https://i.scdn.co/image/${trimmed.removePrefix("spotify:image:")}"
            trimmed.startsWith("content://", ignoreCase = true) ||
                trimmed.startsWith("file://", ignoreCase = true) -> trimmed
            else -> null
        }
    }
}

/**
 * Direct Android MediaSession bridge for the installed Spotify app on the device.
 * Reads live track metadata, album art, progress, and playback state with zero polling,
 * and plays/pauses/skips audio directly on the phone speakers or Bluetooth (Free & Premium).
 */
@Singleton
class SpotifyLocalMediaBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val spotifyDao: SpotifyDao,
    private val syncStatusDao: SyncStatusDao,
    private val logger: AppLogger,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var activeController: MediaController? = null
    private var attachedCallback: MediaController.Callback? = null
    private val coverLock = Any()
    @Volatile private var lastTrackKey: String? = null
    @Volatile private var lastValidArtUrl: String? = null
    @Volatile private var lastBitmapSignature: Long = 0L

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun isSpotifyInstalled(): Boolean =
        context.packageManager.getLaunchIntentForPackage(SPOTIFY_PACKAGE) != null

    fun hasActiveSession(): Boolean = activeController?.packageName == SPOTIFY_PACKAGE

    fun openSpotifyApp(): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(SPOTIFY_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openNotificationAccessSettings(): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    @Synchronized
    fun onActiveControllersChanged(controllers: List<MediaController>) {
        val preferred = controllers.firstOrNull { it.packageName == SPOTIFY_PACKAGE }

        if (preferred?.sessionToken == activeController?.sessionToken && preferred != null) {
            persistControllerState(preferred)
            return
        }

        detachCurrent()
        activeController = preferred
        if (preferred != null) {
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    persistControllerState(preferred)
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    persistControllerState(preferred)
                }

                override fun onSessionDestroyed() {
                    detachCurrent()
                }
            }
            attachedCallback = cb
            preferred.registerCallback(cb)
            persistControllerState(preferred)
        }
    }

    @Synchronized
    fun detachCurrent() {
        val current = activeController
        val cb = attachedCallback
        if (current != null && cb != null) {
            runCatching { current.unregisterCallback(cb) }
        }
        activeController = null
        attachedCallback = null
    }

    fun seekTo(positionMs: Long): Result<Unit> {
        val controller = activeController?.takeIf { it.packageName == SPOTIFY_PACKAGE }
            ?: return Result.failure(IllegalStateException("Sessão do Spotify indisponível"))
        return runCatching { controller.transportControls.seekTo(positionMs.coerceAtLeast(0)) }
    }

    fun controlLocal(action: SpotifyControlAction): Result<Unit> {
        val controller = activeController?.takeIf { it.packageName == SPOTIFY_PACKAGE }
        if (controller != null) {
            return runCatching {
                when (action) {
                    SpotifyControlAction.PLAY -> controller.transportControls.play()
                    SpotifyControlAction.PAUSE -> controller.transportControls.pause()
                    SpotifyControlAction.NEXT -> controller.transportControls.skipToNext()
                    SpotifyControlAction.PREVIOUS -> controller.transportControls.skipToPrevious()
                }
            }
        }

        // Never dispatch a global media key event, which can wake YouTube or other media apps.
        return dispatchSpotifyMediaButton(action)
    }

    private fun dispatchSpotifyMediaButton(action: SpotifyControlAction): Result<Unit> {
        if (!isSpotifyInstalled()) {
            return Result.failure(IllegalStateException("Spotify não está instalado neste aparelho"))
        }

        val pm = context.packageManager
        val probe = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(SPOTIFY_PACKAGE)
        val receivers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryBroadcastReceivers(probe, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryBroadcastReceivers(probe, 0)
        }
        val info = receivers.firstOrNull()?.activityInfo
            ?: return Result.failure(IllegalStateException("Abra o Spotify para iniciar a reprodução"))

        val keyCode = when (action) {
            SpotifyControlAction.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
            SpotifyControlAction.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            SpotifyControlAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            SpotifyControlAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }

        val component = ComponentName(info.packageName, info.name)
        val now = SystemClock.uptimeMillis()
        return runCatching {
            val down = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                this.component = component
                setPackage(SPOTIFY_PACKAGE)
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            }
            val up = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                this.component = component
                setPackage(SPOTIFY_PACKAGE)
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            }
            context.sendBroadcast(down)
            context.sendBroadcast(up)
        }
    }

    private fun persistControllerState(controller: MediaController) {
        if (controller.packageName != SPOTIFY_PACKAGE) return
        val metadata = controller.metadata ?: return
        val state = controller.playbackState
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: "Spotify"
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val progressMs = state?.position?.coerceAtLeast(0L) ?: 0L
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING

        // Prioritize embedded Bitmap FIRST because Spotify often attaches a private
        // content:// URI alongside the full Bitmap inside MediaMetadata.
        val artBitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val rawUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

        val now = System.currentTimeMillis()
        scope.launch {
            val coverKey = "${controller.packageName}_${title}_$artist"
            val (resolvedArtUrl, coverReason) = resolveArtworkForTrack(coverKey, artBitmap, rawUri)
            logger.info("Spotify", "Capa para '$title': ${if (resolvedArtUrl != null) "OK ($coverReason)" else "sem capa ($coverReason)"}")
            spotifyDao.upsertPlayback(
                SpotifyPlaybackEntity(
                    id = 1,
                    trackId = coverKey,
                    trackName = title,
                    artistName = artist,
                    albumName = album,
                    albumArtUrl = resolvedArtUrl,
                    durationMs = durationMs,
                    progressMs = progressMs,
                    isPlaying = isPlaying,
                    deviceName = "Este aparelho",
                    deviceVolumePercent = null,
                    isPremiumAccount = true, // Local MediaSession always allows playback controls
                    syncedAt = now,
                ),
            )
            syncStatusDao.upsert(
                SyncStatusEntity(
                    serviceType = ServiceType.SPOTIFY.name,
                    state = SyncState.SYNCED.name,
                    authState = "LOCAL_MEDIA",
                    lastSyncedAt = now,
                    nextSyncAt = null,
                    lastError = null,
                    updatedAt = now,
                ),
            )
        }
    }

    private fun resolveArtworkForTrack(
        coverKey: String,
        artBitmap: Bitmap?,
        rawUri: String?,
    ): Pair<String?, String> = synchronized(coverLock) {
        if (coverKey != lastTrackKey) {
            lastTrackKey = coverKey
            lastValidArtUrl = null
            lastBitmapSignature = 0L
        }

        val existingValid = lastValidArtUrl?.takeIf(::isArtUrlStillValid)

        if (artBitmap != null && !artBitmap.isRecycled && artBitmap.width > 0 && artBitmap.height > 0) {
            val sig = computeBitmapSignature(artBitmap)
            if (sig != lastBitmapSignature || existingValid == null) {
                val saved = saveCoverToCache(coverKey, artBitmap)
                if (saved != null) {
                    lastBitmapSignature = sig
                    lastValidArtUrl = saved
                    return@synchronized saved to "bitmap ${artBitmap.width}x${artBitmap.height}"
                }
            } else {
                return@synchronized existingValid to "cache bitmap"
            }
        }

        val fallback = resolveFallbackUri(coverKey, rawUri)
        if (fallback != null) {
            // Avoid replacing an already saved valid bitmap for the same track with a potentially flaky URI
            if (existingValid == null || lastBitmapSignature == 0L) {
                lastValidArtUrl = fallback
                return@synchronized fallback to "fallback uri"
            }
            return@synchronized existingValid to "mantida capa bitmap"
        }

        return@synchronized existingValid to if (existingValid != null) "mantida capa anterior" else "indisponível"
    }

    private fun isArtUrlStillValid(url: String): Boolean {
        if (!url.startsWith("file://", ignoreCase = true)) return true
        val path = Uri.parse(url).path ?: return false
        val file = File(path)
        return file.exists() && file.length() > 0L
    }

    private fun computeBitmapSignature(bitmap: Bitmap): Long = runCatching {
        val w = bitmap.width
        val h = bitmap.height
        var sig = 17L
        sig = sig * 31L + w
        sig = sig * 31L + h
        sig = sig * 31L + bitmap.byteCount
        val points = arrayOf(
            0 to 0,
            w / 2 to h / 2,
            w / 4 to h / 4,
            (w * 3) / 4 to (h * 3) / 4,
            w / 2 to h / 4,
            w / 4 to h / 2,
            (w * 3) / 4 to h / 2,
            (w - 1).coerceAtLeast(0) to (h - 1).coerceAtLeast(0),
        )
        for ((x, y) in points) {
            sig = sig * 31L + bitmap.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1)).toLong()
        }
        sig
    }.getOrDefault(0L)

    private fun writeCoverAtomically(key: String, writer: (FileOutputStream) -> Boolean): String? = runCatching {
        val hash = key.hashCode()
        val stamp = System.currentTimeMillis()
        val tmpFile = File(context.cacheDir, "${COVER_PREFIX}${hash}_$stamp.tmp")
        val finalFile = File(context.cacheDir, "${COVER_PREFIX}${hash}_$stamp.jpg")
        val ok = FileOutputStream(tmpFile).use { out ->
            val wrote = writer(out)
            if (wrote) {
                out.flush()
                runCatching { out.fd.sync() }
            }
            wrote
        }
        if (!ok || tmpFile.length() == 0L) {
            tmpFile.delete()
            return null
        }
        if (!tmpFile.renameTo(finalFile)) {
            tmpFile.copyTo(finalFile, overwrite = true)
            tmpFile.delete()
        }
        pruneOldCovers(keepFile = finalFile)
        Uri.fromFile(finalFile).toString()
    }.onFailure {
        logger.warn("Spotify", "Falha ao salvar capa local: ${it.message}")
    }.getOrNull()

    private fun pruneOldCovers(keepFile: File) {
        runCatching {
            val now = System.currentTimeMillis()
            val dir = context.cacheDir
            dir.listFiles { f -> f.name.startsWith(COVER_PREFIX) && f.name.endsWith(".tmp") }
                ?.forEach { tmp -> if (now - tmp.lastModified() > 30_000L) tmp.delete() }

            val covers = dir.listFiles { f -> f.name.startsWith(COVER_PREFIX) && f.name.endsWith(".jpg") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            covers.drop(MAX_CACHED_COVERS).forEach { old ->
                if (old.absolutePath != keepFile.absolutePath) old.delete()
            }
        }
    }

    private fun resolveFallbackUri(key: String, rawUri: String?): String? {
        val normalized = SpotifyArtworkResolver.normalizeArtworkUri(rawUri) ?: return null
        if (normalized.startsWith("http://", ignoreCase = true) ||
            normalized.startsWith("https://", ignoreCase = true) ||
            normalized.startsWith("file://", ignoreCase = true)
        ) {
            return normalized
        }
        // Copy accessible content:// URI atomically into app cache so Coil never reads partial bytes
        if (normalized.startsWith("content://", ignoreCase = true)) {
            return runCatching {
                val bytes = context.contentResolver.openInputStream(Uri.parse(normalized))?.use { input ->
                    input.readBytes()
                } ?: return null
                if (bytes.isEmpty()) return null
                writeCoverAtomically(key) { out ->
                    out.write(bytes)
                    true
                }
            }.getOrNull()
        }
        return null
    }

    private fun saveCoverToCache(key: String, bitmap: Bitmap): String? =
        writeCoverAtomically(key) { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"
        private const val COVER_PREFIX = "spotify_cover_"
        private const val MAX_CACHED_COVERS = 4
    }
}
