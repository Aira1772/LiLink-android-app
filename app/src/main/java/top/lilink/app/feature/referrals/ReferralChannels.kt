package top.lilink.app.feature.referrals

/**
 * The six share channels, in the enum order the API returns. Labels and guides are copied verbatim
 * from `packages/shared/src/referral.ts` so an invite looks the same on both clients.
 */
enum class ReferralChannel(
    val wire: String,
    val label: String,
    val hint: String,
    val guide: String,
    val opensWeChat: Boolean,
) {
    WECHAT_MOMENTS(
        wire = "WECHAT_MOMENTS",
        label = "微信朋友圈",
        hint = "适合发动态",
        guide = "链接已复制，请打开朋友圈粘贴分享",
        opensWeChat = true,
    ),
    WECHAT_GROUP(
        wire = "WECHAT_GROUP",
        label = "微信群",
        hint = "发到群聊",
        guide = "链接已复制，请打开微信群粘贴发送",
        opensWeChat = true,
    ),
    WECHAT_PRIVATE(
        wire = "WECHAT_PRIVATE",
        label = "微信私聊",
        hint = "发给一位同学",
        guide = "链接已复制，请打开微信粘贴发送",
        opensWeChat = true,
    ),
    COPY_LINK(
        wire = "COPY_LINK",
        label = "复制链接",
        hint = "任意平台都能用",
        guide = "邀请链接已复制",
        opensWeChat = false,
    ),
    QR(
        wire = "QR",
        label = "面对面扫码",
        hint = "线下直接邀请",
        guide = "请同学用微信扫一扫",
        opensWeChat = false,
    ),
    OTHER(
        wire = "OTHER",
        label = "其他 App",
        hint = "小红书、QQ 等",
        guide = "链接已复制，可在任意 App 粘贴分享",
        opensWeChat = false,
    ),
    ;

    companion object {
        fun from(wire: String?): ReferralChannel? = entries.firstOrNull { it.wire == wire }
    }
}
