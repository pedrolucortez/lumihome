package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress

private const val RTSP_PORT = 554

/** Endereços vizinhos na mesma faixa /24, sem o próprio aparelho. */
internal fun neighborHosts(address: String): List<String> {
    val prefix = address.substringBeforeLast('.')
    return (1..254).map { "$prefix.$it" }.filter { it != address }
}

/** Procura, no Wi-Fi atual, aparelhos com a porta RTSP aberta. Não envia usuário nem senha. */
internal suspend fun findRtspCameras(context: Context): Result<List<String>> = withContext(Dispatchers.IO) {
    val (network, address) = wifiAddress(context)
        ?: return@withContext Result.failure(IllegalStateException("Conecte o celular ao Wi-Fi das câmeras."))
    val limit = Semaphore(48)
    val found = coroutineScope {
        neighborHosts(address).map { host ->
            async { limit.withPermit { host.takeIf { hasOpenPort(network, it) } } }
        }.awaitAll().filterNotNull()
    }
    Result.success(found)
}

@Suppress("DEPRECATION") // allNetworks encontra o Wi-Fi mesmo com VPN ativa.
private fun wifiAddress(context: Context): Pair<Network, String>? {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return manager.allNetworks.firstNotNullOfOrNull { network ->
        val capabilities = manager.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
        val wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        if (!wifi) return@firstNotNullOfOrNull null
        manager.getLinkProperties(network)?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress?.let { network to it }
    }
}

private fun hasOpenPort(network: Network, host: String): Boolean = runCatching {
    network.socketFactory.createSocket().use { it.connect(InetSocketAddress(host, RTSP_PORT), 1_200) }
}.isSuccess
