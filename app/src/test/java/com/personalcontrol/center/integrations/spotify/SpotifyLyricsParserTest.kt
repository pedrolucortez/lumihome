package com.personalcontrol.center.integrations.spotify

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotifyLyricsParserTest {

    @Test
    fun parse_handlesFractionsMultiTimestampsMetadataAndSorting() {
        val raw = """
            [ar:Anitta]
            [ti:Bemba]
            [00:12.50][00:45.000]Refrão repetido
            [00:05.2]Primeira linha
            [00:08]Segunda linha
            [00:20.123]
            Texto sem timestamp ignorado
        """.trimIndent()

        val parsed = LrcParser.parse(raw)

        assertEquals(
            listOf(
                LyricLine(5_200L, "Primeira linha"),
                LyricLine(8_000L, "Segunda linha"),
                LyricLine(12_500L, "Refrão repetido"),
                LyricLine(45_000L, "Refrão repetido"),
            ),
            parsed,
        )
    }

    @Test
    fun activeLineIndex_tracksPlaybackPositionWithSmallLookahead() {
        val lines = listOf(
            LyricLine(5_000L, "A"),
            LyricLine(10_000L, "B"),
            LyricLine(15_000L, "C"),
        )

        assertEquals(-1, LrcParser.activeLineIndex(lines, 1_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 4_800L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 12_300L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 90_000L))
        assertEquals(-1, LrcParser.activeLineIndex(emptyList(), 5_000L))
    }

    @Test
    fun cleanTrackTitle_stripsCommonSuffixesWithoutEmptyingTitle() {
        assertEquals("Bemba", LrcParser.cleanTrackTitle("Bemba (feat. DJ X)"))
        assertEquals("Shape of You", LrcParser.cleanTrackTitle("Shape of You - Remastered 2020"))
        assertEquals("Evidências", LrcParser.cleanTrackTitle("Evidências [Ao Vivo]"))
        assertEquals("Song", LrcParser.cleanTrackTitle("Song (Live) (Deluxe)"))
    }

    @Test
    fun primaryArtist_extractsFirstArtist() {
        assertEquals("Anitta", LrcParser.primaryArtist("Anitta, Pedro Sampaio"))
        assertEquals("Djavan", LrcParser.primaryArtist("Djavan feat. Ivete Sangalo"))
        assertEquals("Legião Urbana", LrcParser.primaryArtist("Legião Urbana"))
    }

    @Test
    fun visibleWindow_keepsTwoAboveAndThreeBelowWithBoundaryClamping() {
        assertEquals(IntRange.EMPTY, LrcParser.visibleWindow(totalLines = 0, activeIndex = 0))
        assertEquals(0..5, LrcParser.visibleWindow(totalLines = 20, activeIndex = -1))
        assertEquals(0..5, LrcParser.visibleWindow(totalLines = 20, activeIndex = 0))
        assertEquals(0..5, LrcParser.visibleWindow(totalLines = 20, activeIndex = 1))
        assertEquals(3..8, LrcParser.visibleWindow(totalLines = 20, activeIndex = 5))
        assertEquals(14..19, LrcParser.visibleWindow(totalLines = 20, activeIndex = 19))
        assertEquals(0..3, LrcParser.visibleWindow(totalLines = 4, activeIndex = 2))
    }
}
