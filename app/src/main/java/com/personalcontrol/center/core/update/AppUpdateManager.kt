package com.personalcontrol.center.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.personalcontrol.center.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    INSTALLING,
    NEEDS_PERMISSION,
    ERROR,
}

data class AppUpdateUiState(
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val availableRelease: AppReleaseManifest? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val lastCheckedAtMs: Long? = null,
    val autoUpdateEnabled: Boolean = true,
    val configured: Boolean = false,
    val bannerDismissedForVersion: Int? = null,
    val message: String? = null,
    val error: String? = null,
) {
    val showBanner: Boolean
        get() {
            val rel = availableRelease ?: return false
            if (bannerDismissedForVersion == rel.versionCode) return false
            return status == AppUpdateStatus.AVAILABLE ||
                status == AppUpdateStatus.DOWNLOADING ||
                status == AppUpdateStatus.VERIFYING ||
                status == AppUpdateStatus.READY_TO_INSTALL ||
                status == AppUpdateStatus.NEEDS_PERMISSION
        }
}

/**
 * Automatic OTA updater backed by MinIO S3 (bucket `apps`, prefix `lumihome/`).
 * Uses read-only SigV4 credentials injected from `.env` into `BuildConfig` at build time.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val checkMutex = Mutex()
    private val updatesDir = File(context.cacheDir, "updates")

    private val s3Config = S3Config(
        endpoint = BuildConfig.OTA_S3_ENDPOINT,
        region = BuildConfig.OTA_S3_REGION,
        bucket = BuildConfig.OTA_S3_BUCKET,
        prefix = BuildConfig.OTA_S3_PREFIX,
        accessKey = BuildConfig.OTA_S3_ACCESS_KEY,
        secretKey = BuildConfig.OTA_S3_SECRET_KEY,
    )

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private var autoLoopJob: Job? = null
    private var lastDownloadedApk: File? = null

    private val _state = MutableStateFlow(
        AppUpdateUiState(
            configured = s3Config.isConfigured,
            autoUpdateEnabled = prefs.getBoolean(KEY_AUTO_UPDATE, true),
            lastCheckedAtMs = prefs.getLong(KEY_LAST_CHECKED, 0L).takeIf { it > 0L },
        ),
    )
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    init {
        activeInstance = this
    }

    fun startAutoCheckLoop() {
        if (autoLoopJob?.isActive == true) return
        if (!s3Config.isConfigured) {
            Log.i(TAG, "OTA updater not configured (missing .env S3_READ_* values)")
            return
        }
        autoLoopJob = scope.launch {
            delay(STARTUP_CHECK_DELAY_MS)
            while (true) {
                runCatching {
                    checkForUpdates(
                        manual = false,
                        autoInstallIfFound = _state.value.autoUpdateEnabled,
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Auto update check failed: ${err.message}")
                }
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        _state.update { it.copy(autoUpdateEnabled = enabled) }
    }

    fun dismissBanner() {
        val code = _state.value.availableRelease?.versionCode ?: return
        _state.update { it.copy(bannerDismissedForVersion = code) }
    }

    fun checkForUpdatesAsync(manual: Boolean = true) {
        scope.launch {
            checkForUpdates(
                manual = manual,
                autoInstallIfFound = _state.value.autoUpdateEnabled,
            )
        }
    }

    fun installAvailableAsync() {
        val rel = _state.value.availableRelease ?: return
        scope.launch {
            val cached = apkFileFor(rel)
            if (cached.exists() && verifyFileSha256(cached, rel.sha256)) {
                installApk(cached)
            } else {
                downloadAndInstall(rel)
            }
        }
    }

    fun openInstallPermissionSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure { err ->
            Log.w(TAG, "Unable to open install permission settings: ${err.message}")
        }
    }

    suspend fun checkForUpdates(
        manual: Boolean = false,
        autoInstallIfFound: Boolean = _state.value.autoUpdateEnabled,
    ) = checkMutex.withLock {
        if (!s3Config.isConfigured) {
            _state.update {
                it.copy(
                    status = AppUpdateStatus.ERROR,
                    error = "Repositório MinIO não configurado neste build.",
                )
            }
            return@withLock
        }

        _state.update {
            it.copy(
                status = AppUpdateStatus.CHECKING,
                message = "Verificando atualizações…",
                error = null,
            )
        }

        val manifestKey = S3SigV4Signer.resolveObjectKey(s3Config.prefix, MANIFEST_NAME)
        val signed = S3SigV4Signer.signGet(s3Config, manifestKey)
        val fetchResult = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(signed.url).apply {
                    signed.headers.forEach { (k, v) -> header(k, v) }
                }.get().build()
                okHttpClient.newCall(request).execute().use { resp ->
                    val code = resp.code
                    val body = resp.body?.string().orEmpty()
                    code to body
                }
            }
        }

        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_CHECKED, now).apply()

        val (httpCode, rawBody) = fetchResult.getOrElse { err ->
            Log.w(TAG, "Failed to reach MinIO manifest: ${err.message}")
            _state.update {
                it.copy(
                    status = AppUpdateStatus.ERROR,
                    lastCheckedAtMs = now,
                    message = null,
                    error = if (manual) "Sem conexão com o servidor de atualizações." else null,
                )
            }
            return@withLock
        }

        if (httpCode == 404) {
            Log.i(TAG, "Manifest not published yet at $manifestKey (HTTP 404)")
            _state.update {
                it.copy(
                    status = AppUpdateStatus.UP_TO_DATE,
                    lastCheckedAtMs = now,
                    availableRelease = null,
                    message = "Nenhuma atualização publicada ainda (v${BuildConfig.VERSION_NAME}).",
                    error = null,
                )
            }
            return@withLock
        }

        if (httpCode !in 200..299) {
            Log.w(TAG, "Manifest fetch HTTP $httpCode for $manifestKey")
            _state.update {
                it.copy(
                    status = AppUpdateStatus.ERROR,
                    lastCheckedAtMs = now,
                    message = null,
                    error = "Falha ao consultar repositório (HTTP $httpCode).",
                )
            }
            return@withLock
        }

        val manifest = AppUpdateManifestParser.parse(rawBody)
        if (manifest == null) {
            Log.w(TAG, "Invalid manifest JSON at $manifestKey")
            _state.update {
                it.copy(
                    status = AppUpdateStatus.ERROR,
                    lastCheckedAtMs = now,
                    message = null,
                    error = "Manifesto de atualização inválido.",
                )
            }
            return@withLock
        }

        Log.i(
            TAG,
            "Checked MinIO manifest: remote=v${manifest.versionName} (${manifest.versionCode}), current=v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )

        if (!AppUpdateManifestParser.isNewer(manifest, BuildConfig.VERSION_CODE)) {
            _state.update {
                it.copy(
                    status = AppUpdateStatus.UP_TO_DATE,
                    lastCheckedAtMs = now,
                    availableRelease = null,
                    downloadProgress = 0f,
                    message = "Você já está na versão mais recente (v${BuildConfig.VERSION_NAME}).",
                    error = null,
                )
            }
            return@withLock
        }

        _state.update {
            it.copy(
                status = AppUpdateStatus.AVAILABLE,
                lastCheckedAtMs = now,
                availableRelease = manifest,
                bannerDismissedForVersion = if (manual) null else it.bannerDismissedForVersion,
                message = "Nova versão v${manifest.versionName} disponível.",
                error = null,
            )
        }

        if (autoInstallIfFound) {
            downloadAndInstallInternal(manifest)
        }
    }

    private suspend fun downloadAndInstall(manifest: AppReleaseManifest) = checkMutex.withLock {
        downloadAndInstallInternal(manifest)
    }

    private suspend fun downloadAndInstallInternal(manifest: AppReleaseManifest) {
        withContext(Dispatchers.IO) {
            updatesDir.mkdirs()
            val targetApk = apkFileFor(manifest)
            if (targetApk.exists() && verifyFileSha256(targetApk, manifest.sha256)) {
                Log.i(TAG, "Reusing verified cached APK ${targetApk.name}")
                lastDownloadedApk = targetApk
                installApk(targetApk)
                return@withContext
            }

            // Cleanup older cached APKs
            updatesDir.listFiles()?.forEach { file ->
                if (file.name != targetApk.name) runCatching { file.delete() }
            }

            val tmpFile = File(updatesDir, "${targetApk.name}.tmp")
            val apkKey = S3SigV4Signer.resolveObjectKey(s3Config.prefix, manifest.apkKey)
            val signed = S3SigV4Signer.signGet(s3Config, apkKey)

            _state.update {
                it.copy(
                    status = AppUpdateStatus.DOWNLOADING,
                    availableRelease = manifest,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = manifest.sizeBytes,
                    message = "Baixando v${manifest.versionName}…",
                    error = null,
                )
            }

            val downloadResult = runCatching {
                val request = Request.Builder().url(signed.url).apply {
                    signed.headers.forEach { (k, v) -> header(k, v) }
                }.get().build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} ao baixar atualização")
                    }
                    val body = resp.body ?: error("Resposta vazia do MinIO")
                    val total = if (body.contentLength() > 0L) body.contentLength() else manifest.sizeBytes
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastReportedPct = -1

                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    _state.update {
                                        it.copy(
                                            status = AppUpdateStatus.DOWNLOADING,
                                            downloadProgress = progress,
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                            message = "Baixando v${manifest.versionName} ($pct%)…",
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    val computedSha = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                    _state.update { it.copy(status = AppUpdateStatus.VERIFYING, message = "Verificando integridade…") }
                    if (manifest.sha256.isNotBlank() && !computedSha.equals(manifest.sha256, ignoreCase = true)) {
                        runCatching { tmpFile.delete() }
                        error("Falha na verificação de integridade (SHA-256 divergente).")
                    }
                    if (targetApk.exists()) targetApk.delete()
                    if (!tmpFile.renameTo(targetApk)) {
                        tmpFile.copyTo(targetApk, overwrite = true)
                        tmpFile.delete()
                    }
                    targetApk
                }
            }

            downloadResult.onSuccess { apk ->
                Log.i(TAG, "Downloaded and verified ${apk.name} (${apk.length()} bytes)")
                lastDownloadedApk = apk
                installApk(apk)
            }.onFailure { err ->
                Log.w(TAG, "Update download failed: ${err.message}")
                runCatching { tmpFile.delete() }
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.ERROR,
                        downloadProgress = 0f,
                        message = null,
                        error = err.message ?: "Falha ao baixar atualização.",
                    )
                }
            }
        }
    }

    private fun installApk(apkFile: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.update {
                it.copy(
                    status = AppUpdateStatus.NEEDS_PERMISSION,
                    downloadProgress = 1f,
                    message = "Permita que o Lumi Home instale atualizações para concluir.",
                    error = null,
                )
            }
            return
        }

        _state.update {
            it.copy(
                status = AppUpdateStatus.INSTALLING,
                downloadProgress = 1f,
                message = "Instalando atualização…",
                error = null,
            )
        }

        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FileInputStream(apkFile).use { input ->
                    session.openWrite("lumihome_update", 0L, apkFile.length()).use { out ->
                        input.copyTo(out, 64 * 1024)
                        session.fsync(out)
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val callbackIntent = Intent(context, AppUpdateInstallReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
            }
            Log.i(TAG, "Committed PackageInstaller session $sessionId for ${apkFile.name}")
        }.onFailure { err ->
            Log.w(TAG, "PackageInstaller commit failed: ${err.message}")
            _state.update {
                it.copy(
                    status = AppUpdateStatus.READY_TO_INSTALL,
                    message = "Atualização baixada. Toque em Instalar agora.",
                    error = err.message ?: "Não foi possível iniciar a instalação.",
                )
            }
        }
    }

    private fun apkFileFor(manifest: AppReleaseManifest): File =
        File(updatesDir, "lumihome-${manifest.versionCode}.apk")

    private fun verifyFileSha256(file: File, expectedSha256: String): Boolean {
        if (expectedSha256.isBlank()) return file.length() > 0L
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    digest.update(buf, 0, read)
                }
            }
            val computed = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            computed.equals(expectedSha256, ignoreCase = true)
        }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "AppUpdateManager"
        private const val PREFS_NAME = "lumi_app_update"
        private const val KEY_AUTO_UPDATE = "auto_update_enabled"
        private const val KEY_LAST_CHECKED = "last_checked_ms"
        private const val MANIFEST_NAME = "latest.json"
        private const val STARTUP_CHECK_DELAY_MS = 10_000L
        private const val CHECK_INTERVAL_MS = 3L * 60L * 60L * 1000L

        @Volatile private var activeInstance: AppUpdateManager? = null

        fun notifyInstallUserActionRequired() {
            activeInstance?._state?.update {
                it.copy(
                    status = AppUpdateStatus.READY_TO_INSTALL,
                    message = "Confirme a instalação na tela do Android.",
                    error = null,
                )
            }
        }

        fun notifyInstallSucceeded() {
            activeInstance?._state?.update {
                it.copy(
                    status = AppUpdateStatus.UP_TO_DATE,
                    availableRelease = null,
                    downloadProgress = 0f,
                    message = "Atualização instalada!",
                    error = null,
                )
            }
        }

        fun notifyInstallFailed(errorMsg: String) {
            activeInstance?._state?.update {
                it.copy(
                    status = AppUpdateStatus.READY_TO_INSTALL,
                    message = "Toque em Instalar agora para tentar novamente.",
                    error = errorMsg,
                )
            }
        }
    }
}
