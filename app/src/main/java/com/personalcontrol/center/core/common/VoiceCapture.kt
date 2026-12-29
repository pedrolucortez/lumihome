package com.personalcontrol.center.core.common

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class VoicePhase { IDLE, STARTING, LISTENING, PROCESSING, RESULT, ERROR }

/** Estado do ditado exibido pela tela de voz (orbe, texto ao vivo e botões). */
data class VoiceUiState(
    val phase: VoicePhase = VoicePhase.IDLE,
    /** Transcrição parcial enquanto a pessoa ainda fala. */
    val partial: String = "",
    /** Texto final reconhecido. */
    val text: String = "",
    /** Volume da voz de 0 a 1, para animar o orbe. */
    val level: Float = 0f,
    val error: String? = null,
)

/** Regras puras do ditado, separadas para poderem ser testadas sem o Android. */
object VoiceCaptureLogic {
    /** O reconhecedor informa o volume em dB (aprox. -2 a 10); converte para 0..1. */
    fun levelFromRms(rmsDb: Float): Float = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)

    fun combineSegments(accumulated: String, segment: String): String {
        val left = accumulated.trim()
        val right = segment.trim()
        return when {
            left.isEmpty() -> right
            right.isEmpty() -> left
            else -> "$left $right"
        }
    }

    fun isRecoverableInContinuous(code: Int): Boolean =
        code == SpeechRecognizer.ERROR_NO_MATCH ||
            code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
            code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
            code == SpeechRecognizer.ERROR_CLIENT ||
            code == SpeechRecognizer.ERROR_SERVER_DISCONNECTED

    fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi. Toque em tentar de novo e fale perto do microfone."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Toque em tentar de novo."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "O serviço de voz desconectou por inatividade. Tente novamente."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER,
        -> "Sem conexão com o serviço de voz. Confira a internet e tente de novo."
        SpeechRecognizer.ERROR_AUDIO -> "Não consegui acessar o microfone do aparelho."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permita o uso do microfone para ditar por voz."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS,
        -> "O reconhecimento de voz está ocupado. Aguarde um instante e tente de novo."
        else -> "Não foi possível reconhecer a voz (código $code)."
    }

    /** Erros em que tentar de novo na hora não resolve. */
    fun isSilence(code: Int): Boolean =
        code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
}

/**
 * Ditado dentro do app com o [SpeechRecognizer], para mostrar uma tela de voz própria em vez de
 * abrir a janela do Google. Quando [continuous] é true, reinicia o ciclo automaticamente após
 * pausas até que [stop] ou [cancel] seja chamado. Use a partir da thread principal.
 */
