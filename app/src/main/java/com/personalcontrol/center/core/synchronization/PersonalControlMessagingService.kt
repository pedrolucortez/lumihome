package com.personalcontrol.center.core.synchronization

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.database.DotDao
import com.personalcontrol.center.core.database.DotRecordEntity
import com.personalcontrol.center.core.database.MuseAlertEntity
import com.personalcontrol.center.core.database.MuseDao
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives push events (when google-services.json and a backend emitter are configured)
 * for Muse alerts and Dot records, persisting directly to Room for offline-first UI.
 */
@AndroidEntryPoint
class PersonalControlMessagingService : FirebaseMessagingService() {

    @Inject lateinit var museDao: MuseDao
    @Inject lateinit var dotDao: DotDao
    @Inject lateinit var logger: AppLogger

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        logger.info("FCM", "Token FCM atualizado (comprimento=${token.length})")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"] ?: return
        val now = System.currentTimeMillis()
        scope.launch {
            runCatching {
                when (type) {
                    "muse_alert" -> {
                        val id = data["id"] ?: "fcm_$now"
                        museDao.upsertAlerts(
                            listOf(
                                MuseAlertEntity(
                                    id = id,
                                    title = data["title"] ?: "Alerta Muse",
                                    preview = data["preview"] ?: "",
                                    fullDescription = data["description"] ?: data["preview"].orEmpty(),
                                    category = data["category"] ?: "Sistema",
                                    source = data["source"] ?: "FCM",
                                    sourceUrl = data["source_url"],
                                    metadataJson = data["metadata"],
                                    createdAt = data["created_at"]?.toLongOrNull() ?: now,
                                    isRead = false,
                                    updatedAt = now,
                                ),
                            ),
                        )
                    }
                    "dot_record" -> {
                        val id = data["id"] ?: "dot_fcm_$now"
                        dotDao.upsertRecords(
                            listOf(
                                DotRecordEntity(
                                    id = id,
                                    title = data["title"] ?: "Registro Dot",
                                    summary = data["summary"] ?: "",
                                    transcript = data["transcript"] ?: data["summary"].orEmpty(),
                                    audioUrl = data["audio_url"],
                                    audioDurationMs = data["audio_duration_ms"]?.toLongOrNull(),
                                    tagsCsv = data["tags"] ?: "",
                                    createdAt = data["created_at"]?.toLongOrNull() ?: now,
                                    isRead = false,
                                    updatedAt = now,
                                ),
                            ),
                        )
                    }
                }
            }.onFailure { error ->
                logger.error("FCM", "Erro ao processar push '$type'", error)
            }
        }
    }
}
