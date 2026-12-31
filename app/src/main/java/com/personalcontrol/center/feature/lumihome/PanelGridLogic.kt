package com.personalcontrol.center.feature.lumihome

import java.util.UUID

/**
 * Pure 5x4 grid layout engine for iPhone-style Panel widget editing
 * (reordering, swapping/reflow, adding, removing, and resizing).
 */
object PanelGridLogic {
    const val COLS = 5
    const val ROWS = 4
    const val TOTAL_CELLS = COLS * ROWS
    const val HOME_COLS = 5
    const val HOME_ROWS = 4

    private val generalSizeCycle = listOf(
        1 to 1,
        2 to 1,
        3 to 1,
        2 to 2,
        1 to 2,
    )

    private val roomSizeCycle = listOf(
        2 to 3,
        2 to 2,
        2 to 1,
        1 to 1,
        3 to 2,
    )

    fun defaultLayout(config: HomeConfig, entities: List<HomeEntity>): List<PanelGridTile> {
        val widgets = config.panelWidgets ?: automaticPanelWidgets(entities, config)
        return buildList {
            add(PanelGridTile("room_default", "room", col = 0, row = 0, colSpan = 2, rowSpan = 3, styleKey = "ambiente"))
            add(PanelGridTile("clock_default", "clock", col = 2, row = 0, colSpan = 1, rowSpan = 1, styleKey = "relogio"))
            add(PanelGridTile("weather_default", "weather", col = 3, row = 0, colSpan = 2, rowSpan = 1, styleKey = "clima"))
            add(PanelGridTile("camera_default", "camera", col = 2, row = 1, colSpan = 1, rowSpan = 2, styleKey = "cameras"))
            add(PanelGridTile("music_default", "music", col = 3, row = 1, colSpan = 2, rowSpan = 2, styleKey = "musica"))
            for (index in 0 until COLS) {
                add(
                    PanelGridTile(
                        uid = "widget_default_$index",
                        kind = "widget",
                        col = index,
                        row = 3,
                        colSpan = 1,
                        rowSpan = 1,
                        styleKey = "widget${(index % 4) + 1}",
                        widget = widgets.getOrNull(index),
                    ),
                )
            }
        }
    }

    fun defaultHomeLayout(): List<PanelGridTile> = listOf(
        PanelGridTile("home_work_default", "home_work", col = 0, row = 0, colSpan = 1, rowSpan = 2),
        PanelGridTile("home_casa_default", "home_casa", col = 1, row = 0, colSpan = 1, rowSpan = 2),
        PanelGridTile("home_agenda_default", "home_agenda", col = 2, row = 0, colSpan = 3, rowSpan = 2),
        PanelGridTile("home_weather_default", "home_weather", col = 0, row = 2, colSpan = 3, rowSpan = 2, styleKey = "clima"),
        PanelGridTile("home_stopwatch_default", "home_stopwatch", col = 3, row = 2, colSpan = 1, rowSpan = 2),
        PanelGridTile("home_calculator_default", "home_calculator", col = 4, row = 2, colSpan = 1, rowSpan = 2),
    )

    fun usedCells(tiles: List<PanelGridTile>): Int =
        tiles.sumOf { it.colSpan * it.rowSpan }

    fun freeCells(tiles: List<PanelGridTile>, cols: Int = COLS, rows: Int = ROWS): Int =
        (cols * rows - usedCells(tiles)).coerceAtLeast(0)

    fun fitsInBounds(
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): Boolean =
        colSpan in 1..cols &&
            rowSpan in 1..rows &&
            col >= 0 &&
            row >= 0 &&
            col + colSpan <= cols &&
            row + rowSpan <= rows

    fun overlaps(a: PanelGridTile, b: PanelGridTile): Boolean =
        a.col < b.col + b.colSpan &&
            a.col + a.colSpan > b.col &&
            a.row < b.row + b.rowSpan &&
            a.row + a.rowSpan > b.row

    fun findFirstFreeSlot(
        tiles: List<PanelGridTile>,
        colSpan: Int,
        rowSpan: Int,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): Pair<Int, Int>? {
        if (colSpan !in 1..cols || rowSpan !in 1..rows) return null
        for (row in 0..(rows - rowSpan)) {
            for (col in 0..(cols - colSpan)) {
                val probe = PanelGridTile("_probe", "widget", col, row, colSpan, rowSpan)
                if (tiles.none { overlaps(probe, it) }) return col to row
            }
        }
        return null
    }

    fun addTile(
        tiles: List<PanelGridTile>,
        kind: String,
        colSpan: Int = 1,
        rowSpan: Int = 1,
        styleKey: String? = null,
        widget: PanelWidget? = null,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): List<PanelGridTile>? {
        val reqCol = colSpan.coerceIn(1, cols)
        val reqRow = rowSpan.coerceIn(1, rows)
        val (slot, finalSpan) = findFirstFreeSlot(tiles, reqCol, reqRow, cols = cols, rows = rows)?.let { it to (reqCol to reqRow) }
            ?: findFirstFreeSlot(tiles, 1, 1, cols = cols, rows = rows)?.let { it to (1 to 1) }
            ?: return null

        val uid = "${kind}_${UUID.randomUUID().toString().take(8)}"
        val resolvedStyle = styleKey ?: when (kind) {
            "room" -> "ambiente"
            "clock" -> "relogio"
            "weather", "home_weather" -> "clima"
            "camera" -> "cameras"
            "music" -> "musica"
            else -> "widget1"
        }
        return tiles + PanelGridTile(
            uid = uid,
            kind = kind,
            col = slot.first,
            row = slot.second,
            colSpan = finalSpan.first,
            rowSpan = finalSpan.second,
            styleKey = resolvedStyle,
            widget = widget,
        )
    }

