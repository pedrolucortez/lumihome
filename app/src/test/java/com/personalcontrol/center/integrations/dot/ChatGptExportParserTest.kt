package com.personalcontrol.center.integrations.dot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatGptExportParserTest {

    @Test
    fun parseConversationsJson_extractsSummaryAndTranscriptWithoutFakeAudio() {
        val json = """
            [
              {
                "id": "conv-123",
                "title": "Resumo Arquitetura Android",
                "create_time": 1766300000.0,
                "mapping": {
                  "n1": {
                    "message": {
                      "author": {"role": "user"},
                      "content": {"parts": ["Quais camadas usar?"]}
                    }
                  },
                  "n2": {
                    "message": {
                      "author": {"role": "assistant"},
                      "content": {"parts": ["Use MVVM com Clean Architecture e Room como fonte única."]}
                    }
                  }
                }
              }
            ]
        """.trimIndent()

        val records = ChatGptExportParser.parseConversationsJson(json)
        assertEquals(1, records.size)
        val rec = records.first()
        assertEquals("cgpt_conv-123", rec.id)
        assertEquals("Resumo Arquitetura Android", rec.title)
        assertTrue(rec.transcript.contains("Você: Quais camadas usar?"))
        assertTrue(rec.transcript.contains("ChatGPT: Use MVVM"))
        assertNull(rec.audioUrl)
        assertNull(rec.audioDurationMs)
    }
}
