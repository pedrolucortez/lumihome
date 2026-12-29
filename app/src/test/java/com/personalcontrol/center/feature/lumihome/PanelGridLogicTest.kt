package com.personalcontrol.center.feature.lumihome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelGridLogicTest {

    private fun noOverlaps(tiles: List<PanelGridTile>): Boolean {
        for (i in tiles.indices) {
            val a = tiles[i]
            if (!PanelGridLogic.fitsInBounds(a.col, a.row, a.colSpan, a.rowSpan)) return false
            for (j in i + 1 until tiles.size) {
                if (PanelGridLogic.overlaps(a, tiles[j])) return false
            }
        }
        return true
    }

    @Test
    fun defaultLayoutFillsAll12CellsWithoutOverlap() {
        val tiles = PanelGridLogic.defaultLayout(HomeConfig(), emptyList())
        assertEquals(9, tiles.size)
        assertEquals(12, PanelGridLogic.usedCells(tiles))
        assertEquals(0, PanelGridLogic.freeCells(tiles))
        assertTrue(noOverlaps(tiles))
    }

    @Test
    fun moveTileSwaps1x1AndMovesIntoFreeSlot() {
        val tiles = PanelGridLogic.defaultLayout(HomeConfig(), emptyList())
        val swapped = PanelGridLogic.moveTile(tiles, "clock_default", targetCol = 3, targetRow = 0)
        assertTrue(noOverlaps(swapped))
        val clock = swapped.first { it.uid == "clock_default" }
        val weather = swapped.first { it.uid == "weather_default" }
        assertEquals(3 to 0, clock.col to clock.row)
        assertEquals(2 to 0, weather.col to weather.row)

        val afterRemove = PanelGridLogic.removeTile(swapped, "weather_default")
        assertEquals(1, PanelGridLogic.freeCells(afterRemove))
        val movedFree = PanelGridLogic.moveTile(afterRemove, "music_default", targetCol = 2, targetRow = 0)
        assertTrue(noOverlaps(movedFree))
        assertEquals(2 to 0, movedFree.first { it.uid == "music_default" }.let { it.col to it.row })
    }

    @Test
    fun resizeTileGrowsShrinksAndReflows() {
        val base = PanelGridLogic.defaultLayout(HomeConfig(), emptyList())
        // Grid full: growing clock fails cleanly
        assertNull(PanelGridLogic.resizeTile(base, "clock_default", newColSpan = 2, newRowSpan = 1))

        // Remove weather so clock can expand to 2x1
        val withSpace = PanelGridLogic.removeTile(base, "weather_default")
        val grown = PanelGridLogic.resizeTile(withSpace, "clock_default", newColSpan = 2, newRowSpan = 1)
        assertNotNull(grown)
        assertTrue(noOverlaps(grown!!))
        assertEquals(2 to 1, grown.first { it.uid == "clock_default" }.let { it.colSpan to it.rowSpan })

        // Shrink room from 2x2 to 1x1
        val shrunk = PanelGridLogic.resizeTile(base, "room_default", newColSpan = 1, newRowSpan = 1)
        assertNotNull(shrunk)
        assertTrue(noOverlaps(shrunk!!))
        assertEquals(3, PanelGridLogic.freeCells(shrunk))
    }

    @Test
    fun addTileFallsBackTo1x1AndReturnsNullWhenFull() {
        val full = PanelGridLogic.defaultLayout(HomeConfig(), emptyList())
        assertNull(PanelGridLogic.addTile(full, "widget", colSpan = 1, rowSpan = 1))

        val oneFree = PanelGridLogic.removeTile(full, "clock_default")
        val added = PanelGridLogic.addTile(oneFree, "widget", colSpan = 2, rowSpan = 1, widget = PanelWidget("muse", "chat"))
        assertNotNull(added)
        assertTrue(noOverlaps(added!!))
        assertEquals(9, added.size)
        val newest = added.last()
        assertEquals(1 to 1, newest.colSpan to newest.rowSpan)
        assertEquals(2 to 0, newest.col to newest.row)
    }

    @Test
    fun cycleResizePicksFirstSizeThatFits() {
        val base = PanelGridLogic.defaultLayout(HomeConfig(), emptyList())
        val shrunk = PanelGridLogic.cycleResizeTile(base, "room_default")
        assertNotNull(shrunk)
        assertTrue(noOverlaps(shrunk!!))
        assertEquals(2 to 1, shrunk.first { it.uid == "room_default" }.let { it.colSpan to it.rowSpan })
    }
}
