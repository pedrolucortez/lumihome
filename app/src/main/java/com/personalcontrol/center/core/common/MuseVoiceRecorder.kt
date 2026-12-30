package com.personalcontrol.center.core.common

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

enum class VoiceRecorderPhase { IDLE, RECORDING, PROCESSING, ERROR }

data class VoiceRecorderUiState(
    val phase: VoiceRecorderPhase = VoiceRecorderPhase.IDLE,
    val level: Float = 0f,
    val elapsedMs: Long = 0L,
    val error: String? = null,
)

data class RecordedVoiceNote(
    val wavBytes: ByteArray,
    val durationMs: Long,
)

/** Pure JVM helpers for encoding 16-bit PCM microphone recordings into standard WAV audio. */
object WavAudioEncoder {
    const val SAMPLE_RATE_HZ = 16_000
    const val WAV_HEADER_BYTES = 44

    fun pcm16ToWav(
        pcmBytes: ByteArray,
        sampleRateHz: Int = SAMPLE_RATE_HZ,
        channels: Int = 1,
    ): ByteArray {
        val bitsPerSample = 16
        val byteRate = sampleRateHz * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize
        val header = ByteBuffer.allocate(WAV_HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".encodeToByteArray())
            putInt(chunkSize)
            put("WAVE".encodeToByteArray())
            put("fmt ".encodeToByteArray())
            putInt(16) // PCM fmt chunk size
            putShort(1.toShort()) // PCM format
            putShort(channels.toShort())
            putInt(sampleRateHz)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".encodeToByteArray())
            putInt(dataSize)
        }.array()

        return ByteArray(WAV_HEADER_BYTES + dataSize).also { out ->
            header.copyInto(out, 0)
            pcmBytes.copyInto(out, WAV_HEADER_BYTES)
        }
    }

