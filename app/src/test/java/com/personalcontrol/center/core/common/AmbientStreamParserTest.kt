package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientStreamParserTest {

    @Test
    fun parseSomaFmChannels_readsTitleAndProvidesCdnFallbacks() {
        val raw = """
            {
              "channels": [
                { "id": "groovesalad", "title": "Groove Salad" },
                { "id": "dronezone", "title": "Drone Zone" }
              ]
            }
        """.trimIndent()

        val stations = AmbientStreamParser.parseSomaFmChannels(raw, "groovesalad")
        assertEquals(3, stations.size)
        assertEquals("SomaFM · Groove Salad", stations[0].name)
        assertEquals("https://ice1.somafm.com/groovesalad-128-mp3", stations[0].url)
        assertTrue(stations[1].url.contains("ice2.somafm.com"))
    }

    @Test
    fun parseRadioBrowserStations_filtersBrokenAndSortsDirectStreamsByClicks() {
        val raw = """
            [
              {
                "name": "Playlist Wrapper",
                "url_resolved": "https://example.com/rain.pls",
                "lastcheckok": 1,
                "clickcount": 900
              },
              {
                "name": "Broken Stream",
                "url_resolved": "https://example.com/dead",
                "lastcheckok": 0,
                "clickcount": 1000
              },
              {
                "name": "Rain Soundscape",
                "url_resolved": "https://example.com/rain-live",
                "lastcheckok": 1,
                "clickcount": 420
              },
              {
                "name": "Top Rain Radio",
                "url_resolved": "https://example.com/rain-top",
                "lastcheckok": 1,
                "clickcount": 850
              },
              {
                "name": "Duplicate Top Rain",
                "url_resolved": "https://example.com/rain-top",
                "lastcheckok": 1,
                "clickcount": 10
              }
            ]
        """.trimIndent()

        val stations = AmbientStreamParser.parseRadioBrowserStations(raw)
        assertEquals(3, stations.size)
        assertEquals("Top Rain Radio", stations[0].name)
        assertEquals("Rain Soundscape", stations[1].name)
        assertEquals("Playlist Wrapper", stations[2].name)
    }
}
