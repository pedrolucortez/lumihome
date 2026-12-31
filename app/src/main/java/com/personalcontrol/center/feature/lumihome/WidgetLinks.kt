package com.personalcontrol.center.feature.lumihome

internal const val DEVICE_GROUP = "device_group"
internal const val DEVICE_GROUP_ID = "group"

/** Tudo que um widget de dispositivo aciona: [links] associa cada entidade a "on", "off" ou "run". */
internal data class WidgetBinding(
    val links: Map<String, String> = emptyMap(),
    val lockScreen: Boolean = false,
) {
    val isEmpty get() = links.isEmpty() && !lockScreen

    fun toggled(id: String): WidgetBinding =
        copy(links = if (id in links) links - id else links + (id to defaultLinkAction(id)))
}

internal fun defaultLinkAction(id: String): String = if (id.substringBefore('.') in runnable) "run" else "off"

internal fun PanelWidget.binding(): WidgetBinding = when (type) {
    "entity" -> WidgetBinding(mapOf(id to defaultLinkAction(id)))
    DEVICE_GROUP -> WidgetBinding(links, lockScreen)
    else -> WidgetBinding()
}

/** Um único dispositivo continua sendo um widget comum, com os controles próprios dele. */
internal fun PanelWidget.bound(iconKey: String, label: String?, binding: WidgetBinding): PanelWidget {
    val base = copy(icon = iconKey, displayName = label, links = emptyMap(), lockScreen = false)
    return when {
        binding.isEmpty -> base.copy(type = "custom_static", id = "unlinked")
        binding.links.size == 1 && !binding.lockScreen -> base.copy(type = "entity", id = binding.links.keys.first())
        else -> base.copy(
            type = DEVICE_GROUP,
            id = DEVICE_GROUP_ID,
            links = binding.links,
            lockScreen = binding.lockScreen,
        )
    }
}

/** Dispositivos que definem se o grupo está ligado. Cenas e fechaduras não contam. */
private fun switchable(id: String) = id.substringBefore('.').let { it !in runnable && it != "lock" }

internal fun groupActiveCount(links: Map<String, String>, entities: List<HomeEntity>): Int =
    entities.count { it.id in links && switchable(it.id) && it.isActiveDevice }

/**
 * Ações de um toque no grupo. Sem bloqueio de tela, todos andam juntos: se algo está ligado, desliga tudo.
 * Com bloqueio, vale a ação escolhida para cada um. Um grupo tranca fechaduras, mas nunca destranca.
 */
internal fun groupActions(binding: WidgetBinding, entities: List<HomeEntity>): Map<String, String> {
    val links = binding.links
    if (binding.lockScreen) {
        return links.mapValues { (id, action) ->
            when {
                id.substringBefore('.') in runnable -> "run"
                switchable(id) && action == "on" -> "on"
                else -> "off"
            }
        }
    }
    val turnOn = if (links.keys.any(::switchable)) groupActiveCount(links, entities) == 0
        else links.keys.any { it.substringBefore('.') in runnable }
    return links.keys.mapNotNull { id ->
        when {
            switchable(id) -> id to if (turnOn) "on" else "off"
            id.substringBefore('.') == "lock" -> if (turnOn) null else id to "off"
            else -> if (turnOn) id to "run" else null
        }
    }.toMap()
}

internal fun groupCommands(actions: Map<String, String>): List<HomeCommand> {
    val (locks, others) = actions.entries.partition { it.key.startsWith("lock.") }
    val commands = chipCommands(others.associate { it.key to it.value })
    return if (locks.isEmpty()) commands else commands + HomeCommand("lock", "lock", locks.map { it.key })
}

internal val deviceTypeLabels = linkedMapOf(
    "light" to "Luzes",
    "switch" to "Tomadas e interruptores",
    "climate" to "Ar-condicionado",
    "fan" to "Ventiladores",
    "cover" to "Persianas e portões",
    "lock" to "Fechaduras",
    "media_player" to "TV e mídia",
    "scene" to "Cenas",
    "script" to "Scripts",
    "automation" to "Automações",
)

/** Valor de [DeviceFilter.room] para o que não pertence a nenhum ambiente. */
internal const val NO_ROOM = ""

internal data class DeviceFilter(
    val room: String? = null,
    val type: String? = null,
    val onlyActive: Boolean = false,
    val onlySelected: Boolean = false,
) {
    val isActive get() = room != null || type != null || onlyActive || onlySelected
}

/**
 * Dispositivos por ambiente. Vale a escolha feita em Configurações → Ambientes. Sem escolha, ou para tipos que
 * aquela tela não oferece (fechaduras, cenas), vale o nome.
 */
internal fun devicesByRoom(all: List<HomeEntity>, config: HomeConfig): Map<String, Set<String>> =
    (rooms + config.rooms.keys).distinct().associateWith { room ->
        val chosen = config.rooms[room]
        val key = normalized(room)
        all.filter {
            if (chosen != null && it.domain in roomDomains) it.id in chosen
            else normalized(it.name + " " + it.id).contains(key)
        }.mapTo(linkedSetOf()) { it.id }
    }

internal fun filterDevices(
    all: List<HomeEntity>,
    byRoom: Map<String, Set<String>>,
    filter: DeviceFilter,
    query: String = "",
    selected: Set<String> = emptySet(),
): List<HomeEntity> {
    val search = normalized(query.trim())
    val assigned = if (filter.room == NO_ROOM) byRoom.values.flatten().toSet() else emptySet()
    return all.filter { entity ->
        val inRoom = when (filter.room) {
            null -> true
            NO_ROOM -> entity.id !in assigned
            else -> entity.id in byRoom[filter.room].orEmpty()
        }
        inRoom &&
            (filter.type == null || entity.domain == filter.type) &&
            (!filter.onlyActive || entity.isActiveDevice) &&
            (!filter.onlySelected || entity.id in selected) &&
            normalized(entity.name + " " + entity.id).contains(search)
    }
}
