package top.lilink.app.data.vip

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.data.coupons.parseInstant

/**
 * `GET /me/vip` plus the two extra fields `POST /me/vip/activate` adds. `priceYuan` really is a
 * string, and there is no status enum: `active` + `expiresAt` are the whole state.
 */
@Serializable
internal data class VipStatusResponse(
    val active: Boolean = false,
    val activatedAt: String? = null,
    val expiresAt: String? = null,
    val durationDays: Int = 30,
    val priceYuan: String = "29.90",
    val advancedFiltersAvailable: Boolean = true,
    val activationOutcome: String? = null,
    val previousExpiresAt: String? = null,
)

@Serializable
internal data class ActivateVipBody(val code: String)

enum class VipOutcome {
    ACTIVATED,
    EXTENDED,
    REACTIVATED,
    ALREADY_REDEEMED,
    UNKNOWN,
    ;

    companion object {
        fun from(raw: String?): VipOutcome = when (raw) {
            "ACTIVATED" -> ACTIVATED
            "EXTENDED" -> EXTENDED
            "REACTIVATED" -> REACTIVATED
            "ALREADY_REDEEMED" -> ALREADY_REDEEMED
            else -> UNKNOWN
        }
    }
}

data class VipStatus(
    val active: Boolean,
    val activatedAt: Long?,
    val expiresAt: Long?,
    val durationDays: Int,
    val priceYuan: String,
    val outcome: VipOutcome? = null,
    val previousExpiresAt: Long? = null,
)

class VipRepository(
    private val api: ApiClient,
    private val json: Json,
) {
    suspend fun status(): VipStatus =
        api.decode(api.get("/me/vip"), VipStatusResponse.serializer()).toModel()

    /**
     * The server normalizes the code as well, but the client pre-checks so a pasted card number with
     * spaces or hyphens succeeds instead of failing DTO validation with an English message.
     */
    suspend fun activate(normalizedCode: String): VipStatus {
        val body = json.encodeToString(ActivateVipBody.serializer(), ActivateVipBody(normalizedCode))
        return api.decode(api.post("/me/vip/activate", body), VipStatusResponse.serializer()).toModel()
    }

    private fun VipStatusResponse.toModel() = VipStatus(
        active = active,
        activatedAt = parseInstant(activatedAt),
        expiresAt = parseInstant(expiresAt),
        durationDays = durationDays,
        priceYuan = priceYuan,
        outcome = activationOutcome?.let(VipOutcome::from),
        previousExpiresAt = parseInstant(previousExpiresAt),
    )
}
