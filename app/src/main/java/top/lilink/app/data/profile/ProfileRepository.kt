package top.lilink.app.data.profile

import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient

/**
 * The profile endpoints, one method per route the editor needs. No on-disk cache: a profile draft is
 * valuable but never worth showing stale (a half-saved form that silently reverts is worse than a
 * skeleton), so the screen always reads the server's copy.
 */
class ProfileRepository(
    private val api: ApiClient,
    private val json: Json,
) {
    /** `GET /me/page-bootstrap/profile`: questionnaire + saved answers + contact prefs + VIP. */
    suspend fun load(): ProfileBootstrap =
        api.decode(api.get("/me/page-bootstrap/profile"), ProfileBootstrap.serializer())

    /**
     * `PUT /me/questionnaire`. The server tries a full submission first and falls back to saving a
     * draft, so every autosave lands here regardless of how complete the form is.
     */
    suspend fun saveQuestionnaire(body: SaveQuestionnaireBody): SaveQuestionnaireResult =
        api.decode(
            api.put("/me/questionnaire", json.encodeToString(SaveQuestionnaireBody.serializer(), body)),
            SaveQuestionnaireResult.serializer(),
        )

    suspend fun loadContactPreferences(): ContactPreferencesDto =
        api.decode(api.get("/me/contact-preferences"), ContactPreferencesDto.serializer())

    /** CAS on [SaveContactPreferencesBody.revision]; a 409 means another device saved first. */
    suspend fun saveContactPreferences(body: SaveContactPreferencesBody): ContactPreferencesDto =
        api.decode(
            api.put(
                "/me/contact-preferences",
                json.encodeToString(SaveContactPreferencesBody.serializer(), body),
            ),
            ContactPreferencesDto.serializer(),
        )
}
