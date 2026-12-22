package com.personalcontrol.center.integrations.codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CodexJsonlParserTest {

    @Test
    fun parseSession_extractsRealTimestampsAndTokensSeparately() {
        val sample = """
            {"timestamp":"2026-12-21T10:00:00Z","type":"response_item","payload":{"role":"user","model":"o4-mini","content":[{"text":"Refatorar camada Room"}]}}
            not valid json line
            {"timestamp":"2026-12-21T10:02:30Z","type":"response_item","payload":{"role":"assistant","content":[{"text":"Migração concluída."}],"usage":{"input_tokens":1200,"output_tokens":450}}}
        """.trimIndent()

        val result = CodexJsonlParser.parseSession("rollout-2026-12-21.jsonl", sample)
        assertNotNull(result)
        assertEquals("Refatorar camada Room", result!!.sessionName)
        assertEquals("o4-mini", result.model)
        assertEquals(150, result.durationSeconds)
        assertEquals(1200L, result.inputTokens)
        assertEquals(450L, result.outputTokens)
        assertEquals("Concluído", result.status)
        assertEquals("LOCAL_JSONL", result.sourceType)
    }

    @Test
    fun parseSession_neverFabricatesTokensWhenAbsent() {
        val sample = """
            {"timestamp":"2026-12-21T10:00:00Z","type":"event_msg","payload":{"message":"Início"}}
            {"timestamp":"2026-12-21T10:05:00Z","type":"event_msg","payload":{"message":"Fim"}}
        """.trimIndent()

        val result = CodexJsonlParser.parseSession("rollout-no-tokens.jsonl", sample)
        assertNotNull(result)
        assertEquals(300, result!!.durationSeconds)
        assertNull(result.inputTokens)
        assertNull(result.outputTokens)
    }

    @Test
    fun parseSession_emptyContent_returnsNull() {
        assertNull(CodexJsonlParser.parseSession("empty.jsonl", "   \n invalid "))
    }
}
