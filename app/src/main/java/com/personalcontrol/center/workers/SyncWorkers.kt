package com.personalcontrol.center.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.personalcontrol.center.core.common.ServiceType
import com.personalcontrol.center.core.synchronization.IntegrationSyncEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class CodexSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: IntegrationSyncEngine,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result =
        if (syncEngine.syncService(ServiceType.CODEX).isSuccess) Result.success() else Result.retry()
}

@HiltWorker
class CalendarSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: IntegrationSyncEngine,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result =
        if (syncEngine.syncService(ServiceType.CALENDAR).isSuccess) Result.success() else Result.retry()
}

@HiltWorker
class RedmineSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: IntegrationSyncEngine,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result =
        if (syncEngine.syncService(ServiceType.REDMINE).isSuccess) Result.success() else Result.retry()
}

@HiltWorker
class GeneralSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: IntegrationSyncEngine,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val museOk = syncEngine.syncService(ServiceType.MUSE).isSuccess
        val dotOk = syncEngine.syncService(ServiceType.DOT).isSuccess
        val remOk = if (syncEngine.isConfigured(ServiceType.REMINDERS)) {
            syncEngine.syncService(ServiceType.REMINDERS).isSuccess
        } else {
            true
        }
        return if (museOk && dotOk && remOk) Result.success() else Result.retry()
    }
}

object SyncWorkScheduler {
    fun scheduleAll(
        context: Context,
        allowMobileData: Boolean,
        ecoMode: Boolean,
    ) {
        val networkType = if (allowMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .setRequiresBatteryNotLow(ecoMode)
            .build()
        val wm = WorkManager.getInstance(context)
        val codexMinutes = if (ecoMode) 60L else 30L
        val calendarMinutes = if (ecoMode) 60L else 30L
        val redmineMinutes = if (ecoMode) 60L else 15L
        val generalMinutes = if (ecoMode) 60L else 30L

        wm.enqueueUniquePeriodicWork(
            "pcc_codex_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<CodexSyncWorker>(codexMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build(),
        )
        wm.enqueueUniquePeriodicWork(
            "pcc_calendar_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<CalendarSyncWorker>(calendarMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build(),
        )
        wm.enqueueUniquePeriodicWork(
            "pcc_redmine_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<RedmineSyncWorker>(redmineMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build(),
        )
        wm.enqueueUniquePeriodicWork(
            "pcc_general_sync",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<GeneralSyncWorker>(generalMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build(),
        )
    }
}
