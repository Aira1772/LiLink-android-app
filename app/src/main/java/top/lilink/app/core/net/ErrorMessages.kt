package top.lilink.app.core.net

/**
 * The API answers with English messages (Nest's default error body). The web client keeps the
 * same table in `apps/web/src/lib/api.ts`, so this is a straight port — when the API grows a new
 * message, add it in both places.
 */
private val API_ERROR_EN_TO_ZH: Map<String, String> = mapOf(
    "Questionnaire version is outdated. Reload before saving." to
        "问卷已更新，请刷新页面后重新填写。旧问卷不会覆盖新版内容。",
    "Complete the current questionnaire before opting into matching." to
        "请先完整填写新版问卷，再报名本轮匹配。",
    "Partner looks must be a continuous minimum-score range." to "请选择对方颜值最低分。",
    "This email domain is not currently accepted." to
        "该邮箱后缀不在平台当前支持的学校列表中。请使用学校在后台登记的学校邮箱域名（常见为 .edu.cn 等官方后缀）。",
    "No valid verification code was found." to "未找到有效验证码，请先返回上一步重新获取验证码。",
    "Verification code is invalid. Please request a new one." to
        "验证码不正确或已失效，请重新获取验证码。",
    "This email is already registered." to "该邮箱已注册，请直接登录。",
    "Referral code is required for non-school email registration." to
        "检测到非教育邮箱，请填写有效邀请码。",
    "Referral code is invalid." to "邀请码无效，请检查后重新输入。",
    "Referral quota for non-school email registration has been exhausted." to
        "该邀请码的普通邮箱邀请名额已用完，请更换邀请码。",
    "School selection is required for non-school email registration." to
        "检测到非教育邮箱，请选择你的学校。",
    "Selected school is invalid." to "所选学校无效，请重新选择。",
    "Email or password is incorrect." to "邮箱或密码不正确。",
    "Account has been suspended." to "账号已被暂停使用。",
    "Account is not active yet." to "账号尚未激活。",
    "Account has been deactivated." to "账号已注销。",
    "Verification email could not be delivered. Please try again later." to
        "验证邮件发送失败，请稍后再试。",
    "User account no longer exists." to "账号不存在。",
    "Submit a complete questionnaire before opting into matching." to
        "请先完成「资料」中的问卷，再参加本轮匹配。",
    "Your questionnaire is missing required fields. Please update your profile before opting into matching." to
        "你的问卷有必填项缺失，请回到「资料」补全后再参加本轮匹配。",
    "Add a one-line intro on your referral card before opting into matching." to
        "请先在「我的」完善一句话介绍，再参加本轮匹配。",
    "Your questionnaire has unsaved incomplete changes. Please finish or discard the draft before opting in." to
        "问卷有未保存的修改且必填项缺失，请回到「资料」补完或撤销修改后再参加本轮匹配。",
    "Selected contact channel must have a value." to "请选择已填写的联系方式。",
    "Phone number must use international format." to
        "手机号请使用国际格式，例如 中国 +86 138 0013 8000。",
    "Contact method value is too long." to "联系方式内容过长。",
    "Duplicate contact method type." to "联系方式类型重复。",
    "Password must include at least one letter and one number." to
        "密码需至少 8 位，且同时包含字母与数字。",
    "Terms must be accepted." to "请先阅读并同意服务条款与隐私政策。",
    "Merchant email or password is invalid." to "商家邮箱或密码不正确。",
    "Merchant authentication is required." to "请先登录商家账号。",
    "Merchant session is invalid." to "商家登录状态已失效，请重新登录。",
    "A merchant user with this email already exists." to "该邮箱已被其他商家账号使用。",
)

internal fun userFacingMessage(raw: String): String {
    val trimmed = raw.trim()
    return API_ERROR_EN_TO_ZH[trimmed] ?: trimmed
}

/**
 * The text a form should show for this failure, or null when another surface already owns it.
 *
 * A 503 is never a form's business: every screen is under the maintenance page at that moment, and
 * repeating "系统正在升级" in a red field error only leaves a stale complaint on screen after the
 * API has come back. Everything else — including 401, which is "wrong password" on the login form —
 * belongs to the caller.
 */
fun ApiException.inlineMessage(): String? = when (status) {
    503 -> null
    else -> message
}
