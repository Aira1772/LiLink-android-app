package top.lilink.app.core.net

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceSignalsTest {
    private val client = OkHttpClient()

    private fun signals(baseUrl: String = "http://127.0.0.1:8099/v1") =
        MaintenanceSignals(client, baseUrl)

    @Test
    fun `a 503 without Retry-After holds the default window`() {
        val signals = signals()
        val before = System.currentTimeMillis()

        signals.notify(null)

        val state = signals.state.value
        assertNotNull(state)
        assertEquals(MaintenanceSignals.DEFAULT_RETRY_AFTER_SECONDS, state!!.retryAfterSeconds)
        assertTrue(state.untilMillis >= before + 60_000)
    }

    @Test
    fun `Retry-After sets the window`() {
        val signals = signals()
        val before = System.currentTimeMillis()

        signals.notify(5)

        val state = signals.state.value!!
        assertEquals(5, state.retryAfterSeconds)
        assertTrue(state.untilMillis in (before + 4_000)..(before + 6_000))
    }

    @Test
    fun `an absurd Retry-After is clamped to an hour`() {
        val signals = signals()

        signals.notify(999_999)

        assertEquals(3_600, signals.state.value!!.retryAfterSeconds)
    }

    @Test
    fun `a zero Retry-After still holds the page for a moment`() {
        val signals = signals()

        signals.notify(0)

        assertEquals(1, signals.state.value!!.retryAfterSeconds)
    }

    @Test
    fun `a second 503 does not shorten the window already on screen`() {
        val signals = signals()
        signals.notify(60)
        val first = signals.state.value!!

        signals.notify(3)

        val second = signals.state.value!!
        assertEquals(first.untilMillis, second.untilMillis)
        assertEquals(first.retryAfterSeconds, second.retryAfterSeconds)
    }

    @Test
    fun `extend pushes the deadline out from now`() {
        val signals = signals()
        signals.notify(2)
        val before = System.currentTimeMillis()

        signals.extend(30)

        val state = signals.state.value!!
        assertEquals(30, state.retryAfterSeconds)
        assertTrue(state.untilMillis in (before + 29_000)..(before + 31_000))
    }

    @Test
    fun `clear releases the screen`() {
        val signals = signals()
        signals.notify(30)

        signals.clear()

        assertNull(signals.state.value)
    }

    @Test
    fun `echoing an unchanged window is a no-op`() {
        val signals = signals()
        signals.notify(30)
        val first = signals.state.value!!

        signals.notify(30)

        assertEquals(first, signals.state.value)
    }

    @Test
    fun `a probe against a dead server reports not recovered`() = runBlocking {
        assertFalse(signals("http://127.0.0.1:1/v1").probe())
    }
}
