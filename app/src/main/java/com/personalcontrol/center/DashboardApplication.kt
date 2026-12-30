package com.personalcontrol.center

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.personalcontrol.center.core.common.AppLogger
import com.personalcontrol.center.core.common.InstalledAppsHelper
import com.personalcontrol.center.core.datastore.UserPreferencesDataStore
import com.personalcontrol.center.core.synchronization.SyncCoordinator
import com.personalcontrol.center.data.repository.ReminderRepository
import com.personalcontrol.center.workers.SyncWorkScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DashboardApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var syncCoordinator: SyncCoordinator
    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var preferencesDataStore: UserPreferencesDataStore
    @Inject lateinit var museGadgetManager: com.personalcontrol.center.integrations.muse.gadget.MuseGadgetManager
    @Inject lateinit var appUpdateManager: com.personalcontrol.center.core.update.AppUpdateManager
    @Inject lateinit var logger: AppLogger

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        logger.info("App", "Personal Control Center iniciado")
        museGadgetManager.start()
        appUpdateManager.startAutoCheckLoop()
        appScope.launch {
            launch { InstalledAppsHelper.warmUpCache(this@DashboardApplication) }
            syncCoordinator.ensureDefaultsSeeded()
            reminderRepository.cleanupLegacySeedReminders()
            val prefs = preferencesDataStore.preferences.first()
            SyncWorkScheduler.scheduleAll(
                context = this@DashboardApplication,
                allowMobileData = prefs.allowMobileDataSync,
                ecoMode = prefs.ecoModeEnabled,
            )
        }
    }
}
