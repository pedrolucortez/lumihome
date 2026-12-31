package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

data class PanelWidgetCatalogEntry(
    val key: String,
    val kind: String,
    val widgetType: String? = null,
    val title: String,
    val category: String,
    val defaultColSpan: Int = 1,
    val defaultRowSpan: Int = 1,
)

/** Complete catalog of built-in Lumi Home widgets so Muse can tell used vs unused widgets. */
internal val panelWidgetCatalog: List<PanelWidgetCatalogEntry> = listOf(
    PanelWidgetCatalogEntry("room", "room", null, "Ambiente / Casa", "Painel", 2, 3),
    PanelWidgetCatalogEntry("clock", "clock", null, "Relógio", "Painel", 1, 1),
    PanelWidgetCatalogEntry("weather", "weather", null, "Clima", "Painel", 2, 1),
    PanelWidgetCatalogEntry("camera", "camera", null, "Câmeras", "Painel", 1, 2),
    PanelWidgetCatalogEntry("music", "music", null, "Música (Spotify)", "Painel", 2, 2),
    PanelWidgetCatalogEntry("home_work", "home_work", null, "Trabalho", "Casa", 1, 2),
    PanelWidgetCatalogEntry("home_casa", "home_casa", null, "Dispositivos", "Casa", 1, 2),
    PanelWidgetCatalogEntry("home_agenda", "home_agenda", null, "Agenda", "Casa", 3, 2),
    PanelWidgetCatalogEntry("home_weather", "home_weather", null, "Clima (Casa)", "Casa", 3, 2),
    PanelWidgetCatalogEntry("home_stopwatch", "home_stopwatch", null, "Cronômetro", "Casa", 1, 2),
    PanelWidgetCatalogEntry("home_calculator", "home_calculator", null, "Calculadora", "Casa", 1, 2),
    PanelWidgetCatalogEntry("postit", "widget", "postit", "Recados / Post-it", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("redmine_summary", "widget", "redmine_summary", "Resumo do Redmine", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("next_event", "widget", "next_event", "Próximo evento", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("reminders_list", "widget", "reminders_list", "Lista de Lembretes", "Utilidades", 2, 2),
    PanelWidgetCatalogEntry("device_controls", "widget", "device_controls", "Controles do tablet", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("rest_shortcut", "widget", "rest_shortcut", "Modo descanso", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("quotes", "widget", "quotes", "Cotações", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("battery_network", "widget", "battery_network", "Bateria e rede", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("recipes", "widget", "recipes", "Receitas & TudoGostoso", "Utilidades", 2, 2),
    PanelWidgetCatalogEntry("timer_shortcut", "widget", "timer_shortcut", "Timer (atalho)", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("pomodoro_focus", "widget", "pomodoro_focus", "Foco / Pomodoro", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("world_clock", "widget", "world_clock", "Relógio Mundial", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("home_summary", "widget", "home_summary", "Resumo da Casa", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("water_tracker", "widget", "water_tracker", "Hidratação / Água", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("daily_quote", "widget", "daily_quote", "Frase do Dia", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("quick_scenes", "widget", "quick_scenes", "Cenas Rápidas", "Dispositivos", 2, 1),
    PanelWidgetCatalogEntry("climate_mini", "widget", "climate_mini", "Mini-controle de AC", "Dispositivos", 2, 1),
    PanelWidgetCatalogEntry("sensor_monitor", "widget", "sensor_monitor", "Monitor de Sensores", "Dispositivos", 2, 1),
    PanelWidgetCatalogEntry("security_checklist", "widget", "security_checklist", "Antes de Sair", "Dispositivos", 2, 1),
    PanelWidgetCatalogEntry("gate", "widget", "gate", "Portão", "Dispositivos", 1, 1),
    PanelWidgetCatalogEntry("photo_frame", "widget", "photo_frame", "Moldura de Fotos", "Utilidades", 2, 2),
    PanelWidgetCatalogEntry("weather_forecast", "widget", "weather_forecast", "Previsão Horas / 5 dias", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("habit_tracker", "widget", "habit_tracker", "Rastreador de Hábitos", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("countdown", "widget", "countdown", "Contagem Regressiva", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("mini_calendar", "widget", "mini_calendar", "Calendário Mensal", "Utilidades", 2, 2),
    PanelWidgetCatalogEntry("workday_clock", "widget", "workday_clock", "Ponto / Expediente", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("redmine_quick_log", "widget", "redmine_quick_log", "Lançar Horas Redmine", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("muse_prompts", "widget", "muse_prompts", "Prompts Rápidos Muse", "Apps", 2, 1),
    PanelWidgetCatalogEntry("spotify_favorites", "widget", "spotify_favorites", "Spotify Favoritos", "Apps", 2, 1),
    PanelWidgetCatalogEntry("news_headlines", "widget", "news_headlines", "Notícias (RSS)", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("wifi_qr", "widget", "wifi_qr", "QR Code do Wi-Fi", "Utilidades", 1, 1),
    PanelWidgetCatalogEntry("ambient_noise", "widget", "ambient_noise", "Som Ambiente", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("brazil_radio", "widget", "brazil_radio", "Rádio Brasil", "Utilidades", 2, 1),
    PanelWidgetCatalogEntry("muse", "widget", "muse", "Muse", "Apps", 1, 1),
    PanelWidgetCatalogEntry("muse_space", "widget", "muse_space", "Espaço do Muse", "Apps", 2, 2),
    PanelWidgetCatalogEntry("youtube", "widget", "youtube", "YouTube", "Apps", 1, 1),
    PanelWidgetCatalogEntry("custom_static", "widget", "custom_static", "Dispositivo sem ação (simular)", "Dispositivos", 1, 1),
    PanelWidgetCatalogEntry(DEVICE_GROUP, "widget", DEVICE_GROUP, "Grupo de dispositivos (widget_id: ids separados por vírgula)", "Dispositivos", 1, 1),
)

private fun catalogKeyOf(tile: PanelGridTile): String =
    if (tile.kind == "widget") tile.widget?.type ?: "empty" else tile.kind

private fun resolveTabTiles(tab: LumiTabConfig, config: HomeConfig, entities: List<HomeEntity>): List<PanelGridTile> =
    when (tab.kind) {
        "painel" -> config.panelLayout ?: PanelGridLogic.defaultLayout(config, entities)
        "inicio" -> config.homeLayout ?: PanelGridLogic.defaultHomeLayout()
        "custom" -> config.customTabLayouts[tab.id].orEmpty()
        else -> emptyList()
    }

private fun tabGridBounds(tab: LumiTabConfig): Pair<Int, Int> =
    when (tab.kind) {
        "inicio" -> PanelGridLogic.HOME_COLS to PanelGridLogic.HOME_ROWS
        else -> PanelGridLogic.COLS to PanelGridLogic.ROWS
    }

private fun updateTabTiles(
    config: HomeConfig,
    tab: LumiTabConfig,
    nextTiles: List<PanelGridTile>,
): HomeConfig = when (tab.kind) {
    "painel" -> config.copy(panelLayout = nextTiles)
    "inicio" -> config.copy(homeLayout = nextTiles)
    "custom" -> config.copy(customTabLayouts = config.customTabLayouts + (tab.id to nextTiles))
    else -> config
}

/** Builds a human- and Muse-readable JSON snapshot of all tabs, widgets, used/unused widgets, and preferences. */
internal object PanelLayoutSnapshotBuilder {
    fun buildJson(
        config: HomeConfig,
        entities: List<HomeEntity>,
        filePath: String? = null,
        filterTabId: String? = null,
        includeCatalog: Boolean = true,
    ): JsonObject {
        val allTabs = config.resolvedTabs()
        val usageTabsByKey = linkedMapOf<String, MutableSet<String>>()
        val usageCountByKey = linkedMapOf<String, Int>()

        val tabsJson = buildJsonArray {
            allTabs.forEach { tab ->
                val tiles = resolveTabTiles(tab, config, entities)
                tiles.forEach { tile ->
                    val key = catalogKeyOf(tile)
                    if (key != "empty") {
                        usageTabsByKey.getOrPut(key) { linkedSetOf() }.add(tab.id)
                        usageCountByKey[key] = (usageCountByKey[key] ?: 0) + 1
                    }
                }
                if (filterTabId.isNullOrBlank() || filterTabId == tab.id || filterTabId == tab.kind) {
                    val (cols, rows) = tabGridBounds(tab)
                    val supportsGrid = tab.kind in setOf("painel", "inicio", "custom")
                    add(
                        buildJsonObject {
                            put("id", tab.id)
                            put("label", tab.label)
                            put("kind", tab.kind)
                            put("supports_widgets", supportsGrid)
                            if (supportsGrid) {
                                put("cols", cols)
                                put("rows", rows)
                                put("free_cells", PanelGridLogic.freeCells(tiles, cols, rows))
                                put("used_cells", PanelGridLogic.usedCells(tiles))
                                put("widgets", buildJsonArray {
                                    tiles.forEach { add(tileToJson(it)) }
                                })
                            }
                        },
                    )
                }
            }
        }

        val usedKeys = usageCountByKey.keys
        val usedWidgetsJson = buildJsonArray {
            usedKeys.forEach { key ->
                val entry = panelWidgetCatalog.firstOrNull { it.key == key }
                add(
                    buildJsonObject {
                        put("key", key)
                        put("title", entry?.title ?: key)
                        put("category", entry?.category ?: "Personalizado")
                        put("count", usageCountByKey[key] ?: 0)
                        put("tabs", buildJsonArray {
                            usageTabsByKey[key].orEmpty().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                        })
                    },
                )
            }
        }
        val unusedWidgetsJson = buildJsonArray {
            panelWidgetCatalog.filter { it.key !in usedKeys }.forEach { entry ->
                add(catalogEntryToJson(entry))
            }
        }

        return buildJsonObject {
            put("updated_at_ms", System.currentTimeMillis())
            if (!filePath.isNullOrBlank()) put("file_path", filePath)
            put("grid", buildJsonObject {
                put("cols", PanelGridLogic.COLS)
                put("rows", PanelGridLogic.ROWS)
            })
            put("preferences", buildJsonObject {
                put("home_title", config.homeTitle)
                put("hide_top_tabs", config.hideTopTabs)
                put("panel_wallpaper", config.panelWallpaper)
                put("panel_card_style", buildJsonObject {
                    put("color", formatHexColor(config.panelCardStyle.color))
                    put("opacity", config.panelCardStyle.opacity)
                })
            })
            put("tabs", tabsJson)
            put("used_widgets", usedWidgetsJson)
            put("unused_widgets", unusedWidgetsJson)
            if (includeCatalog) {
                put("catalog", buildJsonArray {
                    panelWidgetCatalog.forEach { add(catalogEntryToJson(it)) }
                })
            }
        }
    }

    fun tileToJson(tile: PanelGridTile): JsonObject = buildJsonObject {
        put("uid", tile.uid)
        put("kind", tile.kind)
        put("col", tile.col)
        put("row", tile.row)
        put("col_span", tile.colSpan)
        put("row_span", tile.rowSpan)
        put("use_liquid_glass", tile.useLiquidGlass)
        tile.styleKey?.let { put("style_key", it) }
        tile.cardStyle?.let { style ->
            put("card_style", buildJsonObject {
                put("color", formatHexColor(style.color))
                put("opacity", style.opacity)
            })
        }
        tile.widget?.let { w ->
            put("widget", buildJsonObject {
                put("type", w.type)
                put("id", w.id)
                put("icon", w.icon)
                w.displayName?.let { put("display_name", it) }
                w.layout?.let { put("layout", it) }
                if (w.type == DEVICE_GROUP) {
                    put("lock_screen", w.lockScreen)
                    put("links", buildJsonObject { w.links.forEach { (id, action) -> put(id, action) } })
                }
            })
        }
    }

    private fun catalogEntryToJson(entry: PanelWidgetCatalogEntry): JsonObject = buildJsonObject {
        put("key", entry.key)
        put("kind", entry.kind)
        entry.widgetType?.let { put("widget_type", it) }
        put("title", entry.title)
        put("category", entry.category)
        put("default_col_span", entry.defaultColSpan)
        put("default_row_span", entry.defaultRowSpan)
    }

    private fun formatHexColor(argb: Long): String =
        String.format("#%08X", argb and 0xFFFFFFFFL)
}

/** Pure, unit-testable mutations for Muse commands modifying Lumi Home tabs, widgets, and preferences. */
internal object PanelLayoutMutator {
    fun addWidget(
        config: HomeConfig,
        entities: List<HomeEntity>,
        tabId: String?,
        kind: String?,
        widgetType: String?,
        widgetId: String?,
        icon: String?,
        displayName: String?,
        colSpan: Int?,
        rowSpan: Int?,
        col: Int?,
        row: Int?,
        useLiquidGlass: Boolean?,
        colorArgb: Long?,
        opacity: Float?,
    ): Result<Pair<HomeConfig, JsonObject>> = runCatching {
        val tab = findEditableTab(config, tabId ?: "painel")
            ?: error("Aba '$tabId' não encontrada ou não suporta widgets.")
        val (cols, rows) = tabGridBounds(tab)
        val currentTiles = resolveTabTiles(tab, config, entities)

        val resolvedKind = kind?.trim()?.takeIf { it.isNotEmpty() } ?: "widget"
        val resolvedType = widgetType?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (resolvedKind == "widget") error("Informe widget_type ao adicionar kind='widget'.") else null

        val catalogEntry = panelWidgetCatalog.firstOrNull {
            if (resolvedKind == "widget") it.widgetType == resolvedType else it.kind == resolvedKind
        }
        val reqColSpan = (colSpan ?: catalogEntry?.defaultColSpan ?: 1).coerceIn(1, cols)
        val reqRowSpan = (rowSpan ?: catalogEntry?.defaultRowSpan ?: 1).coerceIn(1, rows)

        val widget = if (resolvedKind == "widget" && resolvedType == DEVICE_GROUP) {
            val ids = widgetId.orEmpty().split(',').map { it.trim() }.filter { it.substringBefore('.') in deviceTypeLabels }
            require(ids.isNotEmpty()) { "Informe em widget_id os dispositivos do grupo, separados por vírgula." }
            PanelWidget(DEVICE_GROUP, DEVICE_GROUP_ID).bound(
                iconKey = icon?.trim()?.takeIf { it.isNotEmpty() } ?: "luz",
                label = displayName?.trim()?.takeIf { it.isNotEmpty() },
                binding = WidgetBinding(ids.associateWith(::defaultLinkAction)),
            )
        } else if (resolvedKind == "widget" && resolvedType != null) {
            PanelWidget(
                type = resolvedType,
                id = widgetId?.trim()?.takeIf { it.isNotEmpty() } ?: if (resolvedType == "custom_static") "unlinked" else "default",
                icon = icon?.trim()?.takeIf { it.isNotEmpty() } ?: if (resolvedType == "custom_static") "luz" else "automatico",
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
            )
        } else null

        val addedTiles = PanelGridLogic.addTile(
            tiles = currentTiles,
            kind = resolvedKind,
            colSpan = reqColSpan,
            rowSpan = reqRowSpan,
            widget = widget,
            cols = cols,
            rows = rows,
        ) ?: error("Sem espaço livre na aba '${tab.label}' (${cols}×${rows}).")

        var addedTile = addedTiles.last()
        var finalTiles = addedTiles

        if (col != null && row != null) {
            val moved = PanelGridLogic.moveTile(finalTiles, addedTile.uid, col, row, cols = cols, rows = rows)
            finalTiles = moved
            addedTile = moved.firstOrNull { it.uid == addedTile.uid } ?: addedTile
        }

        val styledTile = addedTile.copy(
            useLiquidGlass = useLiquidGlass ?: addedTile.useLiquidGlass || colorArgb != null || opacity != null,
            cardStyle = if (colorArgb != null || opacity != null) {
                CardStyle(
                    color = colorArgb ?: config.panelCardStyle.color,
                    opacity = (opacity ?: config.panelCardStyle.opacity).coerceIn(0f, 1f),
                )
            } else addedTile.cardStyle,
        )
        finalTiles = finalTiles.map { if (it.uid == styledTile.uid) styledTile else it }
        val updatedConfig = updateTabTiles(config, tab, finalTiles)
        updatedConfig to buildJsonObject {
            put("tab_id", tab.id)
            put("tile", PanelLayoutSnapshotBuilder.tileToJson(styledTile))
            put("free_cells", PanelGridLogic.freeCells(finalTiles, cols, rows))
        }
    }

    fun updateWidget(
        config: HomeConfig,
        entities: List<HomeEntity>,
        uid: String,
        tabId: String?,
        col: Int?,
        row: Int?,
        colSpan: Int?,
        rowSpan: Int?,
        icon: String?,
        displayName: String?,
        linkedEntityId: String?,
        unlinkToSimulated: Boolean?,
        useLiquidGlass: Boolean?,
        colorArgb: Long?,
        opacity: Float?,
        resetStyle: Boolean?,
    ): Result<Pair<HomeConfig, JsonObject>> = runCatching {
        val cleanUid = uid.trim().ifEmpty { error("Informe o uid do widget.") }
        val tabs = config.resolvedTabs().filter { it.kind in setOf("painel", "inicio", "custom") }
        val candidateTabs = if (!tabId.isNullOrBlank()) {
            tabs.filter { it.id == tabId || it.kind == tabId }
        } else tabs

        val located = candidateTabs.firstNotNullOfOrNull { tab ->
            val tiles = resolveTabTiles(tab, config, entities)
            tiles.firstOrNull { it.uid == cleanUid }?.let { Triple(tab, tiles, it) }
        } ?: error("Widget '$cleanUid' não encontrado.")

        val (tab, initialTiles, initialTile) = located
        val (cols, rows) = tabGridBounds(tab)
        var tiles = initialTiles
        var current = initialTile

        if (colSpan != null || rowSpan != null) {
            val next = PanelGridLogic.resizeTile(
                tiles = tiles,
                uid = cleanUid,
                newColSpan = colSpan ?: current.colSpan,
                newRowSpan = rowSpan ?: current.rowSpan,
                cols = cols,
                rows = rows,
            ) ?: error("Sem espaço para redimensionar '$cleanUid'.")
            tiles = next
            current = tiles.first { it.uid == cleanUid }
        }
        if (col != null || row != null) {
            tiles = PanelGridLogic.moveTile(
                tiles = tiles,
                uid = cleanUid,
                targetCol = col ?: current.col,
                targetRow = row ?: current.row,
                cols = cols,
                rows = rows,
            )
            current = tiles.first { it.uid == cleanUid }
        }

        val updatedWidget = current.widget?.let { w ->
            val newType = when {
                unlinkToSimulated == true -> "custom_static"
                !linkedEntityId.isNullOrBlank() -> "entity"
                else -> w.type
            }
            val newId = when {
                unlinkToSimulated == true -> "unlinked"
                !linkedEntityId.isNullOrBlank() -> linkedEntityId.trim()
                else -> w.id
            }
            val relinked = newType != w.type
            w.copy(
                type = newType,
                id = newId,
                links = if (relinked) emptyMap() else w.links,
                lockScreen = !relinked && w.lockScreen,
                icon = icon?.trim()?.takeIf { it.isNotEmpty() } ?: w.icon,
                displayName = if (displayName != null) displayName.trim().takeIf { it.isNotEmpty() } else w.displayName,
            )
        }

        val updatedStyle = when {
            resetStyle == true -> null
            colorArgb != null || opacity != null -> {
                val base = current.cardStyle ?: config.panelCardStyle
                CardStyle(
                    color = colorArgb ?: base.color,
                    opacity = (opacity ?: base.opacity).coerceIn(0f, 1f),
                )
            }
            else -> current.cardStyle
        }
        val updatedGlass = when {
            resetStyle == true -> false
            useLiquidGlass != null -> useLiquidGlass
            colorArgb != null || opacity != null -> true
            else -> current.useLiquidGlass
        }

        val updatedTile = current.copy(
            widget = updatedWidget,
            cardStyle = updatedStyle,
            useLiquidGlass = updatedGlass,
        )
        tiles = tiles.map { if (it.uid == cleanUid) updatedTile else it }
        val updatedConfig = updateTabTiles(config, tab, tiles)
        updatedConfig to buildJsonObject {
            put("tab_id", tab.id)
            put("tile", PanelLayoutSnapshotBuilder.tileToJson(updatedTile))
        }
    }

    fun removeWidget(
        config: HomeConfig,
        entities: List<HomeEntity>,
        uid: String?,
        tabId: String?,
        widgetType: String?,
        displayName: String?,
    ): Result<Pair<HomeConfig, JsonObject>> = runCatching {
        val tabs = config.resolvedTabs().filter { it.kind in setOf("painel", "inicio", "custom") }
        val candidateTabs = if (!tabId.isNullOrBlank()) {
            tabs.filter { it.id == tabId || it.kind == tabId }
        } else tabs

        val cleanUid = uid?.trim().orEmpty()
        val cleanType = widgetType?.trim().orEmpty()
        val cleanName = displayName?.trim().orEmpty()
        require(cleanUid.isNotEmpty() || cleanType.isNotEmpty() || cleanName.isNotEmpty()) {
            "Informe uid, widget_type ou display_name para remover um widget."
        }

        val located = candidateTabs.firstNotNullOfOrNull { tab ->
            val tiles = resolveTabTiles(tab, config, entities)
            val match = tiles.firstOrNull { t ->
                when {
                    cleanUid.isNotEmpty() -> t.uid == cleanUid
                    cleanType.isNotEmpty() && cleanName.isNotEmpty() ->
                        (t.widget?.type.equals(cleanType, ignoreCase = true) || t.kind.equals(cleanType, ignoreCase = true)) &&
                            (t.widget?.displayName?.equals(cleanName, ignoreCase = true) == true)
                    cleanType.isNotEmpty() ->
                        t.widget?.type.equals(cleanType, ignoreCase = true) || t.kind.equals(cleanType, ignoreCase = true)
                    else -> t.widget?.displayName?.equals(cleanName, ignoreCase = true) == true
                }
            }
            match?.let { Triple(tab, tiles, it) }
        } ?: error("Nenhum widget correspondente encontrado para remover.")

        val (tab, tiles, removed) = located
        val (cols, rows) = tabGridBounds(tab)
        val remaining = PanelGridLogic.removeTile(tiles, removed.uid)
        val updatedConfig = updateTabTiles(config, tab, remaining)
        updatedConfig to buildJsonObject {
            put("removed_uid", removed.uid)
            put("tab_id", tab.id)
            put("free_cells", PanelGridLogic.freeCells(remaining, cols, rows))
        }
    }

    fun manageTab(
        config: HomeConfig,
        action: String,
        tabId: String?,
        label: String?,
        index: Int?,
    ): Result<Pair<HomeConfig, JsonObject>> = runCatching {
        val currentTabs = config.resolvedTabs().toMutableList()
        when (action.trim().lowercase()) {
            "add" -> {
                val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() }
                    ?: error("Informe label para criar uma aba.")
                val id = tabId?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "custom_${UUID.randomUUID().toString().take(8)}"
                require(currentTabs.none { it.id == id }) { "Já existe uma aba com id '$id'." }
                val newTab = LumiTabConfig(id = id, label = cleanLabel, kind = "custom")
                val targetIndex = index?.coerceIn(0, currentTabs.size) ?: currentTabs.size
                currentTabs.add(targetIndex, newTab)
                config.copy(tabs = currentTabs) to buildJsonObject {
                    put("action", "add")
                    put("tab_id", newTab.id)
                    put("label", newTab.label)
                    put("tab_count", currentTabs.size)
                }
            }
            "rename" -> {
                val cleanId = tabId?.trim()?.takeIf { it.isNotEmpty() } ?: error("Informe tab_id.")
                val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() } ?: error("Informe label.")
                val idx = currentTabs.indexOfFirst { it.id == cleanId || it.kind == cleanId }
                require(idx >= 0) { "Aba '$cleanId' não encontrada." }
                currentTabs[idx] = currentTabs[idx].copy(label = cleanLabel)
                config.copy(tabs = currentTabs) to buildJsonObject {
                    put("action", "rename")
                    put("tab_id", currentTabs[idx].id)
                    put("label", cleanLabel)
                }
            }
            "remove" -> {
                val cleanId = tabId?.trim()?.takeIf { it.isNotEmpty() } ?: error("Informe tab_id.")
                require(currentTabs.size > 1) { "Não é possível remover a última aba." }
                val idx = currentTabs.indexOfFirst { it.id == cleanId || it.kind == cleanId }
                require(idx >= 0) { "Aba '$cleanId' não encontrada." }
                val removed = currentTabs.removeAt(idx)
                config.copy(tabs = currentTabs) to buildJsonObject {
                    put("action", "remove")
                    put("removed_tab_id", removed.id)
                    put("tab_count", currentTabs.size)
                }
            }
            "reorder" -> {
                val cleanId = tabId?.trim()?.takeIf { it.isNotEmpty() } ?: error("Informe tab_id.")
                val targetIndex = index ?: error("Informe index.")
                val from = currentTabs.indexOfFirst { it.id == cleanId || it.kind == cleanId }
                require(from >= 0) { "Aba '$cleanId' não encontrada." }
                val moved = currentTabs.removeAt(from)
                val to = targetIndex.coerceIn(0, currentTabs.size)
                currentTabs.add(to, moved)
                config.copy(tabs = currentTabs) to buildJsonObject {
                    put("action", "reorder")
                    put("tab_id", moved.id)
                    put("index", to)
                }
            }
            "reset" -> {
                config.copy(tabs = null) to buildJsonObject {
                    put("action", "reset")
                    put("tab_count", defaultLumiTabs.size)
                }
            }
            else -> error("Ação inválida: '$action'. Use add, rename, remove, reorder ou reset.")
        }
    }

    fun updatePrefs(
        config: HomeConfig,
        homeTitle: String?,
        hideTopTabs: Boolean?,
    ): Result<Pair<HomeConfig, JsonObject>> = runCatching {
        val next = config.copy(
            homeTitle = homeTitle?.trim()?.takeIf { it.isNotEmpty() } ?: config.homeTitle,
            hideTopTabs = hideTopTabs ?: config.hideTopTabs,
        )
        next to buildJsonObject {
            put("home_title", next.homeTitle)
            put("hide_top_tabs", next.hideTopTabs)
        }
    }

    fun parseColorArg(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        val value = clean.toLongOrNull(16) ?: return null
        return if (clean.length <= 6) (0xFF000000L or value) else value
    }

    private fun findEditableTab(config: HomeConfig, tabId: String): LumiTabConfig? {
        val tabs = config.resolvedTabs()
        val match = tabs.firstOrNull { it.id == tabId || it.kind == tabId } ?: return null
        return match.takeIf { it.kind in setOf("painel", "inicio", "custom") }
    }
}
