package com.personalcontrol.center.core.common

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Toca o som de cada [SoundEvent] conforme o tom escolhido em Ajustes → Sons.
 *
 * Sai pelo stream de notificação, então respeita o volume de notificação, o modo silencioso e o
 * Não Perturbe do aparelho. Pode ser chamado de qualquer thread; nunca bloqueia nem lança exceção.
 */
@Singleton
class NotificationTonePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    // Mantém referência para o som não ser coletado (e cortado) antes de terminar.
    private var currentTrack: AudioTrack? = null
    private var currentRingtone: Ringtone? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun play(event: SoundEvent) {
        scope.launch {
            val tone = runCatching { preferencesDataStore.preferences.first().toneFor(event) }
                .getOrDefault(event.defaultTone)
            playPreset(tone)
        }
    }

    /** Usado pela tela de Ajustes para ouvir um tom antes de escolher. */
    fun preview(preset: TonePreset) {
        scope.launch { playPreset(preset) }
    }

    private suspend fun playPreset(preset: TonePreset) {
        when (preset) {
            TonePreset.OFF -> Unit
            TonePreset.SYSTEM -> playSystemDefault()
            else -> playSynth(preset)
        }
    }

    private fun playSystemDefault() {
        runCatching {
            synchronized(lock) {
                stopCurrentLocked()
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
                ringtone.audioAttributes = attributes
                currentRingtone = ringtone
                ringtone.play()
            }
        }
    }

    private suspend fun playSynth(preset: TonePreset) {
        val pcm = ToneSynth.render(preset)
        if (pcm.isEmpty()) return
        val track = runCatching {
            synchronized(lock) {
                stopCurrentLocked()
                val format = AudioFormat.Builder()
                    .setSampleRate(ToneSynth.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val created = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                created.write(pcm, 0, pcm.size)
                currentTrack = created
                created.play()
                created
            }
        }.getOrNull() ?: return

        // Libera o AudioTrack depois que o tom acaba (ou já foi trocado por outro).
        delay(ToneSynth.durationMs(preset) + 250L)
        synchronized(lock) {
            if (currentTrack === track) currentTrack = null
        }
        runCatching { track.release() }
    }

    private fun stopCurrentLocked() {
        runCatching { currentRingtone?.stop() }
        currentRingtone = null
        currentTrack?.let { track ->
            runCatching {
                track.stop()
                track.release()
            }
        }
        currentTrack = null
    }
}
