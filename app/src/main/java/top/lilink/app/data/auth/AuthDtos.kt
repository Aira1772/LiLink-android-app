package top.lilink.app.data.auth

import kotlinx.serialization.Serializable

/** The user shape returned by `/auth/login`, `/auth/register`, `/auth/reset-password`. */
@Serializable
data class AuthUser(
    val id: String,
    val email: String,
    val displayName: String? = null,
    val preferredLocale: String? = null,
)

@Serializable
data class AuthPayload(val user: AuthUser)

/** `/auth/request-code`: the server decides school vs ordinary registration from the domain. */
@Serializable
data class RequestCodeResponse(
    val email: String? = null,
    val expiresAt: String? = null,
    val registrationMode: String? = null,
    /** Present only on local/dev runtimes; the client shows it as a hint instead of an email. */
    val devCode: String? = null,
) {
    val requiresReferral: Boolean get() = registrationMode == "ORDINARY_EMAIL"
}

@Serializable
data class RequestCodeBody(val email: String, val referralCode: String? = null)

@Serializable
data class RegisterBody(
    val email: String,
    val code: String,
    val password: String,
    val acceptedTerms: Boolean,
    val referralCode: String? = null,
    val manualSchoolId: String? = null,
)

@Serializable
data class LoginBody(val email: String, val password: String)

@Serializable
data class ResetCodeBody(val email: String)

@Serializable
data class ResetPasswordBody(val email: String, val code: String, val newPassword: String)

@Serializable
data class SchoolOption(
    val id: String,
    val name: String,
    val description: String? = null,
)

@Serializable
data class SchoolListResponse(val schools: List<SchoolOption> = emptyList())
