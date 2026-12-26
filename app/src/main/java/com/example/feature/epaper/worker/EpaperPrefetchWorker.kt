package com.example.feature.epaper.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.QalamApplication
import com.example.feature.epaper.model.EditionStatus
import com.example.feature.epaper.util.EpaperDateHelper
import java.util.concurrent.TimeUnit

class EpaperPrefetchWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? QalamApplication ?: return Result.failure()
        val repo = app.container.epaperRepository
        val prefs = app.container.preferencesRepository
        if (!prefs.isAutoPrefetchEnabledOnce()) {
            return Result.success()
        }

        val today = EpaperDateHelper.todayCanonicalKey()
        val outcome = repo.fetchEdition(today)
        // Opportunistically retry any earlier due editions
        repo.getDueRetries().take(2).forEach { due ->
            if (due.editionDate != today) {
                repo.fetchEdition(due.editionDate)
            }
        }
        return when (outcome.status) {
            EditionStatus.READY_PDF,
            EditionStatus.READY_PAGES,
            EditionStatus.FAILED_PERMANENT,
            -> Result.success()
            EditionStatus.NOT_PUBLISHED,
            EditionStatus.FAILED_TRANSIENT,
            -> if (outcome.nextRetryAt != null) Result.retry() else Result.success()
            EditionStatus.PENDING,
            EditionStatus.FETCHING,
            -> Result.success()
        }
    }

    companion object {
        const val WORK_NAME = "daily_jang_quetta_prefetch_8am_pkt"

        fun scheduleMorningPrefetch(context: Context) {
            val initialDelayMs = EpaperDateHelper.millisUntilNextPrefetchPkt()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<EpaperPrefetchWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun cancelMorningPrefetch(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
