package top.lilink.app.feature.center

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.lilink.app.data.account.AccountRepository

/**
 * The delete button is the one place in the app where a mis-tap is unrecoverable, so the gating
 * lives in a plain data class and is pinned here: password length, exact confirmation text, and the
 * "uncertain" branch that forbids a blind retry.
 */
class DeleteAccountStateTest {
    private fun state(
        password: String = "P4Test123",
        confirmation: String = AccountRepository.CONFIRMATION,
        submitting: Boolean = false,
        uncertain: Boolean = false,
    ) = DeleteAccountState(
        password = password,
        confirmation = confirmation,
        submitting = submitting,
        uncertain = uncertain,
    )

    @Test
    fun `requires both the password and the typed confirmation`() {
        assertTrue(state().canSubmit)
        assertFalse(state(password = "").canSubmit)
        assertFalse(state(password = "P4Test1").canSubmit)
        assertFalse(state(confirmation = "注销").canSubmit)
        assertFalse(state(confirmation = "注销账号 ").canSubmit)
    }

    @Test
    fun `is blocked while submitting and while the result is uncertain`() {
        assertFalse(state(submitting = true).canSubmit)
        assertFalse(state(uncertain = true).canSubmit)
    }

    @Test
    fun `wrong password is recognised from the server message`() {
        assertTrue(AccountRepository.isWrongPassword("密码不正确，账号未注销。"))
        assertFalse(AccountRepository.isWrongPassword("账号不可用，请重新登录。"))
        assertFalse(AccountRepository.isWrongPassword(null))
    }
}
