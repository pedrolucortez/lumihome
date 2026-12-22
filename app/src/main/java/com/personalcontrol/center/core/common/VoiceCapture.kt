package com.personalcontrol.center.core.common

import android.content.Context
import android.content.Intent
import android.os.Bundle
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

    fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi. Toque em tentar de novo e fale perto do microfone."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Toque em tentar de novo."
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
 * abrir a janela do Google. Use a partir da thread principal.
 */
class VoiceCapture(private val context: Context) : RecognitionListener {
    var state by mutableStateOf(VoiceUiState())
        private set

    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        release()
        state = VoiceUiState(phase = VoicePhase.STARTING)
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
        }
        runCatching { created.startListening(intent) }.onFailure {
            fail("Não foi possível iniciar o reconhecimento de voz.")
        }
    }

    /** "Concluir": para de ouvir e deixa o reconhecedor entregar o texto final. */
    fun stop() {
        if (state.phase != VoicePhase.LISTENING && state.phase != VoicePhase.STARTING) return
        state = state.copy(phase = VoicePhase.PROCESSING, level = 0f)
        runCatching { recognizer?.stopListening() }
    }

    fun cancel() {
        runCatching { recognizer?.cancel() }
        release()
        state = VoiceUiState()
    }

    fun fail(message: String) {
        state = VoiceUiState(phase = VoicePhase.ERROR, error = message)
    }

    fun release() {
        recognizer?.let { r ->
            runCatching { r.setRecognitionListener(null) }
            runCatching { r.destroy() }
        }
        recognizer = null
    }

    override fun onReadyForSpeech(params: Bundle?) {
        state = state.copy(phase = VoicePhase.LISTENING)
    }

    override fun onBeginningOfSpeech() {
        state = state.copy(phase = VoicePhase.LISTENING)
    }

    override fun onRmsChanged(rmsdB: Float) {
        if (state.phase == VoicePhase.LISTENING) state = state.copy(level = VoiceCaptureLogic.levelFromRms(rmsdB))
    }

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() {
        if (state.phase == VoicePhase.LISTENING) state = state.copy(phase = VoicePhase.PROCESSING, level = 0f)
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (text.isNotBlank()) state = state.copy(partial = text)
    }

    override fun onResults(results: Bundle?) {
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        state = if (text.isBlank()) {
            VoiceUiState(phase = VoicePhase.ERROR, error = VoiceCaptureLogic.errorMessage(SpeechRecognizer.ERROR_NO_MATCH))
        } else {
            VoiceUiState(phase = VoicePhase.RESULT, text = text)
        }
    }

    override fun onError(error: Int) {
        // Parar manualmente sem ter falado devolve um "erro" que não é erro de verdade.
        val heard = state.partial
        if (VoiceCaptureLogic.isSilence(error) && heard.isNotBlank()) {
            state = VoiceUiState(phase = VoicePhase.RESULT, text = heard)
            return
        }
        state = VoiceUiState(phase = VoicePhase.ERROR, error = VoiceCaptureLogic.errorMessage(error))
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
