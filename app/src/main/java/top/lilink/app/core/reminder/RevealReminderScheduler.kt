package top.lilink.app.core.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import top.lilink.app.BuildConfig

/**
 * Arms the "10 minutes before the reveal" alarm (§6.4).
 *
 * No push exists and the server must not change, so the reveal moment has to be known locally: the
 * dashboard's `currentCycle.revealAt` is cached and turned into one alarm. Android 12+ may deny
 * exact alarms to a freshly installed app; then the alarm degrades to a 15-minute window, and the
 * periodic [RevealSyncWorker] is what covers the case where the window lands late.
 */
class RevealReminderScheduler(
    private val context: Context,
    private val store: RevealReminderStore = RevealReminderStore(context),
) {
    /**
     * Called after every successful payload (or by the worker). A null [cycleId] or a reveal that
     * already happened cancels the reminder, so an opted-out or finished cycle never notifies.
     *
     * @return the moment that is actually armed, or null when nothing could be armed.
     */
    fun sync(cycleId: String?, revealAt: Long, now: Long = System.currentTimeMillis()): Long? {
        if (cycleId == null || revealAt <= now) {
            cancel()
            return null
        }
        val plan = ReminderPlan(cycleId, revealAt)
        store.save(plan)
        return schedule(plan)
    }

    /** Re-arm after a reboot or app update: alarms do not survive either. */
    fun rearm() {
        store.plan()?.let(::schedule)
    }

    fun cancel() {
        store.clear()
        alarmManager()?.cancel(pendingIntent(null))
    }

    /**
     * Worker path: when the alarm never fired (device off, permission revoked mid-cycle) the reveal
     * still gets one notification, at most once per cycle.
     */
    fun notifyIfDue(cycleId: String?, revealAt: Long, now: Long = System.currentTimeMillis()) {
        if (cycleId == null || now < revealAt) return
        if (store.notifiedCycleId() == cycleId) return
        if (!RevealNotifier.show(context, revealAt)) return
        store.markNotified(cycleId)
    }

    private fun schedule(plan: ReminderPlan): Long? {
        val alarmManager = alarmManager() ?: return null
        val now = System.currentTimeMillis()
        val triggerAt = triggerTime(plan.revealAt, now) ?: return null

        val pending = pendingIntent(plan.cycleId)
        alarmManager.cancel(pending)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, INEXACT_WINDOW_MS, pending)
        }
        if (BuildConfig.DEBUG) {
            Log.d("LiLink.Reminder", "reveal alarm planned in ${(triggerAt - now) / 1000}s")
        }
        return triggerAt
    }

    private fun alarmManager(): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun pendingIntent(cycleId: String?): PendingIntent {
        val intent = Intent(context, RevealAlarmReceiver::class.java)
            .setAction(ACTION_REVEAL)
            .apply { if (cycleId != null) putExtra(EXTRA_CYCLE_ID, cycleId) }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REVEAL = "top.lilink.app.action.REVEAL_REMINDER"
        const val EXTRA_CYCLE_ID = "extra_cycle_id"

        /** Ten minutes before 21:00 is enough time to open the app without spoiling the wait. */
        const val LEAD_TIME_MS = 10 * 60 * 1000L
        const val INEXACT_WINDOW_MS = 15 * 60 * 1000L
        private const val REQUEST_CODE = 1001

        /**
         * When the alarm should ring: the lead time, or the reveal itself when the user opens the
         * app after the lead has already passed. Null once the reveal is behind us.
         */
        internal fun triggerTime(revealAt: Long, now: Long): Long? = when {
            revealAt <= now -> null
            revealAt - LEAD_TIME_MS > now -> revealAt - LEAD_TIME_MS
            else -> revealAt
        }
    }
}
