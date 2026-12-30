package com.foldworkout.app.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.foldworkout.app.data.health.HealthConnectManager
import com.foldworkout.app.data.local.AppDatabase
import com.foldworkout.app.data.ai.ApiKeyStore
import java.util.concurrent.TimeUnit

class DailySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val keyStore = ApiKeyStore(applicationContext)
        val url = keyStore.getServerUrl()
        if (url.isBlank()) return Result.success()

        val token = keyStore.getServerToken()
        val db = AppDatabase.getInstance(applicationContext)
        val hc = HealthConnectManager(applicationContext)
        val vitals = runCatching {
            if (hc.isAvailable() && hc.hasAllPermissions()) hc.readVitalsSnapshot() else null
        }.getOrNull()

        val res = ServerSyncClient(applicationContext, db).pushToServer(url, token, vitals)
        return if (res.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "daily_companion_server_backup"

        fun scheduleIfConfigured(context: Context, serverUrl: String) {
            val wm = WorkManager.getInstance(context)
            if (serverUrl.isBlank()) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DailySyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
