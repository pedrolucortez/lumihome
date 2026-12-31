package com.personalcontrol.center.core.synchronization

import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.database.SyncStatusDao
import com.personalcontrol.center.core.database.SyncStatusEntity
import com.personalcontrol.center.core.database.WidgetConfigDao
import com.personalcontrol.center.core.database.WidgetConfigEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncState(val label: String) {
    SYNCED("Sincronizado"),
    SYNCING("Sincronizando"),
    DISCONNECTED("Desconectado"),
    ERROR("Erro"),
    STALE("Dados desatualizados"),
    AWAITING_AUTH("Aguardando autenticação"),
}

@Singleton
class SyncCoordinator @Inject constructor(
    private val syncStatusDao: SyncStatusDao,
    private val widgetConfigDao: WidgetConfigDao,
    private val logger: AppLogger,
) {
    private val serviceMutexes = ConcurrentHashMap<ServiceType, Mutex>()

    suspend fun ensureDefaultsSeeded() {
        val now = System.currentTimeMillis()
        val defaultWidgets = ServiceType.entries.map { service ->
            WidgetConfigEntity(
                serviceType = service.name,
                isVisible = true,
                displayOrder = service.defaultOrder,
                updatedAt = now,
            )
        }
        widgetConfigDao.insertDefaults(defaultWidgets)

        val defaultStatuses = ServiceType.entries.map { service ->
            SyncStatusEntity(
                serviceType = service.name,
                state = if (service.isLocalOnly) SyncState.SYNCED.name else SyncState.DISCONNECTED.name,
                authState = if (service.isLocalOnly) "LOCAL" else "MISSING",
                lastSyncedAt = if (service.isLocalOnly) now else null,
                nextSyncAt = null,
                lastError = null,
                updatedAt = now,
            )
        }
        syncStatusDao.insertDefaults(defaultStatuses)
        logger.info("Sync", "Estado inicial de widgets e sincronização garantido")
    }

    suspend fun runIsolated(
        service: ServiceType,
        authStateOverride: String? = null,
        waitForRunning: Boolean = false,
        block: suspend () -> Result<Unit>,
    ) {
        val mutex = serviceMutexes.getOrPut(service) { Mutex() }
        if (waitForRunning) {
            mutex.lock()
        } else if (!mutex.tryLock()) {
            return
        }
        val resolvedAuth = authStateOverride ?: if (service.isLocalOnly) "LOCAL" else "CONNECTED"
        try {
            val start = System.currentTimeMillis()
            syncStatusDao.upsert(
                SyncStatusEntity(
                    serviceType = service.name,
                    state = SyncState.SYNCING.name,
                    authState = resolvedAuth,
                    lastSyncedAt = null,
                    nextSyncAt = null,
                    lastError = null,
                    updatedAt = start,
                ),
            )
            val result = block()
            val end = System.currentTimeMillis()
            if (result.isSuccess) {
                syncStatusDao.upsert(
                    SyncStatusEntity(
                        serviceType = service.name,
                        state = SyncState.SYNCED.name,
                        authState = resolvedAuth,
                        lastSyncedAt = end,
                        nextSyncAt = null,
                        lastError = null,
                        updatedAt = end,
                    ),
                )
            } else {
                val message = result.exceptionOrNull()?.message ?: "Falha na sincronização"
                logger.error(service.shortName, message, result.exceptionOrNull())
                syncStatusDao.upsert(
                    SyncStatusEntity(
                        serviceType = service.name,
                        state = SyncState.ERROR.name,
                        authState = resolvedAuth,
                        lastSyncedAt = null,
                        nextSyncAt = null,
                        lastError = message,
                        updatedAt = end,
                    ),
                )
            }
        } finally {
            mutex.unlock()
        }
    }
}
