package top.lilink.app.feature.home

import top.lilink.app.data.auth.AuthUser
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MINUTE = 60 * 1000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

/**
 * Countdown copy for the reveal card. Pure functions on purpose: the countdown is the one piece of
 * the UI that tests cannot judge ("还有 3 小时 12 分钟" vs. an off-by-one), so it is unit tested.
 */
internal fun countdownLabel(revealAt: Long, now: Long): String {
    val remaining = revealAt - now
    return when {
        remaining <= 0 -> "已到揭晓时间"
        remaining < HOUR -> "还有 ${maxOf(1, remaining / MINUTE)} 分钟揭晓"
        remaining < DAY -> {
            val hours = remaining / HOUR
            val minutes = remaining % HOUR / MINUTE
            if (minutes == 0L) "还有 $hours 小时揭晓" else "还有 $hours 小时 $minutes 分钟揭晓"
        }
        else -> "还有 ${remaining / DAY} 天揭晓"
    }
}

/** Days/hours/minutes/seconds left, or null once the reveal time has passed. */
internal data class CountdownParts(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
) {
    val isZero: Boolean get() = days == 0L && hours == 0L && minutes == 0L && seconds == 0L
}

internal fun countdownParts(revealAt: Long, now: Long): CountdownParts? {
    val remaining = revealAt - now
    if (remaining <= 0) return null
    return CountdownParts(
        days = remaining / DAY,
        hours = remaining % DAY / HOUR,
        minutes = remaining % HOUR / MINUTE,
        seconds = remaining % MINUTE / 1000,
    )
}

private val DATE_TIME = DateTimeFormatter.ofPattern("M 月 d 日 HH:mm")

internal fun shortDateTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_TIME.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

/** Server status → what the user sees. Unknown values fall back instead of crashing. */
internal fun cycleStatusLabel(status: String): String = when (status) {
    "DRAFT" -> "尚未开启"
    "OPEN" -> "报名中"
    "PREPARING" -> "匹配中"
    "REVEAL_READY" -> "即将揭晓"
    "REVEALED" -> "已揭晓"
    else -> "进行中"
}

/** Weekly intent enum (`WEEKLY_INTENTS` in the shared package) → the copy the web uses. */
internal fun intentLabel(intent: String?): String = when (intent) {
    "FRIEND" -> "认识朋友"
    "DATE" -> "约会"
    "BOTH" -> "都可以"
    else -> "未选择"
}

/** Display name, or the local part of the email when the profile has none yet. */
internal fun greetingName(user: AuthUser?): String =
    user?.displayName?.takeIf { it.isNotBlank() }
        ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
        ?: "同学"
