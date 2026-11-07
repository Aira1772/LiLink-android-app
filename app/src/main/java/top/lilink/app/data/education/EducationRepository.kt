package top.lilink.app.data.education

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.data.auth.SchoolListResponse
import top.lilink.app.data.auth.SchoolOption
import top.lilink.app.data.coupons.parseInstant

/**
 * `GET /me/education`. Verification is synchronous — there is no pending/rejected state, so the
 * response is either "verified with a school" or "not verified yet".
 */
@Serializable
internal data class EducationStatusResponse(
    val verified: Boolean = false,
    val verifiedAt: String? = null,
    val method: String? = null,
    val schoolId: String? = null,
    val schoolName: String? = null,
)

@Serializable
internal data class InviteBody(val referralCode: String, val schoolId: String)

@Serializable
internal data class RequestCodeBody(val email: String)

@Serializable
internal data class VerifyBody(val email: String, val code: String)

/** `expiresAt` is the 10-minute deadline of the emailed code; it is not used for the countdown. */
@Serializable
internal data class RequestCodeResponse(val expiresAt: String? = null)

data class EducationStatus(
    val verified: Boolean,
    val verifiedAt: Long?,
    val method: String?,
    val schoolId: String?,
    val schoolName: String?,
)

class EducationRepository(
    private val api: ApiClient,
    private val json: Json,
) {
    suspend fun status(): EducationStatus =
        api.decode(api.get("/me/education"), EducationStatusResponse.serializer()).toModel()

    suspend fun invite(referralCode: String, schoolId: String): EducationStatus {
        val body = json.encodeToString(InviteBody.serializer(), InviteBody(referralCode, schoolId))
        return api.decode(api.post("/me/education/invite", body), EducationStatusResponse.serializer()).toModel()
    }

    suspend fun requestCode(email: String) {
        val body = json.encodeToString(RequestCodeBody.serializer(), RequestCodeBody(email))
        api.post("/me/education/email/request-code", body)
    }

    suspend fun verify(email: String, code: String): EducationStatus {
        val body = json.encodeToString(VerifyBody.serializer(), VerifyBody(email, code))
        return api.decode(api.post("/me/education/email/verify", body), EducationStatusResponse.serializer()).toModel()
    }

    /** `/public/schools` is unauthenticated and shared with the registration flow. */
    suspend fun schools(): List<SchoolOption> =
        api.decode(api.get("/public/schools"), SchoolListResponse.serializer()).schools

    private fun EducationStatusResponse.toModel() = EducationStatus(
        verified = verified,
        verifiedAt = parseInstant(verifiedAt),
        method = method,
        schoolId = schoolId,
        schoolName = schoolName,
    )
}
