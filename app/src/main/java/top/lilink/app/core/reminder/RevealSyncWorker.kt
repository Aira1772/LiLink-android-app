package top.lilink.app.core.reminder

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import top.lilink.app.LiLinkApplication
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import java.util.concurrent.TimeUnit

/**
 * Fallback for the case where no local alarm exists or it fired while the device was off: every 15
 * minutes, while signed in and online, pull the light dashboard, keep the cached cycle fresh and
 * re-check whether the reveal notification is due. Exits immediately when there is no session, so a
 * signed-out install pays nothing.
 */
class RevealSyncWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        Log.d(TAG, "worker started")
        val container = (applicationContext as? LiLinkApplication)?.container
            ?: return Result.success()
        if (!container.session.hasStoredSession()) {
            Log.d(TAG, "worker skipped: no session")
            return Result.success()
        }

        return try {
            val cycle = container.homeRepository.refreshCycle()
            val reminderCycle = cycle?.takeIf { it.optedIn }
            Log.d(TAG, "worker synced cycle=${cycle?.id ?: "none"} optedIn=${reminderCycle != null}")
            container.reminderScheduler.sync(reminderCycle?.id, reminderCycle?.revealAt ?: 0L)
            container.reminderScheduler.notifyIfDue(reminderCycle?.id, reminderCycle?.revealAt ?: 0L)
            Result.success()
        } catch (error: ApiException) {
            // A dead cookie is handled like any other 401: clear it, let the next launch show login.
            Log.d(TAG, "worker got ${error.status}, clearing session")
            if (error.status == 401) container.session.clear()
            Result.success()
        } catch (error: NetworkException) {
            Log.d(TAG, "worker offline, retrying later")
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "LiLink.Reminder"
    }
}

/** One unique periodic job, `KEEP` so an app start never stacks duplicates. */
object RevealSyncScheduler {
    private const val WORK_NAME = "reveal-sync"
    private const val INTERVAL_MINUTES = 15L

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<RevealSyncWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
