package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class LumiTabConfig(
    val id: String,
    val label: String,
    val kind: String, // "painel", "inicio", "timer", "musica", "custom"
)

internal val defaultLumiTabs: List<LumiTabConfig> = listOf(
    LumiTabConfig("painel", "Início", "painel"),
    LumiTabConfig("inicio", "Casa", "inicio"),
    LumiTabConfig("timer", "Timer", "timer"),
    LumiTabConfig("musica", "Música", "musica"),
)

@Serializable
enum class LumiStartupDestination(val label: String) {
    LUMI_HOME("LumiHome"),
    WORK("Painel de trabalho"),
}

/** Preferências da integração. Ambiente ausente do mapa usa a associação automática por nome. */
@Serializable
data class HomeConfig(
    val rooms: Map<String, List<String>> = emptyMap(),
    val chips: List<QuickChip> = defaultChips,
    val panelWidgets: List<PanelWidget?>? = null,
    val panelLayout: List<PanelGridTile>? = null,
    val homeLayout: List<PanelGridTile>? = null,
    val tabs: List<LumiTabConfig>? = null,
    val customTabLayouts: Map<String, List<PanelGridTile>> = emptyMap(),
    val cameraTileSelections: Map<String, String> = emptyMap(),
    val panelWallpaper: String = "original",
    val panelCardStyle: CardStyle = CardStyle(),
    val panelCardOverrides: Map<String, CardStyle> = emptyMap(),
    val homeTitle: String = "Minha Casa",
    val hideTopTabs: Boolean = false,
    val startupDestination: LumiStartupDestination = LumiStartupDestination.LUMI_HOME,
)

internal fun HomeConfig.resolvedTabs(): List<LumiTabConfig> =
    tabs?.takeIf { it.isNotEmpty() } ?: defaultLumiTabs

@Serializable
data class PanelGridTile(
    val uid: String,
    val kind: String, // "room", "clock", "weather", "camera", "music", "widget"
    val col: Int,
    val row: Int,
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val styleKey: String? = null,
    val widget: PanelWidget? = null,
    val cardStyle: CardStyle? = null,
    val useLiquidGlass: Boolean = false,
)

@Serializable
data class PanelWidget(
    val type: String,
    val id: String,
    val icon: String = "automatico",
    val displayName: String? = null,
    val layout: String? = null, // null = auto, "grid" = 2x2, "row" = 1 linha
    /** Só em "device_group": cada entidade e a ação "on", "off" ou "run" usada antes de bloquear a tela. */
    val links: Map<String, String> = emptyMap(),
    val lockScreen: Boolean = false,
)

internal fun automaticPanelWidgets(entities: List<HomeEntity>, config: HomeConfig): List<PanelWidget?> {
    val room = roomEntities(entities, "Cozinha", config)
    val devices = entities.filter { it.domain in setOf("light", "switch", "fan", "lock") && it !in room }
        .sortedWith(compareByDescending<HomeEntity> { it.available }.thenBy { it.name }).take(4)
    return List(4) { devices.getOrNull(it)?.let { entity -> PanelWidget("entity", entity.id) } }
}

internal val roomDomains = setOf("light", "switch", "climate", "fan", "cover", "media_player")

internal fun roomEntities(all: List<HomeEntity>, room: String, config: HomeConfig): List<HomeEntity> {
    val chosen = config.rooms[room]
    if (chosen != null) return all.filter { it.domain in roomDomains && it.id in chosen }
    // Câmeras, climatizadores e players expõem switches de ajuste (sirene, privacidade, não perturbe).
    // Eles ficam fora do automático para o botão do ambiente não os acionar.
    val parents = all.filter { it.domain in setOf("camera", "climate", "media_player") }
        .map { it.id.substringAfter('.') + "_" }
    return all.filter { entity ->
        entity.domain in roomDomains &&
            normalized(entity.name + " " + entity.id).contains(normalized(room)) &&
            !(entity.domain in setOf("light", "switch") &&
                parents.any { entity.id.substringAfter('.').startsWith(it) })
    }
}

/** Reduz um link copiado do navegador (ex.: https://casa.com/home) à raiz do servidor, onde fica a API. */
internal fun homeBaseUrl(raw: String): String {
    val url = raw.trim()
    val uri = runCatching { URI(url) }.getOrNull()
    if (uri?.host == null || uri.userInfo != null) return url
    return "${uri.scheme.lowercase()}://${uri.rawAuthority}"
}

/** Aceita HTTPS em qualquer endereço e HTTP somente na rede local. */
internal fun validateHomeUrl(url: String) {
    val uri = runCatching { URI(url) }.getOrNull()
    val host = uri?.host?.lowercase()
    require(uri != null && host != null) { "Endereço inválido. Exemplo: http://192.168.0.10:8123" }
    val octets = host.split('.').map { it.toIntOrNull() ?: -1 }
    val privateIp = octets.size == 4 && octets.all { it in 0..255 } && (
        octets[0] == 10 || octets[0] == 127 ||
            (octets[0] == 192 && octets[1] == 168) ||
            (octets[0] == 172 && octets[1] in 16..31)
        )
    val local = host == "localhost" || host.endsWith(".local") || privateIp
    require(uri.userInfo == null && uri.query == null && uri.fragment == null &&
        (uri.scheme == "https" || (uri.scheme == "http" && local))) {
        "Use HTTPS ou HTTP em um endereço local."
    }
}
