package com.personalcontrol.center.core.common

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureLogicTest {
    @Test
    fun levelStaysBetweenZeroAndOne() {
        assertEquals(0f, VoiceCaptureLogic.levelFromRms(-40f), 0.0001f)
        assertEquals(1f, VoiceCaptureLogic.levelFromRms(40f), 0.0001f)
        val mid = VoiceCaptureLogic.levelFromRms(4f)
        assertTrue(mid > 0f && mid < 1f)
    }

    @Test
    fun levelGrowsWithVolume() {
        assertTrue(VoiceCaptureLogic.levelFromRms(6f) > VoiceCaptureLogic.levelFromRms(1f))
    }

    @Test
    fun everyErrorHasAReadableMessage() {
        val codes = listOf(
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_AUDIO,
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
            999,
        )
        codes.forEach { assertTrue("code $it", VoiceCaptureLogic.errorMessage(it).isNotBlank()) }
        assertTrue(
            VoiceCaptureLogic.errorMessage(SpeechRecognizer.ERROR_NO_MATCH) !=
                VoiceCaptureLogic.errorMessage(SpeechRecognizer.ERROR_NETWORK),
        )
    }

    @Test
    fun silenceCodesAreOnlyNoMatchAndTimeout() {
        assertTrue(VoiceCaptureLogic.isSilence(SpeechRecognizer.ERROR_NO_MATCH))
        assertTrue(VoiceCaptureLogic.isSilence(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertFalse(VoiceCaptureLogic.isSilence(SpeechRecognizer.ERROR_NETWORK))
        assertFalse(VoiceCaptureLogic.isSilence(SpeechRecognizer.ERROR_AUDIO))
    }

    @Test
    fun combineSegmentsJoinsWithoutExtraSpaces() {
        assertEquals("", VoiceCaptureLogic.combineSegments("", ""))
        assertEquals("olá", VoiceCaptureLogic.combineSegments("", "  olá  "))
        assertEquals("olá", VoiceCaptureLogic.combineSegments("  olá ", ""))
        assertEquals("olá tudo bem", VoiceCaptureLogic.combineSegments("olá", "tudo bem"))
    }

    @Test
    fun recoverableContinuousErrorsMatchExpectedCodes() {
        assertTrue(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_NO_MATCH))
        assertTrue(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertTrue(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertTrue(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_SERVER_DISCONNECTED))
        assertFalse(VoiceCaptureLogic.errorMessage(SpeechRecognizer.ERROR_SERVER_DISCONNECTED).contains("código 11"))
        assertFalse(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertFalse(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_AUDIO))
        assertFalse(VoiceCaptureLogic.isRecoverableInContinuous(SpeechRecognizer.ERROR_NETWORK))
    }
}
