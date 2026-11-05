package top.lilink.app.data.auth

import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient

/**
 * Endpoints under `/v1/auth`. Every call that succeeds with a 2xx also drops the session cookie
 * into the shared cookie jar, so nothing here deals with tokens directly.
 */
class AuthApi(
    private val api: ApiClient,
    private val json: Json,
) {
    suspend fun login(email: String, password: String): AuthUser {
        val body = json.encodeToString(LoginBody.serializer(), LoginBody(email, password))
        return decodeAuthUser(api.post("/auth/login", body))
    }

    suspend fun requestCode(email: String, referralCode: String? = null): RequestCodeResponse {
        val body = json.encodeToString(
            RequestCodeBody.serializer(),
            RequestCodeBody(email = email, referralCode = referralCode?.takeIf { it.isNotBlank() }),
        )
        val raw = api.post("/auth/request-code", body)
        return api.decode(raw, RequestCodeResponse.serializer())
    }

    suspend fun register(body: RegisterBody): AuthUser =
        decodeAuthUser(api.post("/auth/register", json.encodeToString(RegisterBody.serializer(), body)))

    suspend fun requestResetCode(email: String): RequestCodeResponse {
        val raw = api.post(
            "/auth/request-password-reset-code",
            json.encodeToString(ResetCodeBody.serializer(), ResetCodeBody(email)),
        )
        return api.decode(raw, RequestCodeResponse.serializer())
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): AuthUser {
        val raw = api.post(
            "/auth/reset-password",
            json.encodeToString(
                ResetPasswordBody.serializer(),
                ResetPasswordBody(email = email, code = code, newPassword = newPassword),
            ),
        )
        return decodeAuthUser(raw)
    }

    suspend fun me(): AuthUser = api.decode(api.get("/auth/me"), AuthUser.serializer())

    suspend fun logout() {
        api.post("/auth/logout")
    }

    /** Registration-only helper: `/v1/public/schools` feeds the ordinary-email school picker. */
    suspend fun schools(): List<SchoolOption> =
        api.decode(api.get("/public/schools"), SchoolListResponse.serializer()).schools

    private fun decodeAuthUser(raw: String): AuthUser =
        api.decode(raw, AuthPayload.serializer()).user
}
