package top.lilink.app

import android.content.Context
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.core.net.MaintenanceSignals
import top.lilink.app.core.net.PersistentCookieJar
import top.lilink.app.core.net.TlsTrust
import top.lilink.app.core.reminder.RevealReminderScheduler
import top.lilink.app.core.security.SecureStore
import top.lilink.app.data.account.AccountRepository
import top.lilink.app.data.auth.AuthApi
import top.lilink.app.data.auth.SessionRepository
import top.lilink.app.data.coupons.CouponRepository
import top.lilink.app.data.education.EducationRepository
import top.lilink.app.data.home.HomeRepository
import top.lilink.app.data.home.SnapshotStore
import top.lilink.app.data.profile.ProfileRepository
import top.lilink.app.data.referral.ReferralRepository
import top.lilink.app.data.vip.VipRepository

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

    /**
     * Filled by [ApiClient] on any 503; the shell paints the maintenance page over every route.
     * The probe gets its own client: same TLS anchors, no cookie jar, so a health check never carries
     * a session and can never feed a 401 back into the session-expiry path.
     */
    val maintenance = MaintenanceSignals(TlsTrust.client(appContext), BuildConfig.API_BASE_URL)

    val api = ApiClient(
        baseUrl = BuildConfig.API_BASE_URL,
        client = httpClient,
        json = json,
        sessionGeneration = ::sessionGeneration,
        onUnauthorized = ::expireSession,
        onMaintenance = maintenance::notify,
    )
    val authApi = AuthApi(api, json)

    private val snapshotStore = SnapshotStore(SecureStore(appContext, "lilink.snapshot"), json)
    val profileRepository = ProfileRepository(api, json)
    val couponRepository = CouponRepository(api)
    val referralRepository = ReferralRepository(api, json)
    val vipRepository = VipRepository(api, json)
    val educationRepository = EducationRepository(api, json)
    val accountRepository = AccountRepository(api, json)
    val reminderScheduler = RevealReminderScheduler(appContext)

    val session: SessionRepository = SessionRepository(authApi, cookieJar) {
        snapshotStore.clear()
        reminderScheduler.cancel()
    }
    val homeRepository = HomeRepository(api, snapshotStore, json, session)

    private fun sessionGeneration(): Long = session.state.value.generation

    private fun expireSession(generation: Long) {
        session.clear(generation, expired = true)
    }
}
