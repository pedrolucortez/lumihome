package com.personalcontrol.center.integrations.gmail

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.NotificationTonePlayer
import com.personalcontrol.center.core.common.SoundEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class GmailNotificationItem(
    val key: String,
    val sender: String,
    val subject: String,
    val snippet: String,
    val receivedAtMs: Long,
    val canMarkRead: Boolean = false,
    val canArchive: Boolean = false,
)

data class GmailAlertSnapshot(
    val items: List<GmailNotificationItem> = emptyList(),
    val unreadCount: Int = 0,
    val hasNewUnseen: Boolean = false,
    val hasNotificationAccess: Boolean = false,
)

/**
 * Tracks active Gmail notifications via the already-authorized NotificationListenerService.
 * 100% free, real-time, and keeps everything strictly in memory on the device.
 */
@Singleton
class GmailNotificationBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val logger: AppLogger,
    private val tones: NotificationTonePlayer,
) {
    private val lock = Any()
    private val activeEmails = LinkedHashMap<String, GmailNotificationItem>()
    private val actionIntents = HashMap<String, Pair<PendingIntent?, PendingIntent?>>()
    private var lastSeenTimestampMs: Long = 0L

    @Volatile
    private var notificationCanceler: ((List<String>) -> Unit)? = null

    fun registerNotificationCanceler(handler: ((List<String>) -> Unit)?) {
        notificationCanceler = handler
    }

    private val _state = MutableStateFlow(
        GmailAlertSnapshot(hasNotificationAccess = hasNotificationAccess()),
    )
    val state: StateFlow<GmailAlertSnapshot> = _state.asStateFlow()

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun syncActiveNotifications(notifications: List<StatusBarNotification>) {
        synchronized(lock) {
            activeEmails.clear()
            actionIntents.clear()
            for (sbn in notifications) {
                parseGmailNotification(sbn)?.let { (item, actions) ->
                    activeEmails[sbn.key] = item
                    actionIntents[sbn.key] = actions
                }
            }
            publishLocked()
        }
    }

    fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != GMAIL_PACKAGE) return
        val parsed = parseGmailNotification(sbn) ?: return
        val isNew = synchronized(lock) {
            val existed = activeEmails.containsKey(sbn.key)
            activeEmails[sbn.key] = parsed.first
            actionIntents[sbn.key] = parsed.second
            publishLocked()
            !existed
        }
        logger.info("Gmail", "Novo e-mail detectado de '${parsed.first.sender}'")
        // Só e-mail realmente novo toca (o Gmail reposta a mesma notificação ao agrupar/atualizar).
        if (isNew) tones.play(SoundEvent.NEW_EMAIL)
    }

    fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != GMAIL_PACKAGE) return
        synchronized(lock) {
            actionIntents.remove(sbn.key)
            if (activeEmails.remove(sbn.key) != null) {
                publishLocked()
            }
        }
    }

    fun markEmailRead(key: String): Boolean {
        val intent = synchronized(lock) { actionIntents[key]?.first } ?: return false
        val sent = runCatching { intent.send(); true }.getOrDefault(false)
        if (sent) {
            synchronized(lock) {
                activeEmails.remove(key)
                actionIntents.remove(key)
                publishLocked()
            }
            logger.info("Gmail", "E-mail marcado como lido via notificação")
        }
        return sent
    }

    fun archiveEmail(key: String): Boolean {
        val intent = synchronized(lock) { actionIntents[key]?.second } ?: return false
        val sent = runCatching { intent.send(); true }.getOrDefault(false)
        if (sent) {
            synchronized(lock) {
                activeEmails.remove(key)
                actionIntents.remove(key)
                publishLocked()
            }
            logger.info("Gmail", "E-mail arquivado via notificação")
        }
        return sent
    }

    fun markAllSeen() {
        synchronized(lock) {
            lastSeenTimestampMs = System.currentTimeMillis()
            publishLocked()
        }
    }

    fun clearAll(): Int {
        val keys: List<String>
        synchronized(lock) {
            keys = activeEmails.keys.toList()
            activeEmails.clear()
            actionIntents.clear()
            lastSeenTimestampMs = System.currentTimeMillis()
            publishLocked()
        }
        if (keys.isNotEmpty()) {
            runCatching { notificationCanceler?.invoke(keys) }
            logger.info("Gmail", "Gmail: ${keys.size} notificação(ões) limpa(s)")
        }
        return keys.size
    }

    fun openGmailApp(): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(GMAIL_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun parseGmailNotification(
        sbn: StatusBarNotification,
    ): Pair<GmailNotificationItem, Pair<PendingIntent?, PendingIntent?>>? {
        if (sbn.packageName != GMAIL_PACKAGE) return null
        val notification = sbn.notification ?: return null
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        val extras = notification.extras ?: return null
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: "Gmail"
        val subject = extras.getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val snippet = bigText.ifEmpty { subText }

        var markReadIntent: PendingIntent? = null
        var archiveIntent: PendingIntent? = null
        for (action in notification.actions.orEmpty()) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            val pi = action.actionIntent ?: continue
            when {
                markReadIntent == null && (label.contains("lido") || label.contains("read")) ->
                    markReadIntent = pi
                archiveIntent == null && (label.contains("arquiv") || label.contains("archive")) ->
                    archiveIntent = pi
            }
        }

        val item = GmailNotificationItem(
            key = sbn.key,
            sender = sender,
            subject = subject.ifEmpty { snippet.ifEmpty { "Novo e-mail" } },
            snippet = snippet,
            receivedAtMs = sbn.postTime,
            canMarkRead = markReadIntent != null,
            canArchive = archiveIntent != null,
        )
        return item to (markReadIntent to archiveIntent)
    }

    private fun publishLocked() {
        val sorted = activeEmails.values.sortedByDescending { it.receivedAtMs }
        _state.value = GmailAlertSnapshot(
            items = sorted.take(10),
            unreadCount = sorted.size,
            hasNewUnseen = sorted.any { it.receivedAtMs > lastSeenTimestampMs },
            hasNotificationAccess = hasNotificationAccess(),
        )
    }

    companion object {
        const val GMAIL_PACKAGE = "com.google.android.gm"
    }
}
