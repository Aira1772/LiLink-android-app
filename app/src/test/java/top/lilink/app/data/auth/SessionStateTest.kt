package top.lilink.app.data.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateTest {
    @Test
    fun onlyTheActiveGenerationCanUseDashboardData() {
        val firstLogin = SessionState(1, AuthUser("first", "first@example.com"), active = true)
        val signedOut = SessionState(2)
        val secondLogin = SessionState(3, AuthUser("second", "second@example.com"), active = true)

        assertTrue(firstLogin.owns(1))
        assertFalse(signedOut.owns(1))
        assertFalse(signedOut.owns(2))
        assertFalse(secondLogin.owns(1))
        assertTrue(secondLogin.owns(3))
    }

    @Test
    fun sameUserSigningInAgainCannotReuseAnEarlierGeneration() {
        val user = AuthUser("first", "first@example.com")
        val newLogin = SessionState(3, user, active = true)

        assertFalse(newLogin.owns(1))
    }

    @Test
    fun restoredCookieCanUseItsSnapshotWhenOffline() {
        val offline = SessionState(0, active = true)

        assertTrue(offline.owns(0))
    }
}
