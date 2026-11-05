package top.lilink.app.core.reminder

import android.content.Context

/** The cycle the user has been promised a reminder for. Not secret: no contact data, no token. */
data class ReminderPlan(val cycleId: String, val revealAt: Long)

/**
 * Persists one pending reminder in plain SharedPreferences. It survives process death and reboot,
 * which is exactly why it exists: the alarm itself does not.
 */
class RevealReminderStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun plan(): ReminderPlan? {
        val cycleId = prefs.getString(KEY_CYCLE_ID, null) ?: return null
        val revealAt = prefs.getLong(KEY_REVEAL_AT, 0L)
        if (revealAt <= 0L) return null
        return ReminderPlan(cycleId, revealAt)
    }

    fun save(plan: ReminderPlan) {
        prefs.edit()
            .putString(KEY_CYCLE_ID, plan.cycleId)
            .putLong(KEY_REVEAL_AT, plan.revealAt)
            .apply()
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_CYCLE_ID)
            .remove(KEY_REVEAL_AT)
            .apply()
    }

    /** Last cycle we actually posted a notification for, so a re-armed alarm cannot duplicate it. */
    fun notifiedCycleId(): String? = prefs.getString(KEY_NOTIFIED_CYCLE_ID, null)

    fun markNotified(cycleId: String) {
        prefs.edit().putString(KEY_NOTIFIED_CYCLE_ID, cycleId).apply()
    }

    private companion object {
        const val FILE = "lilink.reminders"
        const val KEY_CYCLE_ID = "cycle_id"
        const val KEY_REVEAL_AT = "reveal_at"
        const val KEY_NOTIFIED_CYCLE_ID = "notified_cycle_id"
    }
}
