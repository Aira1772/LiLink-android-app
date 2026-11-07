package top.lilink.app.feature.vip

import top.lilink.app.data.vip.VipOutcome
import top.lilink.app.data.vip.VipStatus
import java.time.Instant
import java.time.ZoneId

/** Codes are sold on 云猫 and pasted back; strip separators and case before the length check. */
private val ACTIVATION_CODE = Regex("^[A-Z0-9]{24}$")

fun normalizeActivationCode(raw: String): String? =
    raw.trim().replace(Regex("[\\s-]"), "").uppercase().takeIf { ACTIVATION_CODE.matches(it) }

fun vipBadge(status: VipStatus?): String = when {
    status == null -> "状态暂不可用"
    status.active -> "已开通"
    status.expiresAt != null -> "已到期"
    else -> "未开通"
}

fun vipExpiryLine(status: VipStatus?, zone: ZoneId = SHANGHAI): String = when {
    status == null -> "暂时无法读取会员状态，请刷新后再激活。"
    status.active && status.expiresAt != null -> "有效期至 ${vipDate(status.expiresAt, zone)} 北京时间"
    status.expiresAt != null -> "已于 ${vipDate(status.expiresAt, zone)} 到期"
    else -> "开通专属权益，让相遇更合心意"
}

/** The web pins VIP dates to Beijing time regardless of the viewer's zone; keep that behaviour. */
fun vipDate(millis: Long, zone: ZoneId = SHANGHAI): String {
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    return "%04d/%02d/%02d".format(date.year, date.monthValue, date.dayOfMonth)
}

fun vipPriceLine(status: VipStatus?): String =
    "¥${status?.priceYuan ?: DEFAULT_PRICE} / ${status?.durationDays ?: DEFAULT_DAYS} 天"

fun vipResultTitle(outcome: VipOutcome): String = when (outcome) {
    VipOutcome.ALREADY_REDEEMED -> "此激活码已兑换"
    VipOutcome.ACTIVATED, VipOutcome.REACTIVATED -> "VIP 开通成功"
    VipOutcome.EXTENDED -> "VIP 续费成功"
    VipOutcome.UNKNOWN -> "会员状态已更新"
}

fun vipResultMessage(outcome: VipOutcome, active: Boolean): String = when (outcome) {
    VipOutcome.ALREADY_REDEEMED ->
        if (active) {
            "此码已绑定当前账号，本次未增加会员时长。"
        } else {
            "此激活码已兑换，会员已到期。请使用新的激活码重新开通。"
        }
    VipOutcome.ACTIVATED, VipOutcome.REACTIVATED -> "30 天会员已绑定当前账号，从本次激活时开始计时。"
    VipOutcome.EXTENDED -> "已在原到期时间后顺延 30 天，原有剩余时长完整保留。"
    VipOutcome.UNKNOWN -> "会员状态已更新。"
}

val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

const val DEFAULT_PRICE = "29.90"
const val DEFAULT_DAYS = 30
