package com.personalcontrol.center.integrations.deck

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class DeckEndpoint(val macId: String?, val name: String, val host: String, val port: Int)

/** Procura Macs com o Lumi Deck aberto na rede local (Bonjour). */
@Singleton
class DeckDiscovery @Inject constructor(@ApplicationContext context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    fun macs(): Flow<List<DeckEndpoint>> = callbackFlow {
        val found = linkedMapOf<String, DeckEndpoint>()
        // O NsdManager resolve um serviço por vez.
        val queue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        launch {
            for (service in queue) {
                withTimeoutOrNull(4_000) { resolve(service) }?.let {
                    found[service.serviceName] = it
                    trySend(found.values.toList())
                }
            }
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, code: Int) { close() }
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
            override fun onServiceFound(service: NsdServiceInfo) { queue.trySend(service) }
            override fun onServiceLost(service: NsdServiceInfo) = Unit
        }
        trySend(emptyList())
        nsd.discoverServices("_lumideck._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            queue.close()
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
    }

    @Suppress("DEPRECATION") // O substituto só existe a partir da API 34.
    private suspend fun resolve(service: NsdServiceInfo): DeckEndpoint? = suspendCancellableCoroutine { done ->
        nsd.resolveService(service, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) { if (done.isActive) done.resume(null) }
            override fun onServiceResolved(info: NsdServiceInfo) {
                val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    info.hostAddresses.firstOrNull { it is Inet4Address } ?: info.hostAddresses.firstOrNull()
                } else info.host
                val endpoint = address?.hostAddress?.let {
                    DeckEndpoint(info.attributes["id"]?.decodeToString(), info.serviceName, it, info.port)
                }
                if (done.isActive) done.resume(endpoint)
            }
        })
    }
}
