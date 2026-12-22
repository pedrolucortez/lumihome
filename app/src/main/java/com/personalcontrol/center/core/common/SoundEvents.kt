package com.personalcontrol.center.core.common

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Tons disponíveis. Todos (menos OFF e SYSTEM) são gerados por [ToneSynth], sem arquivos de áudio. */
enum class TonePreset(val label: String) {
    OFF("Mudo"),
    SYSTEM("Padrão do aparelho"),
    CHIME_UP("Subida"),
    PING("Ping"),
    ARPEGGIO("Arpejo"),
    BELL_DOWN("Sino"),
    DOUBLE("Duplo"),
    ALERT("Alerta"),
    BLIP_UP("Toque curto ↑"),
    BLIP_DOWN("Toque curto ↓"),
}

/** Eventos do painel que fazem barulho, cada um com um tom padrão diferente. */
enum class SoundEvent(
    val label: String,
    val description: String,
    val defaultTone: TonePreset,
) {
    NEW_TASK("Tarefa nova", "Aparece uma tarefa nova no Redmine", TonePreset.CHIME_UP),
    URGENT_TASK("Tarefa urgente", "A tarefa nova tem prioridade urgente ou imediata", TonePreset.ALERT),
    POMODORO_DONE("Fim do foco", "O Pomodoro termina", TonePreset.BELL_DOWN),
    MUSE_ALERT("Alerta do Muse", "Chega um alerta novo do Muse", TonePreset.ARPEGGIO),
    TIMER_START("Cronômetro iniciado", "Você inicia o cronômetro de uma tarefa", TonePreset.BLIP_UP),
    TIMER_STOP("Cronômetro parado", "O cronômetro é parado e as horas são registradas", TonePreset.BLIP_DOWN),

    // O Gmail já toca o próprio som; por padrão o painel fica quieto para não duplicar.
    NEW_EMAIL("E-mail novo", "Chega um e-mail novo no Gmail (o Gmail já avisa sozinho)", TonePreset.OFF),
}

/**
 * Gera os tons como PCM 16 bits mono. Puro (sem Android) para poder ser testado.
 *
 * Cada nota é a fundamental mais dois harmônicos com decaimento exponencial, o que dá um timbre
 * de sino/marimba em vez de bipe seco. Ataque e final têm rampa curta para não estalar.
 */
object ToneSynth {
    const val SAMPLE_RATE = 22_050

    data class Note(val freqHz: Double, val durationMs: Int, val gapMs: Int = 0)

    fun notes(preset: TonePreset): List<Note> = when (preset) {
        TonePreset.OFF, TonePreset.SYSTEM -> emptyList()
        TonePreset.CHIME_UP -> listOf(Note(523.25, 140), Note(783.99, 280))
        TonePreset.PING -> listOf(Note(1318.51, 320))
        TonePreset.ARPEGGIO -> listOf(Note(523.25, 110), Note(659.25, 110), Note(783.99, 110), Note(1046.50, 300))
        TonePreset.BELL_DOWN -> listOf(Note(783.99, 210), Note(659.25, 210), Note(523.25, 420))
        TonePreset.DOUBLE -> listOf(Note(880.0, 110, gapMs = 70), Note(880.0, 200))
        TonePreset.ALERT -> listOf(
            Note(880.0, 90, gapMs = 40),
            Note(1318.51, 90, gapMs = 40),
            Note(880.0, 90, gapMs = 40),
            Note(1318.51, 230),
        )
        TonePreset.BLIP_UP -> listOf(Note(880.0, 70, gapMs = 20), Note(1174.66, 110))
        TonePreset.BLIP_DOWN -> listOf(Note(1174.66, 70, gapMs = 20), Note(880.0, 130))
    }

    fun durationMs(preset: TonePreset): Int = notes(preset).sumOf { it.durationMs + it.gapMs }

    fun render(preset: TonePreset): ShortArray {
        val notes = notes(preset)
        if (notes.isEmpty()) return ShortArray(0)

        val total = notes.sumOf { samplesFor(it.durationMs + it.gapMs) }
        val out = ShortArray(total)
        var cursor = 0
        for (note in notes) {
            val body = samplesFor(note.durationMs)
            val attack = samplesFor(6).coerceAtMost(body / 2)
            val release = (body * 0.15).toInt().coerceAtLeast(1)
            for (i in 0 until body) {
                val t = i.toDouble() / SAMPLE_RATE
                val phase = 2.0 * PI * note.freqHz * t
                val wave = sin(phase) + 0.25 * sin(2.0 * phase) + 0.10 * sin(3.0 * phase)
                val decay = exp(-3.2 * i.toDouble() / body)
                val rampIn = if (i < attack) i.toDouble() / attack else 1.0
                val rampOut = if (i > body - release) (body - i).toDouble() / release else 1.0
                val sample = wave / 1.35 * decay * rampIn * rampOut * AMPLITUDE
                out[cursor + i] = (sample * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            cursor += body + samplesFor(note.gapMs)
        }
        return out
    }

    private fun samplesFor(ms: Int): Int = ms * SAMPLE_RATE / 1000

    private const val AMPLITUDE = 0.8
}
