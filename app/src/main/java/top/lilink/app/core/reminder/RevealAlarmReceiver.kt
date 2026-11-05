package top.lilink.app.core.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Delivers the alarm. It re-reads the stored plan instead of trusting extras alone: a stale alarm
 * for a replaced cycle must not notify, and a duplicate alarm must not notify twice.
 */
class RevealAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != RevealReminderScheduler.ACTION_REVEAL) return
        val cycleId = intent.getStringExtra(RevealReminderScheduler.EXTRA_CYCLE_ID) ?: return
        val store = RevealReminderStore(context)
        val plan = store.plan() ?: return
        if (plan.cycleId != cycleId) {
            // The alarm belongs to a cycle that has since been replaced.
            Log.d(TAG, "ignored alarm for stale cycle $cycleId (plan=${plan.cycleId})")
            return
        }
        if (store.notifiedCycleId() == cycleId) {
            Log.d(TAG, "cycle $cycleId already notified")
            return
        }
        val shown = RevealNotifier.show(context, plan.revealAt)
        Log.d(TAG, "alarm delivered for $cycleId, notification=$shown")
        if (shown) store.markNotified(cycleId)
    }

    private companion object {
        const val TAG = "LiLink.Reminder"
    }
}
