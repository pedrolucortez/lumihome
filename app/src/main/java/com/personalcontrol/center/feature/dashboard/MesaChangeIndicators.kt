package com.personalcontrol.center.feature.dashboard

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.synchronization.SyncState
import com.personalcontrol.center.domain.model.DashboardSnapshot
import com.personalcontrol.center.domain.model.withoutPasswordList
import java.security.MessageDigest

internal enum class MesaIndicator { REDMINE, CALENDAR, REMINDERS }

/** Stores only fingerprints of the last viewed data, never the underlying content. */
internal class MesaChangeIndicators(
    private val snapshot: DashboardSnapshot,
    context: Context,
    private val seen: Map<MesaIndicator, String>,
    private val update: (MesaIndicator, String) -> Unit,
    private val fingerprints: Map<MesaIndicator, String>,
) {
    fun hasChanges(kind: MesaIndicator): Boolean {
        val previous = seen[kind] ?: return kind == MesaIndicator.REDMINE && snapshot.redmineIssues.any { it.hasUnreadActivity }
        return previous != fingerprints[kind] ||
            (kind == MesaIndicator.REDMINE && snapshot.redmineIssues.any { it.hasUnreadActivity } &&
                !context.getSharedPreferences("mesa_indicators", Context.MODE_PRIVATE).getBoolean("redmine_ack", false))
    }

    private val context = context

    fun markViewed(kind: MesaIndicator) {
        val fingerprint = fingerprints.getValue(kind)
        update(kind, fingerprint)
        if (kind == MesaIndicator.REDMINE) {
            context.getSharedPreferences("mesa_indicators", Context.MODE_PRIVATE).edit()
                .putBoolean("redmine_ack", snapshot.redmineIssues.any { it.hasUnreadActivity }).apply()
        }
    }
}

@Composable
internal fun rememberMesaChangeIndicators(snapshot: DashboardSnapshot): MesaChangeIndicators {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("mesa_indicators", Context.MODE_PRIVATE) }
    val seen = remember(prefs) {
        mutableStateMapOf<MesaIndicator, String>().apply {
            MesaIndicator.entries.forEach { kind -> prefs.getString(kind.name, null)?.let { put(kind, it) } }
        }
    }
    val fingerprints = remember(snapshot.redmineIssues, snapshot.calendarEvents, snapshot.reminders) {
        mapOf(
            MesaIndicator.REDMINE to fingerprint(snapshot.redmineIssues.sortedBy { it.id }.map { it.copy(hasUnreadActivity = false) }),
            MesaIndicator.CALENDAR to fingerprint(snapshot.calendarEvents.sortedBy { it.id }),
            MesaIndicator.REMINDERS to fingerprint(snapshot.reminders.withoutPasswordList().sortedBy { it.id }),
        )
    }
    val services = mapOf(MesaIndicator.REDMINE to ServiceType.REDMINE,
        MesaIndicator.CALENDAR to ServiceType.CALENDAR, MesaIndicator.REMINDERS to ServiceType.REMINDERS)
    fun ready(kind: MesaIndicator): Boolean {
        val status = snapshot.syncStatuses[services.getValue(kind)]
        val hasData = when (kind) {
            MesaIndicator.REDMINE -> snapshot.redmineIssues.isNotEmpty()
            MesaIndicator.CALENDAR -> snapshot.calendarEvents.isNotEmpty()
            MesaIndicator.REMINDERS -> snapshot.reminders.isNotEmpty()
        }
        return status?.lastSyncedAt != null || status?.state == SyncState.SYNCED || (status == null && hasData)
    }
    fun update(kind: MesaIndicator, value: String) {
        seen[kind] = value
        prefs.edit().putString(kind.name, value).apply()
    }
    val readyKinds = MesaIndicator.entries.filter { ready(it) }
    val redmineHasUnread = snapshot.redmineIssues.any { it.hasUnreadActivity }
    LaunchedEffect(fingerprints, readyKinds, redmineHasUnread) {
        readyKinds.forEach { kind ->
            if (seen[kind] == null && !(kind == MesaIndicator.REDMINE && snapshot.redmineIssues.any { it.hasUnreadActivity })) {
                update(kind, fingerprints.getValue(kind))
            }
        }
        if (snapshot.redmineIssues.none { it.hasUnreadActivity }) {
            prefs.edit().putBoolean("redmine_ack", false).apply()
        }
    }
    return MesaChangeIndicators(snapshot, context, seen.toMap(), ::update, fingerprints)
}

private fun fingerprint(value: Any): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toString().toByteArray()).joinToString("") { "%02x".format(it) }
