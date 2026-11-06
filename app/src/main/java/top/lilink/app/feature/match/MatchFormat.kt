package top.lilink.app.feature.match

/** Report reasons accepted by `ReportMatchDto` — the server validates this exact list. */
internal val REPORT_REASONS = listOf("骚扰", "冒犯内容", "身份异常", "恶意行为", "其他")

internal const val REPORT_DETAILS_MAX_LENGTH = 2_000

/** Chip text for a past round. `visibility == LIMITED` wins over "匹配成功". */
internal fun historyResultLabel(result: String?, visibility: String?): String = when (result) {
    "MATCHED" -> if (visibility == "LIMITED") "展示受限" else "匹配成功"
    "UNMATCHED" -> "未匹配到"
    "NOT_PARTICIPATED" -> "未参与匹配"
    else -> "未匹配到"
}

internal fun historyDescription(result: String?, visibility: String?, limitedReason: String?): String? =
    when {
        result == "NOT_PARTICIPATED" -> "这轮你没有报名，未参与匹配。"
        result == "UNMATCHED" -> "你已参加这轮匹配，但暂未找到合适的同学。"
        result == "MATCHED" && visibility == "LIMITED" -> limitedExplanation(limitedReason)
        else -> null
    }

/** Why a revealed round only shows process information. Mirrors the web's `limitedHistoryExplanation`. */
internal fun limitedExplanation(reason: String?): String = when (reason) {
    "REPORTED" -> "该条记录因你曾举报相关匹配而隐藏了对方可识别信息。"
    "ACCOUNT_DEACTIVATED" -> "对方已注销账号，不再展示相关资料与联系方式。"
    "BLOCKED" -> "该条记录因你与对方存在屏蔽关系，仅保留流程信息。"
    else -> "该条匹配记录的可识别信息已被系统隐藏。"
}

/** Inline status for a match the user already reported; null means the report button is offered. */
internal fun reportHandlingLabel(status: String?): String? = when (status) {
    null -> null
    "OPEN" -> "举报处理中"
    "RESOLVED" -> "处理完成"
    "DISMISSED" -> "已驳回"
    else -> "举报处理中"
}

/** The "希望认识 X、Y" line inside the letter. */
internal fun partnerGendersLine(genders: List<String>): String =
    if (genders.isEmpty()) "期待认识你" else "希望认识${genders.joinToString("、")}"

/** Web renders the intent's subtitle ("浪漫约会") rather than the option title ("Date"). */
internal fun intentSubtitle(intent: String?): String = when (intent) {
    "FRIEND" -> "认识朋友"
    "DATE" -> "浪漫约会"
    "BOTH" -> "都可以"
    else -> "意向未填写"
}
