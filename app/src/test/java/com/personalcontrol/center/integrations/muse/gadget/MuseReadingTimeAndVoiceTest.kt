package com.personalcontrol.center.integrations.muse.gadget

import com.personalcontrol.center.core.common.WavAudioEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

class MuseReadingTimeAndVoiceTest {
    @Test
    fun readingSecondsFollowsFloorRateAndCeiling() {
        assertEquals(30, MuseReadingTime.readingSecondsFor(""))
        assertEquals(30, MuseReadingTime.readingSecondsFor("Oi!"))
        assertEquals(30, MuseReadingTime.readingSecondsFor("a".repeat(360)))
        assertEquals(60, MuseReadingTime.readingSecondsFor("a".repeat(720)))
        assertEquals(100, MuseReadingTime.readingSecondsFor("a".repeat(1200)))
        assertEquals(300, MuseReadingTime.readingSecondsFor("a".repeat(6000)))
    }

    @Test
    fun effectiveScreenShowTtlPreservesNullAndAppliesReadingFloor() {
        assertNull(MuseReadingTime.effectiveScreenShowTtlSeconds(null, "Qualquer texto"))
        assertEquals(30, MuseReadingTime.effectiveScreenShowTtlSeconds(10, "Olá"))
        assertEquals(100, MuseReadingTime.effectiveScreenShowTtlSeconds(10, "a".repeat(1200)))
        assertEquals(300, MuseReadingTime.effectiveScreenShowTtlSeconds(10, "a".repeat(5000)))
        assertEquals(600, MuseReadingTime.effectiveScreenShowTtlSeconds(600, "Olá"))
        assertEquals(15, MuseReadingTime.effectiveScreenShowTtlSeconds(15, ""))
    }

    @Test
    fun wavEncoderProducesValidRiffHeaderAndPayload() {
        val pcm = byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0)
        val wav = WavAudioEncoder.pcm16ToWav(pcm, sampleRateHz = 16_000, channels = 1)
        assertEquals(WavAudioEncoder.WAV_HEADER_BYTES + pcm.size, wav.size)
        assertEquals("RIFF", wav.copyOfRange(0, 4).decodeToString())
        assertEquals("WAVE", wav.copyOfRange(8, 12).decodeToString())
        assertEquals("fmt ", wav.copyOfRange(12, 16).decodeToString())
        assertEquals("data", wav.copyOfRange(36, 40).decodeToString())
        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buf.getInt(4))
        assertEquals(16_000, buf.getInt(24))
        assertEquals(pcm.size, buf.getInt(40))
        assertArrayEquals(pcm, wav.copyOfRange(44, wav.size))

        val silent = ShortArray(64) { 0 }
        assertEquals(0f, WavAudioEncoder.rmsLevelFromPcm16(silent, silent.size), 0.0001f)
        val loud = ShortArray(64) { 12_000 }
        assertTrue(WavAudioEncoder.rmsLevelFromPcm16(loud, loud.size) > 0.5f)
        assertEquals("0:05", WavAudioEncoder.formatDuration(5_200L))
        assertEquals("1:12", WavAudioEncoder.formatDuration(72_000L))
    }

    @Test
    fun buildVoiceNotePayloadFollowsOfficialSchema() {
        val fakeWav = "RIFFtestWAVE".encodeToByteArray()
        val raw = MuseLinkSession.buildVoiceNotePayload("gadget-abc123", fakeWav)
        val obj = Json.parseToJsonElement(raw.decodeToString()).jsonObject
        assertEquals("gadget-abc123", obj["node_id"]?.jsonPrimitive?.content)
        assertEquals("", obj["message"]?.jsonPrimitive?.content)
        assertEquals("text", obj["output_modality"]?.jsonPrimitive?.content)
        val item = obj["items"]?.jsonArray?.single()?.jsonObject
        assertEquals("file", item?.get("type")?.jsonPrimitive?.content)
        assertEquals("audio/wav", item?.get("mime_type")?.jsonPrimitive?.content)
        assertEquals("voice_note.wav", item?.get("filename")?.jsonPrimitive?.content)
        val decoded = Base64.getDecoder().decode(item?.get("data_base64")?.jsonPrimitive?.content)
        assertArrayEquals(fakeWav, decoded)
    }
}
