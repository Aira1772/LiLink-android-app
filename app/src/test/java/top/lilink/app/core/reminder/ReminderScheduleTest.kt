package top.lilink.app.core.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderScheduleTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    @Test
    fun `arms ten minutes before a reveal that is further away`() {
        val revealAt = now + 40 * minute

        assertEquals(revealAt - RevealReminderScheduler.LEAD_TIME_MS, RevealReminderScheduler.triggerTime(revealAt, now))
    }

    @Test
    fun `arms at the reveal when the lead time already passed`() {
        val revealAt = now + 4 * minute

        assertEquals(revealAt, RevealReminderScheduler.triggerTime(revealAt, now))
    }

    @Test
    fun `arms at the reveal when the lead time is exactly now`() {
        val revealAt = now + RevealReminderScheduler.LEAD_TIME_MS

        assertEquals(revealAt, RevealReminderScheduler.triggerTime(revealAt, now))
    }

    @Test
    fun `nothing is armed once the reveal is behind us`() {
        assertNull(RevealReminderScheduler.triggerTime(now, now))
        assertNull(RevealReminderScheduler.triggerTime(now - minute, now))
    }
}