    fun rmsLevelFromPcm16(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble() / Short.MAX_VALUE
            sumSq += s * s
        }
        val rms = sqrt(sumSq / count).toFloat()
        // Boost typical speech RMS (~0.02..0.28) into a responsive 0..1 waveform meter.
        return (rms * 4.5f).coerceIn(0f, 1f)
    }

    fun formatDuration(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Continuous microphone recorder using [AudioRecord] (16 kHz mono PCM16 -> WAV).
 * Never stops on silence or pauses while thinking — records strictly until [stopAndGetWav]
 * or [cancel] is called (with a 90s memory safety ceiling).
 */
class MuseVoiceRecorder {
    var state by mutableStateOf(VoiceRecorderUiState())
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recordJob: Job? = null
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var recordingFlag = false
    private val pcmStream = ByteArrayOutputStream()
    private val pcmLock = Any()
    private var startedAtMs: Long = 0L

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (recordingFlag || state.phase == VoiceRecorderPhase.RECORDING) return true
        val minBuf = AudioRecord.getMinBufferSize(
            WavAudioEncoder.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            state = VoiceRecorderUiState(phase = VoiceRecorderPhase.ERROR, error = "Microfone indisponível neste aparelho.")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, READ_CHUNK_SHORTS * 2 * 2)
        val recorder = try {
            createRecorder(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferSize)
                ?: createRecorder(MediaRecorder.AudioSource.MIC, bufferSize)
        } catch (_: SecurityException) {
            state = VoiceRecorderUiState(phase = VoiceRecorderPhase.ERROR, error = "Permita o uso do microfone para gravar áudio.")
            return false
        } catch (_: Exception) {
            null
        }
        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            state = VoiceRecorderUiState(phase = VoiceRecorderPhase.ERROR, error = "Não foi possível iniciar o gravador de voz.")
            return false
        }

        synchronized(pcmLock) { pcmStream.reset() }
        audioRecord = recorder
        recordingFlag = true
        startedAtMs = System.currentTimeMillis()
        state = VoiceRecorderUiState(phase = VoiceRecorderPhase.RECORDING, level = 0f, elapsedMs = 0L)

        try {
            recorder.startRecording()
        } catch (_: Exception) {
            recordingFlag = false
            runCatching { recorder.release() }
            audioRecord = null
            state = VoiceRecorderUiState(phase = VoiceRecorderPhase.ERROR, error = "Falha ao acessar o microfone.")
            return false
        }

        recordJob = scope.launch(Dispatchers.IO) {
            val shortBuf = ShortArray(READ_CHUNK_SHORTS)
            val byteBuf = ByteBuffer.allocate(READ_CHUNK_SHORTS * 2).order(ByteOrder.LITTLE_ENDIAN)
            var lastUiUpdateMs = 0L
            try {
                while (recordingFlag) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        byteBuf.clear()
                        for (i in 0 until read) {
                            byteBuf.putShort(shortBuf[i])
                        }
                        val bytesToWrite = read * 2
                        var totalBytes: Int
                        synchronized(pcmLock) {
                            pcmStream.write(byteBuf.array(), 0, bytesToWrite)
                            totalBytes = pcmStream.size()
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdateMs >= UI_UPDATE_INTERVAL_MS) {
                            lastUiUpdateMs = now
                            val level = WavAudioEncoder.rmsLevelFromPcm16(shortBuf, read)
                            val elapsed = (now - startedAtMs).coerceAtLeast(0L)
                            withContext(Dispatchers.Main.immediate) {
                                if (recordingFlag) {
                                    state = state.copy(level = level, elapsedMs = elapsed)
                                }
                            }
                        }
                        if (totalBytes >= MAX_PCM_BYTES) {
                            recordingFlag = false
                            break
                        }
                    } else if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
                        break
                    }
                }
            } catch (_: CancellationException) {
                // Cancelled cleanly
            } catch (_: Exception) {
                // Recorder stopped or interrupted
            }
        }
        return true
    }

    suspend fun stopAndGetWav(): RecordedVoiceNote? {
        if (!recordingFlag && recordJob == null) return null
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        state = state.copy(phase = VoiceRecorderPhase.PROCESSING, level = 0f, elapsedMs = elapsedMs)
        recordingFlag = false
        val rec = audioRecord
        audioRecord = null
        val job = recordJob
        recordJob = null

        withContext(Dispatchers.IO) {
            runCatching { rec?.stop() }
            runCatching { job?.join() }
            runCatching { rec?.release() }
        }

        val pcmBytes = synchronized(pcmLock) {
            pcmStream.toByteArray().also { pcmStream.reset() }
        }
        state = VoiceRecorderUiState(phase = VoiceRecorderPhase.IDLE)
        if (elapsedMs < MIN_DURATION_MS || pcmBytes.size < MIN_PCM_BYTES) {
            return null
        }
        val wav = withContext(Dispatchers.IO) {
            WavAudioEncoder.pcm16ToWav(pcmBytes, WavAudioEncoder.SAMPLE_RATE_HZ, 1)
        }
        return RecordedVoiceNote(wavBytes = wav, durationMs = elapsedMs)
    }

    fun cancel() {
        recordingFlag = false
        val rec = audioRecord
        audioRecord = null
        val job = recordJob
        recordJob = null
        job?.cancel()
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        synchronized(pcmLock) { pcmStream.reset() }
        state = VoiceRecorderUiState(phase = VoiceRecorderPhase.IDLE)
    }

    fun release() {
        cancel()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(source: Int, bufferSize: Int): AudioRecord? {
        val rec = AudioRecord(
            source,
            WavAudioEncoder.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        return if (rec.state == AudioRecord.STATE_INITIALIZED) {
            rec
        } else {
            runCatching { rec.release() }
            null
        }
    }

    companion object {
        private const val READ_CHUNK_SHORTS = 1_024 // 64 ms at 16 kHz
        private const val UI_UPDATE_INTERVAL_MS = 60L
        private const val MIN_DURATION_MS = 250L
        private const val MIN_PCM_BYTES = WavAudioEncoder.SAMPLE_RATE_HZ * 2 / 4 // 0.25 s
        private const val MAX_DURATION_SECONDS = 90
        private const val MAX_PCM_BYTES = WavAudioEncoder.SAMPLE_RATE_HZ * 2 * MAX_DURATION_SECONDS
    }
}
