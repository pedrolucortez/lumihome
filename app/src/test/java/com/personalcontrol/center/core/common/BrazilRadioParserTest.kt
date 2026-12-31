package com.personalcontrol.center.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrazilRadioParserTest {
    @Test
    fun parseStationsFiltersSortsDeduplicatesAndSanitizes() {
        val raw = """
            [
              {
                "stationuuid": "broken-1",
                "name": "Rádio Offline",
                "url_resolved": "https://stream.example/offline.mp3",
                "lastcheckok": 0,
                "clickcount": 9999,
                "bitrate": 192
              },
              {
                "stationuuid": "bad-url",
                "name": "Sem URL",
                "url": "ftp://stream.example/bad.mp3",
                "lastcheckok": 1,
                "clickcount": 500
              },
              {
                "stationuuid": "pls-1",
                "name": "Rádio Playlist",
                "url_resolved": "https://stream.example/listen.pls",
                "lastcheckok": 1,
                "clickcount": 5000,
                "bitrate": 128
              },
              {
                "stationuuid": "br-1",
                "name": "  Antena   1  ",
                "url_resolved": "https://stream.example/antena1.mp3",
                "favicon": "https://cdn.example/antena1.png",
                "state": "São Paulo",
                "tags": "pop, lounge, adult contemporary, extra",
                "lastcheckok": 1,
                "clickcount": 2000,
                "bitrate": 128
              },
              {
                "stationuuid": "br-dup-name",
                "name": "antena 1",
                "url_resolved": "https://stream.example/antena1-alt.mp3",
                "lastcheckok": 1,
                "clickcount": 1000,
                "bitrate": 64
              },
              {
                "stationuuid": "br-2",
                "name": "CBN São Paulo",
                "url": "https://stream.example/cbn.m3u8",
                "favicon": "http://insecure.example/cbn.png",
                "state": "SP",
                "tags": "news, talk, news",
                "lastcheckok": 1,
                "clickcount": 3500,
                "bitrate": 96
              }
            ]
        """.trimIndent()

        val stations = BrazilRadioParser.parseStations(raw)
        assertEquals(3, stations.size)
        // m3u8/direct streams come before .pls playlists, ordered by clickcount descending
        assertEquals("CBN São Paulo", stations[0].name)
        assertEquals("", stations[0].favicon) // http:// favicon stripped
        assertEquals("news · talk", stations[0].tags)

        assertEquals("Antena 1", stations[1].name)
        assertEquals("https://cdn.example/antena1.png", stations[1].favicon)
        assertEquals("pop · lounge · adult contemporary", stations[1].tags)

        assertEquals("Rádio Playlist", stations[2].name)
    }

    @Test
    fun serializeAndDeserializeFavoritesRoundTrip() {
        val sample = listOf(
            BrazilRadioStation(
                id = "id-1",
                name = "Jovem Pan News",
                url = "https://stream.example/jp.mp3",
                favicon = "https://cdn.example/jp.png",
                state = "São Paulo",
                tags = "news · brasil",
                bitrate = 128,
                clicks = 420,
            ),
        )
        val encoded = BrazilRadioParser.serializeStations(sample)
        val decoded = BrazilRadioParser.deserializeStations(encoded)
        assertEquals(sample, decoded)
        assertTrue(BrazilRadioParser.deserializeStations("not-json").isEmpty())
    }

    @Test
    fun filterForeignLanguageDropsEnglishSpamWhileKeepingBrazilianStations() {
        val raw = """
            [
              {
                "stationuuid": "spam-en",
                "name": "Smooth Jazz Lounge",
                "url_resolved": "https://radio4.vip-radios.fm:18060/stream",
                "language": "american english,english",
                "lastcheckok": 1,
                "clickcount": 2000
              },
              {
                "stationuuid": "br-pt",
                "name": "CBN São Paulo",
                "url_resolved": "https://stream.example/cbn.aac",
                "language": "portuguese",
                "lastcheckok": 1,
                "clickcount": 1000
              },
              {
                "stationuuid": "br-empty-lang",
                "name": "Rádio Itatiaia",
                "url_resolved": "https://stream.example/itatiaia.mp3",
                "language": "",
                "lastcheckok": 1,
                "clickcount": 900
              }
            ]
        """.trimIndent()

        val filtered = BrazilRadioParser.parseStations(raw, filterForeignLanguage = true)
        assertEquals(listOf("CBN São Paulo", "Rádio Itatiaia"), filtered.map { it.name })
    }
}
