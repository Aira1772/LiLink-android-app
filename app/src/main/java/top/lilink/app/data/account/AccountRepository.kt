package top.lilink.app.data.account

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException

@Serializable
data class DeleteAccountBody(
    val password: String,
    val confirmation: String,
)

/**
 * The one account operation the user center owns directly. Everything else on that page is a
 * hand-off to a dedicated screen.
 *
 * `DELETE /me/account` answers 401 for a wrong password, so the caller must not treat every 401 as
 * "the session died" — see [isWrongPassword].
 */
class AccountRepository(
    private val api: ApiClient,
    private val json: Json,
) {
    suspend fun deleteAccount(password: String, confirmation: String) {
        api.delete(
            "/me/account",
            json.encodeToString(DeleteAccountBody.serializer(), DeleteAccountBody(password, confirmation)),
        )
    }

    /**
     * `true` = the session still works, `false` = the cookie is dead (so the account is gone),
     * `null` = we could not tell. `/auth/me` sits outside the session-endpoint prefix, so a 401
     * here never trips the global session handler.
     */
    suspend fun isStillSignedIn(): Boolean? =
        try {
            api.get("/auth/me")
            true
        } catch (error: ApiException) {
            if (error.status == 401) false else null
        } catch (error: NetworkException) {
            null
        }

    companion object {
        const val CONFIRMATION = "注销账号"

        fun isWrongPassword(message: String?): Boolean =
            message?.contains("密码不正确") == true
    }
}
