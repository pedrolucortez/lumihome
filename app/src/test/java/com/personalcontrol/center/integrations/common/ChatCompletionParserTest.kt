package com.personalcontrol.center.integrations.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatCompletionParserTest {

    @Test
    fun extractReplyText_parsesStandardChatCompletion() {
        val raw = """
            {
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "Olá! Tudo certo com a Sprint 5.37."
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("Olá! Tudo certo com a Sprint 5.37.", ChatCompletionParser.extractReplyText(raw))
    }

    @Test
    fun extractReplyText_parsesResponsesApiOutputText() {
        val raw = """
            {
              "output_text": "Resposta via Responses API"
            }
        """.trimIndent()
        assertEquals("Resposta via Responses API", ChatCompletionParser.extractReplyText(raw))
    }

    @Test
    fun extractErrorMessage_parsesApiErrorObject() {
        val raw = """
            {
              "error": {
                "message": "Incorrect API key provided"
              }
            }
        """.trimIndent()
        assertEquals("Incorrect API key provided", ChatCompletionParser.extractErrorMessage(raw))
        assertNull(ChatCompletionParser.extractReplyText(raw))
    }
}
