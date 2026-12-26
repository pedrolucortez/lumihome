package com.personalcontrol.center.core.common

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Repeats the timer alert on the alarm stream until reset or the five-minute limit. */
@Singleton
class TimerAlarmPlayer @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var track: AudioTrack? = null
    private var timeout: Job? = null
    private val samples by lazy {
        val alert = ToneSynth.render(TonePreset.ALERT)
        alert.copyOf(alert.size + ToneSynth.SAMPLE_RATE * 650 / 1000)
    }

    fun start() = synchronized(lock) {
        stopLocked()
        var created: AudioTrack? = null
        try {
            val pcm = samples
            created = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder()
                    .setSampleRate(ToneSynth.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            check(created.write(pcm, 0, pcm.size) == pcm.size)
            check(created.setLoopPoints(0, pcm.size, -1) == AudioTrack.SUCCESS)
            created.play()
            track = created
            timeout = scope.launch {
                delay(5 * 60 * 1000L)
                synchronized(lock) { if (track === created) stopLocked() }
            }
        } catch (_: Exception) {
            runCatching { created?.release() }
        }
    }

    fun stop() = synchronized(lock) { stopLocked() }

    private fun stopLocked() {
        timeout?.cancel()
        timeout = null
        track?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        track = null
    }
}
