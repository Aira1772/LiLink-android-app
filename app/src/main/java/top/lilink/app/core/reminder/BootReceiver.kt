package top.lilink.app.core.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Alarms and periodic work die with a reboot (and alarms with an app update). Re-arm both from the
 * persisted plan; no network is touched here.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                RevealReminderScheduler(context).rearm()
                RevealSyncScheduler.ensureScheduled(context)
            }
        }
    }
}
