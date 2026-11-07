package top.lilink.app.data.referral

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient

/**
 * `GET /me/referral`. The code is minted lazily by this call, so the first visit can return a
 * brand-new code; `links` is either six entries in enum order or empty when minting failed.
 */
@Serializable
internal data class ReferralResponse(
    val referralCode: String? = null,
    val links: List<ReferralLinkDto> = emptyList(),
    val funnel: ReferralFunnelDto = ReferralFunnelDto(),
    val nonEduReferralQuota: ReferralQuotaDto? = null,
)

@Serializable
internal data class ReferralLinkDto(
    val channel: String = "",
    val url: String = "",
)

@Serializable
internal data class ReferralFunnelDto(
    val invited: Int = 0,
    /** Legacy alias of [invited]; kept only so the payload round-trips. */
    val registered: Int = 0,
    val activated: Int = 0,
    val granted: Int = 0,
    val redeemed: Int = 0,
)

/** `limit` defaults to 0 and only rises once the user verifies a school email. */
@Serializable
internal data class ReferralQuotaDto(
    val limit: Int = 0,
    val uses: Int = 0,
    val remaining: Int = 0,
)

@Serializable
internal data class ShareEventBody(val channel: String)

data class ReferralLink(val channel: String, val url: String)

data class ReferralQuota(val limit: Int, val uses: Int, val remaining: Int)

data class ReferralSummary(
    val code: String?,
    val links: List<ReferralLink>,
    val invited: Int,
    val activated: Int,
    val quota: ReferralQuota,
)

class ReferralRepository(
    private val api: ApiClient,
    private val json: Json,
) {
    suspend fun summary(): ReferralSummary {
        val response = api.decode(api.get("/me/referral"), ReferralResponse.serializer())
        val quota = response.nonEduReferralQuota
        return ReferralSummary(
            code = response.referralCode,
            links = response.links.map { ReferralLink(channel = it.channel, url = it.url) },
            invited = response.funnel.invited,
            activated = response.funnel.activated,
            quota = ReferralQuota(
                limit = quota?.limit ?: 0,
                uses = quota?.uses ?: 0,
                remaining = quota?.remaining ?: 0,
            ),
        )
    }

    /** Fire-and-forget share attribution: the server counts every tap, so failures are ignored. */
    suspend fun recordShare(channel: String) {
        val body = json.encodeToString(ShareEventBody.serializer(), ShareEventBody(channel))
        api.post("/referral/events", body)
    }
}
