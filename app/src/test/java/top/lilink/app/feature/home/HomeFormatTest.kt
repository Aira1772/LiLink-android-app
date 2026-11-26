package top.lilink.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import top.lilink.app.data.auth.AuthUser
import java.time.Instant
import java.time.ZoneId

class HomeFormatTest {
    private val now = 1_800_000_000_000L
    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun `countdown below an hour never shows zero minutes`() {
        assertEquals("还有 1 分钟揭晓", countdownLabel(now + 30_000L, now))
        assertEquals("还有 42 分钟揭晓", countdownLabel(now + 42 * 60_000L, now))
    }

    @Test
    fun `countdown keeps hours and minutes`() {
        assertEquals("还有 3 小时 12 分钟揭晓", countdownLabel(now + 192 * 60_000L, now))
        assertEquals("还有 3 小时揭晓", countdownLabel(now + 180 * 60_000L, now))
    }

    @Test
    fun `countdown above a day drops smaller units`() {
        assertEquals("还有 2 天揭晓", countdownLabel(now + 2 * 24 * 60 * 60_000L, now))
    }

    @Test
    fun `passed reveal says so`() {
        assertEquals("已到揭晓时间", countdownLabel(now - 1L, now))
    }

    @Test
    fun `reveal refresh waits for its time and retries through the next server tick`() {
        val revealAt = now + 30_000L

        assertEquals(30_000L, revealRefreshDelayMillis(revealAt, now))
        assertEquals(0L, revealRefreshDelayMillis(revealAt, revealAt))
        assertEquals(0L, revealRefreshDelayMillis(revealAt, revealAt + 5 * 60_000L))
        assertNull(revealRefreshDelayMillis(revealAt, revealAt + 6 * 60_000L + 1L))
    }

    @Test
    fun `reveal time is rendered in the device zone`() {
        val revealAt = Instant.parse("2026-11-10T13:00:00Z").toEpochMilli()
        assertEquals("11 月 10 日 21:00", shortDateTime(revealAt, shanghai))
    }

    @Test
    fun `unknown cycle status degrades to a generic label`() {
        assertEquals("即将揭晓", cycleStatusLabel("REVEAL_READY"))
        assertEquals("已揭晓", cycleStatusLabel("REVEALED"))
        assertEquals("进行中", cycleStatusLabel("SOMETHING_NEW"))
    }

    @Test
    fun `greeting falls back from display name to email local part`() {
        assertEquals("小鹿", greetingName(AuthUser(id = "1", email = "a@nefu.edu.cn", displayName = "小鹿")))
        assertEquals("android.test1", greetingName(AuthUser(id = "1", email = "android.test1@nefu.edu.cn")))
        assertEquals("同学", greetingName(null))
    }
}
