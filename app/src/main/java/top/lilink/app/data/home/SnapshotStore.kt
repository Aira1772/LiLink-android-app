package top.lilink.app.data.home

import kotlinx.serialization.json.Json
import top.lilink.app.core.security.SecureStore

/**
 * Encrypted last-known home payload. Kept in [SecureStore] rather than a plain DataStore because a
 * shared/rooted device should not be able to read another account's cycle data off disk; the
 * decryption cost is one Keystore call and happens off the main thread.
 */
class SnapshotStore(
    private val store: SecureStore,
    private val json: Json,
) {
    fun load(): HomeSnapshot? {
        val stored = store.get(KEY) ?: return null
        return runCatching { json.decodeFromString(HomeSnapshot.serializer(), stored) }.getOrNull()
    }

    fun save(snapshot: HomeSnapshot) {
        store.put(KEY, json.encodeToString(HomeSnapshot.serializer(), snapshot))
    }

    fun clear() {
        store.remove(KEY)
    }

    private companion object {
        const val KEY = "home_snapshot"
    }
}
