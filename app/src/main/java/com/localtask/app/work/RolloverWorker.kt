package com.localtask.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.localtask.app.LocalTaskApp
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Runs shortly after local midnight and queues the next run. Android may delay it while the
 * phone is idle, so the app also runs the same maintenance whenever it is opened.
 */
class RolloverWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as LocalTaskApp).repository.runMaintenance()
        schedule(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
            val now = ZonedDateTime.now()
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(now.zone).plusSeconds(5)
            val request = OneTimeWorkRequestBuilder<RolloverWorker>()
                .setInitialDelay(Duration.between(now, midnight).toMillis(), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("rollover", policy, request)
        }
    }
}
