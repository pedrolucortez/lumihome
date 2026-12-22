package com.personalcontrol.center.integrations.spotify

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.personalcontrol.center.integrations.gmail.GmailNotificationBridge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Listens to active Android media sessions (prioritizing Spotify) and Gmail alert headers
 * in memory via Notification Access. Does not upload or persist notification content.
 */
@AndroidEntryPoint
class SpotifyMediaListenerService : NotificationListenerService() {

    @Inject lateinit var bridge: SpotifyLocalMediaBridge
    @Inject lateinit var gmailBridge: GmailNotificationBridge

    private var sessionManager: MediaSessionManager? = null
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bridge.onActiveControllersChanged(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            sessionManager = manager
            val component = ComponentName(this, SpotifyMediaListenerService::class.java)
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            bridge.onActiveControllersChanged(manager.getActiveSessions(component))
        }
        gmailBridge.registerNotificationCanceler { keys ->
            keys.forEach { key -> runCatching { cancelNotification(key) } }
        }
        runCatching {
            gmailBridge.syncActiveNotifications(activeNotifications?.filterNotNull().orEmpty())
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let(gmailBridge::onNotificationPosted)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let(gmailBridge::onNotificationRemoved)
    }

    override fun onListenerDisconnected() {
        gmailBridge.registerNotificationCanceler(null)
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        bridge.detachCurrent()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        gmailBridge.registerNotificationCanceler(null)
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        bridge.detachCurrent()
        super.onDestroy()
    }
}