class VoiceCapture(
    private val context: Context,
    private val continuous: Boolean = false,
) : RecognitionListener {
    var state by mutableStateOf(VoiceUiState())
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var accumulatedText: String = ""
    private var currentPartial: String = ""
    private var stopRequested: Boolean = false
    private var listeningActive: Boolean = false
    private var pendingRestart: Runnable? = null
    private var pendingStopFallback: Runnable? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        clearPendingRunnables()
        accumulatedText = ""
        currentPartial = ""
        stopRequested = false
        state = VoiceUiState(phase = VoicePhase.STARTING)
        startCycle()
    }

    private fun startCycle() {
        releaseRecognizerOnly()
        val created = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (created == null) {
            fail("Reconhecimento de voz indisponível neste aparelho.")
            return
        }
        created.setRecognitionListener(this)
        recognizer = created
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            if (continuous) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15_000L)
            }
        }
        listeningActive = true
        runCatching { created.startListening(intent) }.onFailure {
            listeningActive = false
            fail("Não foi possível iniciar o reconhecimento de voz.")
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        pendingRestart?.let(mainHandler::removeCallbacks)
        val task = Runnable {
            pendingRestart = null
            if (continuous && !stopRequested && state.phase == VoicePhase.LISTENING) {
                startCycle()
            }
        }
        pendingRestart = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun finishWithFinalText(finalText: String) {
        clearPendingRunnables()
        releaseRecognizerOnly()
        stopRequested = false
        listeningActive = false
        val clean = finalText.trim()
        accumulatedText = ""
        currentPartial = ""
        state = if (clean.isBlank()) {
            VoiceUiState(phase = VoicePhase.IDLE)
        } else {
            VoiceUiState(phase = VoicePhase.RESULT, text = clean)
        }
    }

    /** "Concluir": para de ouvir e entrega o texto final acumulado. */
    fun stop() {
        if (state.phase != VoicePhase.LISTENING && state.phase != VoicePhase.STARTING) return
        if (continuous) {
            pendingRestart?.let(mainHandler::removeCallbacks)
            pendingRestart = null
            stopRequested = true
            val combined = VoiceCaptureLogic.combineSegments(accumulatedText, currentPartial)
            if (!listeningActive) {
                finishWithFinalText(combined)
                return
            }
            state = state.copy(phase = VoicePhase.PROCESSING, level = 0f, partial = combined)
            runCatching { recognizer?.stopListening() }
            val fallback = Runnable {
                pendingStopFallback = null
                if (stopRequested) {
                    finishWithFinalText(VoiceCaptureLogic.combineSegments(accumulatedText, currentPartial))
                }
            }
            pendingStopFallback = fallback
            mainHandler.postDelayed(fallback, 1_200L)
        } else {
            state = state.copy(phase = VoicePhase.PROCESSING, level = 0f)
            runCatching { recognizer?.stopListening() }
        }
    }

    fun cancel() {
        clearPendingRunnables()
        stopRequested = false
        listeningActive = false
        accumulatedText = ""
        currentPartial = ""
        runCatching { recognizer?.cancel() }
        releaseRecognizerOnly()
        state = VoiceUiState()
    }

    fun fail(message: String) {
        clearPendingRunnables()
        stopRequested = false
        listeningActive = false
        accumulatedText = ""
        currentPartial = ""
        releaseRecognizerOnly()
        state = VoiceUiState(phase = VoicePhase.ERROR, error = message)
    }

    fun release() {
        clearPendingRunnables()
        stopRequested = false
        listeningActive = false
        accumulatedText = ""
        currentPartial = ""
        releaseRecognizerOnly()
    }

    private fun releaseRecognizerOnly() {
        recognizer?.let { r ->
            runCatching { r.setRecognitionListener(null) }
            runCatching { r.destroy() }
        }
        recognizer = null
    }

    private fun clearPendingRunnables() {
        pendingRestart?.let(mainHandler::removeCallbacks)
        pendingRestart = null
        pendingStopFallback?.let(mainHandler::removeCallbacks)
        pendingStopFallback = null
    }

    override fun onReadyForSpeech(params: Bundle?) {
        if (!stopRequested) state = state.copy(phase = VoicePhase.LISTENING)
    }

    override fun onBeginningOfSpeech() {
        if (!stopRequested) state = state.copy(phase = VoicePhase.LISTENING)
    }

    override fun onRmsChanged(rmsdB: Float) {
        if (state.phase == VoicePhase.LISTENING) state = state.copy(level = VoiceCaptureLogic.levelFromRms(rmsdB))
    }

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() {
        if (state.phase == VoicePhase.LISTENING) {
            state = if (continuous && !stopRequested) {
                state.copy(level = 0f)
            } else {
                state.copy(phase = VoicePhase.PROCESSING, level = 0f)
            }
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (text.isNotBlank()) {
            currentPartial = text
            state = state.copy(partial = VoiceCaptureLogic.combineSegments(accumulatedText, currentPartial))
        }
    }

    override fun onResults(results: Bundle?) {
        listeningActive = false
        val segment = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        val effectiveSegment = segment.ifBlank { currentPartial }
        accumulatedText = VoiceCaptureLogic.combineSegments(accumulatedText, effectiveSegment)
        currentPartial = ""

        if (continuous && !stopRequested) {
            state = state.copy(phase = VoicePhase.LISTENING, partial = accumulatedText, level = 0f)
            scheduleRestart(delayMs = 120L)
            return
        }
        if (continuous && stopRequested) {
            finishWithFinalText(accumulatedText)
            return
        }
        state = if (accumulatedText.isBlank()) {
            VoiceUiState(phase = VoicePhase.ERROR, error = VoiceCaptureLogic.errorMessage(SpeechRecognizer.ERROR_NO_MATCH))
        } else {
            VoiceUiState(phase = VoicePhase.RESULT, text = accumulatedText)
        }
    }

    override fun onError(error: Int) {
        listeningActive = false
        if (currentPartial.isNotBlank()) {
            accumulatedText = VoiceCaptureLogic.combineSegments(accumulatedText, currentPartial)
            currentPartial = ""
        }
        if (continuous && !stopRequested && VoiceCaptureLogic.isRecoverableInContinuous(error)) {
            state = state.copy(phase = VoicePhase.LISTENING, partial = accumulatedText, level = 0f)
            val delayMs = if (
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
            ) 350L else 180L
            scheduleRestart(delayMs = delayMs)
            return
        }
        if (continuous && stopRequested) {
            finishWithFinalText(accumulatedText)
            return
        }
        if (VoiceCaptureLogic.isSilence(error) && accumulatedText.isNotBlank()) {
            finishWithFinalText(accumulatedText)
            return
        }
        clearPendingRunnables()
        stopRequested = false
        accumulatedText = ""
        currentPartial = ""
        state = VoiceUiState(phase = VoicePhase.ERROR, error = VoiceCaptureLogic.errorMessage(error))
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
