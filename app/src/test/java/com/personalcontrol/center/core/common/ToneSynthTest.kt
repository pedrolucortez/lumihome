package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ToneSynthTest {
    private val playable = TonePreset.entries.filter { it != TonePreset.OFF && it != TonePreset.SYSTEM }

    @Test
    fun offAndSystemRenderNothing() {
        assertEquals(0, ToneSynth.render(TonePreset.OFF).size)
        assertEquals(0, ToneSynth.render(TonePreset.SYSTEM).size)
    }

    @Test
    fun everyGeneratedToneIsAudibleAndShort() {
        for (preset in playable) {
            val pcm = ToneSynth.render(preset)
            val ms = pcm.size * 1000 / ToneSynth.SAMPLE_RATE
            assertTrue("$preset deve ter áudio", pcm.any { abs(it.toInt()) > 2_000 })
            assertTrue("$preset deve durar entre 150 ms e 1,2 s (durou $ms ms)", ms in 150..1_200)
            // Cada nota trunca suas amostras, então a soma pode ficar 1 ms abaixo da duração nominal.
            assertEquals("$preset: duração calculada ≈ amostras", ToneSynth.durationMs(preset).toDouble(), ms.toDouble(), 2.0)
        }
    }

    @Test
    fun tonesStartAndEndSmoothlyWithoutClicks() {
        for (preset in playable) {
            val pcm = ToneSynth.render(preset)
            assertTrue("$preset começa em silêncio", abs(pcm.first().toInt()) < 1_500)
            assertTrue("$preset termina em silêncio", abs(pcm.last().toInt()) < 1_500)
        }
    }

    @Test
    fun presetsSoundDifferentFromEachOther() {
        val fingerprints = playable.map { preset -> ToneSynth.render(preset).toList() }
        assertEquals("Cada preset gera um áudio próprio", playable.size, fingerprints.toSet().size)
    }

    @Test
    fun everyEventStartsWithItsOwnDistinctDefaultExceptTheTimerBlips() {
        val audible = SoundEvent.entries.filter { it.defaultTone != TonePreset.OFF }
        assertEquals("Eventos audíveis não repetem o tom padrão", audible.size, audible.map { it.defaultTone }.toSet().size)
        assertNotEquals(SoundEvent.NEW_TASK.defaultTone, SoundEvent.URGENT_TASK.defaultTone)
        // O Gmail já avisa sozinho: duplicar o som por padrão seria irritante.
        assertEquals(TonePreset.OFF, SoundEvent.NEW_EMAIL.defaultTone)
        assertFalse(SoundEvent.entries.any { it.defaultTone == TonePreset.SYSTEM })
    }
}
