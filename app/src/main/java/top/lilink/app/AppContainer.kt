package top.lilink.app

import android.content.Context
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.core.net.PersistentCookieJar
import top.lilink.app.core.net.TlsTrust
import top.lilink.app.core.security.SecureStore
import top.lilink.app.data.auth.AuthApi
import top.lilink.app.data.auth.SessionRepository

/**
 * Manual dependency graph. The project stays on a single Gradle module through P2, so a hand-rolled
 * container is less build risk than Hilt/KSP; swap it out when modules split.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    val secureStore = SecureStore(appContext)
    val cookieJar = PersistentCookieJar(secureStore, json)

    private val httpClient = TlsTrust.client(appContext)
        .newBuilder()
        .cookieJar(cookieJar)
        .build()

    val api = ApiClient(BuildConfig.API_BASE_URL, httpClient, json)
    val authApi = AuthApi(api, json)
    val session = SessionRepository(authApi, cookieJar)
}
