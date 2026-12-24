package com.ahhhhhchiu.craftcompanion.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ahhhhhchiu.craftcompanion.CraftCompanionApp
import java.util.concurrent.TimeUnit

class OutboxSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CraftCompanionApp ?: return Result.failure()
        return when (app.container.syncEngine.drainPending()) {
            is SyncOutcome.RetryLater -> Result.retry()
            is SyncOutcome.Completed,
            is SyncOutcome.FailedPermanent,
            SyncOutcome.NotConfigured -> Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "craft_outbox_sync_worker"

        fun schedule(context: Context, replaceExisting: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<OutboxSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    10,
                    TimeUnit.SECONDS
                )
                .build()

            val policy = if (replaceExisting) {
                ExistingWorkPolicy.REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
        }
    }
}
