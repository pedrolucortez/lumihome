package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraStreamTest {
    private fun reply(raw: String) = Json.parseToJsonElement(raw).jsonObject

    @Test
    fun socketUrlKeepsTransportSecurity() {
        assertEquals("wss://casa.example.com/api/websocket", homeSocketUrl("https://casa.example.com"))
        assertEquals("ws://192.168.0.10:8123/api/websocket", homeSocketUrl("http://192.168.0.10:8123"))
    }

    @Test
    fun streamUrlComesFromReply() {
        assertEquals("https://casa.example.com/api/hls/abc/master_playlist.m3u8",
            homeStreamUrl("https://casa.example.com",
                reply("""{"id":1,"success":true,"result":{"url":"/api/hls/abc/master_playlist.m3u8"}}""")))
    }

    @Test
    fun refusedOrForeignStreamFails() {
        val refused = runCatching { homeStreamUrl("https://a.com",
            reply("""{"id":1,"success":false,"error":{"code":"x","message":"no stream"}}""")) }
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("no stream"))
        assertTrue(runCatching { homeStreamUrl("https://a.com",
            reply("""{"result":{"url":"https://evil.example/x.m3u8"}}""")) }.isFailure)
    }
}
