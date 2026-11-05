package top.lilink.app.core.net

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import top.lilink.app.core.security.SecureStore

/**
 * CookieJar that survives process death.
 *
 * The API authenticates exclusively with an httpOnly `lilink_token` cookie (no bearer, no
 * refresh endpoint), so the cookie *is* the session. It is persisted through [SecureStore]
 * (Keystore-backed AES-GCM) instead of plain SharedPreferences.
 */
class PersistentCookieJar(
    private val store: SecureStore,
    private val json: Json,
) : CookieJar {

    private val lock = Any()
    private var cookies: List<Cookie> = restore()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            // Logout answers with an expired cookie, which seals this branch.
            val merged = this.cookies.toMutableList()
            for (incoming in cookies) {
                merged.removeAll {
                    it.name == incoming.name && it.domain == incoming.domain && it.path == incoming.path
                }
                if (incoming.expiresAt > System.currentTimeMillis()) {
                    merged += incoming
                }
            }
            this.cookies = merged
            persist(merged)
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = System.currentTimeMillis()
        cookies.filter { it.expiresAt > now && it.matches(url) }
    }

    /** True when anything that looks like a session cookie is still live. */
    fun hasSession(): Boolean = synchronized(lock) {
        val now = System.currentTimeMillis()
        cookies.any { it.expiresAt > now && it.name == "lilink_token" }
    }

    fun clear() {
        synchronized(lock) {
            cookies = emptyList()
            store.remove(KEY)
        }
    }

    private fun persist(source: List<Cookie>) {
        val snapshot = source.map { it.toSnapshot() }
        store.put(KEY, json.encodeToString(SnapshotList.serializer(), SnapshotList(snapshot)))
    }

    private fun restore(): List<Cookie> {
        val raw = store.get(KEY) ?: return emptyList()
        return runCatching {
            json.decodeFromString(SnapshotList.serializer(), raw).items.mapNotNull { it.toCookie() }
        }.getOrElse { emptyList() }
    }

    @Serializable
    private data class SnapshotList(val items: List<Snapshot>)

    @Serializable
    private data class Snapshot(
        val name: String,
        val value: String,
        val domain: String,
        val path: String,
        val expiresAt: Long,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean,
    )

    private fun Cookie.toSnapshot() = Snapshot(
        name = name,
        value = value,
        domain = domain,
        path = path,
        expiresAt = expiresAt,
        secure = secure,
        httpOnly = httpOnly,
        hostOnly = hostOnly,
    )

    private fun Snapshot.toCookie(): Cookie? = runCatching {
        Cookie.Builder()
            .name(name)
            .value(value)
            .path(path)
            .expiresAt(expiresAt)
            .apply {
                if (hostOnly) hostOnlyDomain(domain) else domain(domain)
                if (secure) secure()
                if (httpOnly) httpOnly()
            }
            .build()
    }.getOrNull()

    private companion object {
        const val KEY = "cookies"
    }
}
