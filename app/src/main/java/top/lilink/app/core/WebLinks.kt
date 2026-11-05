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
}

fun openExternal(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
