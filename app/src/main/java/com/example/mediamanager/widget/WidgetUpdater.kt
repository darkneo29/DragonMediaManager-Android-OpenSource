package com.example.mediamanager.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Entry point for refreshing the Upcoming Releases home-screen widget. Call [requestRefresh]
 * after library or settings changes; it is a cheap no-op when no widget is placed.
 */
@Singleton
class WidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun requestRefresh() = requestRefresh(context)

    companion object {
        private const val REFRESH_HOURS = 4L

        private val networkConstraints: Constraints
            get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Queues an immediate refresh (deduplicated) when at least one widget exists. */
        @JvmStatic
        @JvmOverloads
        fun requestRefresh(
            context: Context,
            policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE
        ) {
            val appContext = context.applicationContext
            if (!UpcomingWidgetStore.hasWidgets(appContext)) return
            val request = OneTimeWorkRequestBuilder<UpcomingWidgetWorker>()
                .setConstraints(networkConstraints)
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UpcomingWidgetWorker.ONE_TIME_WORK_NAME,
                policy,
                request
            )
        }

        /** Schedules the every-4-hours refresh used as the baseline (iOS timeline policy). */
        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpcomingWidgetWorker>(REFRESH_HOURS, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UpcomingWidgetWorker.PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context.applicationContext).apply {
                cancelUniqueWork(UpcomingWidgetWorker.PERIODIC_WORK_NAME)
                cancelUniqueWork(UpcomingWidgetWorker.ONE_TIME_WORK_NAME)
            }
        }
    }
}
