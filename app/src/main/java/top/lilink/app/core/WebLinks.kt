package top.lilink.app.core

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Pages the app deliberately hands off to the browser (server-rendered flows we do not rebuild). */
object WebLinks {
    const val BASE = "https://www.lilink.top"
    const val TERMS = "$BASE/terms"
    const val PRIVACY = "$BASE/privacy"
    const val VIP = "$BASE/dashboard/vip"
    const val ONE_TO_ONE = "$BASE/one-to-one"
    const val FAQ = "$BASE/faq"

    /**
     * The 云猫 storefront that sells VIP activation codes. Payment never happens inside the app:
     * the code is bought in the browser and redeemed with `POST /me/vip/activate`.
     */
    const val VIP_SHOP = "https://catfk.com/item/ry2djy"
    const val SUPPORT_EMAIL = "support@lilink.top"
    const val SUPPORT_WECHAT = "LiLink5201314"
}

fun openExternal(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