    fun removeTile(tiles: List<PanelGridTile>, uid: String): List<PanelGridTile> =
        tiles.filterNot { it.uid == uid }

    fun moveTile(
        tiles: List<PanelGridTile>,
        uid: String,
        targetCol: Int,
        targetRow: Int,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): List<PanelGridTile> {
        val current = tiles.firstOrNull { it.uid == uid } ?: return tiles
        val clampedCol = targetCol.coerceIn(0, cols - current.colSpan)
        val clampedRow = targetRow.coerceIn(0, rows - current.rowSpan)
        if (clampedCol == current.col && clampedRow == current.row) return tiles

        val moved = current.copy(col = clampedCol, row = clampedRow)
        val others = tiles.filterNot { it.uid == uid }
        val collisions = others.filter { overlaps(moved, it) }

        // Direct move to free slot.
        if (collisions.isEmpty()) {
            return others + moved
        }

        // Clean swap when exactly one tile collides and fits in the old position.
        if (collisions.size == 1) {
            val other = collisions.first()
            if (fitsInBounds(current.col, current.row, other.colSpan, other.rowSpan, cols = cols, rows = rows)) {
                val swapped = other.copy(col = current.col, row = current.row)
                val rest = others.filterNot { it.uid == other.uid }
                if (rest.none { overlaps(swapped, it) }) {
                    return rest + swapped + moved
                }
            }
        }

        // Greedy reflow: keep non-overlapping tiles anchored and relocate displaced ones.
        val fixed = others.filterNot { overlaps(moved, it) }
        return reflow(anchor = moved, fixed = fixed, displaced = collisions, cols = cols, rows = rows) ?: tiles
    }

    fun resizeTile(
        tiles: List<PanelGridTile>,
        uid: String,
        newColSpan: Int,
        newRowSpan: Int,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): List<PanelGridTile>? {
        val current = tiles.firstOrNull { it.uid == uid } ?: return null
        val targetColSpan = newColSpan.coerceIn(1, cols)
        val targetRowSpan = newRowSpan.coerceIn(1, rows)
        if (targetColSpan == current.colSpan && targetRowSpan == current.rowSpan) return tiles

        val targetCol = current.col.coerceIn(0, cols - targetColSpan)
        val targetRow = current.row.coerceIn(0, rows - targetRowSpan)
        val resized = current.copy(
            col = targetCol,
            row = targetRow,
            colSpan = targetColSpan,
            rowSpan = targetRowSpan,
        )
        val others = tiles.filterNot { it.uid == uid }
        val collisions = others.filter { overlaps(resized, it) }
        if (collisions.isEmpty()) return others + resized

        val fixed = others.filterNot { overlaps(resized, it) }
        return reflow(anchor = resized, fixed = fixed, displaced = collisions, cols = cols, rows = rows)
    }

    fun nextCyclicSize(tile: PanelGridTile): Pair<Int, Int> {
        val cycle = if (tile.kind == "room") roomSizeCycle else generalSizeCycle
        val idx = cycle.indexOf(tile.colSpan to tile.rowSpan)
        return cycle[(idx + 1) % cycle.size]
    }

    fun cycleResizeTile(
        tiles: List<PanelGridTile>,
        uid: String,
        cols: Int = COLS,
        rows: Int = ROWS,
    ): List<PanelGridTile>? {
        val current = tiles.firstOrNull { it.uid == uid } ?: return null
        val cycle = if (current.kind == "room") roomSizeCycle else generalSizeCycle
        val startIdx = cycle.indexOf(current.colSpan to current.rowSpan).let { if (it < 0) 0 else it + 1 }
        for (offset in 0 until cycle.size) {
            val (cSpan, rSpan) = cycle[(startIdx + offset) % cycle.size]
            if (cSpan > cols || rSpan > rows) continue
            if (cSpan == current.colSpan && rSpan == current.rowSpan) continue
            val result = resizeTile(tiles, uid, cSpan, rSpan, cols = cols, rows = rows)
            if (result != null) return result
        }
        return null
    }

    private fun reflow(
        anchor: PanelGridTile,
        fixed: List<PanelGridTile>,
        displaced: List<PanelGridTile>,
        cols: Int,
        rows: Int,
    ): List<PanelGridTile>? {
        val placed = mutableListOf<PanelGridTile>()
        placed += fixed
        placed += anchor
        val sorted = displaced.sortedByDescending { it.colSpan * it.rowSpan }
        for (tile in sorted) {
            val slot = findFirstFreeSlot(placed, tile.colSpan, tile.rowSpan, cols = cols, rows = rows) ?: return null
            placed += tile.copy(col = slot.first, row = slot.second)
        }
        return placed
    }
}
