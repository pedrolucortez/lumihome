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

    private fun noOverlapsInBounds(tiles: List<PanelGridTile>, cols: Int, rows: Int): Boolean {
        for (i in tiles.indices) {
            val a = tiles[i]
            if (!PanelGridLogic.fitsInBounds(a.col, a.row, a.colSpan, a.rowSpan, cols = cols, rows = rows)) return false
            for (j in i + 1 until tiles.size) {
                if (PanelGridLogic.overlaps(a, tiles[j])) return false
            }
        }
        return true
    }

    @Test
    fun defaultHomeLayoutFillsAll8CellsWithoutOverlap() {
        val tiles = PanelGridLogic.defaultHomeLayout()
        assertEquals(6, tiles.size)
        assertEquals(8, PanelGridLogic.usedCells(tiles))
        assertEquals(0, PanelGridLogic.freeCells(tiles, PanelGridLogic.HOME_COLS, PanelGridLogic.HOME_ROWS))
        assertTrue(noOverlapsInBounds(tiles, PanelGridLogic.HOME_COLS, PanelGridLogic.HOME_ROWS))
    }

    @Test
    fun homeLayoutMoveResizeAndAddRespect4x2Bounds() {
        val cols = PanelGridLogic.HOME_COLS
        val rows = PanelGridLogic.HOME_ROWS
        val base = PanelGridLogic.defaultHomeLayout()

        // Swap trabalho (0,0) with casa (1,0)
        val swapped = PanelGridLogic.moveTile(base, "home_work_default", targetCol = 1, targetRow = 0, cols = cols, rows = rows)
        assertTrue(noOverlapsInBounds(swapped, cols, rows))
        assertEquals(1 to 0, swapped.first { it.uid == "home_work_default" }.let { it.col to it.row })
        assertEquals(0 to 0, swapped.first { it.uid == "home_casa_default" }.let { it.col to it.row })

        // Full 4x2 grid cannot add new widget
        assertNull(PanelGridLogic.addTile(base, "clock", cols = cols, rows = rows))

        // From 2x1 in full 4x2 grid: 2x2 cannot fit, 1x2 reflows stopwatch into (3,0)
        val cycled = PanelGridLogic.cycleResizeTile(base, "home_agenda_default", cols = cols, rows = rows)
        assertNotNull(cycled)
        assertTrue(noOverlapsInBounds(cycled!!, cols, rows))
        assertEquals(1 to 2, cycled.first { it.uid == "home_agenda_default" }.let { it.colSpan to it.rowSpan })

        // Shrink agenda explicitly from 2x1 to 1x1, freeing (3,0), then add a widget (falls back to 1x1)
        val shrunk = PanelGridLogic.resizeTile(base, "home_agenda_default", newColSpan = 1, newRowSpan = 1, cols = cols, rows = rows)
        assertNotNull(shrunk)
        assertTrue(noOverlapsInBounds(shrunk!!, cols, rows))
        assertEquals(1 to 1, shrunk.first { it.uid == "home_agenda_default" }.let { it.colSpan to it.rowSpan })
        assertEquals(1, PanelGridLogic.freeCells(shrunk, cols, rows))

        val added = PanelGridLogic.addTile(shrunk, "clock", colSpan = 2, rowSpan = 1, cols = cols, rows = rows)
        assertNotNull(added)
        assertTrue(noOverlapsInBounds(added!!, cols, rows))
        val newest = added.last()
        assertEquals(1 to 1, newest.colSpan to newest.rowSpan)
        assertEquals(3 to 0, newest.col to newest.row)
    }
}
