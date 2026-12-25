package com.personalcontrol.center.feature.lumihome

import kotlinx.serialization.Serializable
import java.net.URI

/** Preferências da integração. Ambiente ou cena ausente do mapa usa a associação automática por nome. */
@Serializable
data class HomeConfig(
    val rooms: Map<String, List<String>> = emptyMap(),
    val scenes: Map<String, String> = emptyMap(),
    val refreshSeconds: Int = 30,
)

internal val refreshOptions = listOf(10 to "10 s", 30 to "30 s", 60 to "1 min", 300 to "5 min")
internal val roomDomains = setOf("light", "switch", "climate", "fan", "cover", "media_player")
internal val sceneDomains = setOf("scene", "script")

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

internal fun sceneEntity(all: List<HomeEntity>, scene: String, config: HomeConfig): HomeEntity? {
    val chosen = config.scenes[scene]
    val key: (String) -> String = { normalized(it).replace(Regex("[^a-z0-9]"), "") }
    return all.firstOrNull {
        it.domain in sceneDomains && if (chosen != null) it.id == chosen else key(it.name) == key(scene)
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
