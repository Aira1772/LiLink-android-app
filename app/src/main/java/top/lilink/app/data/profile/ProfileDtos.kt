package top.lilink.app.data.profile

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import top.lilink.app.data.auth.AuthUser

/**
 * Wire subset of `GET /me/page-bootstrap/profile` (page-bootstrap.controller.ts:91). Everything the
 * Android editor can change is modeled; the web-only reader metadata (`attention`, legacy `profile`
 * JSON, `questionnaireProgress`) is deliberately left out so it cannot leak into state we own.
 */
@Serializable
data class ProfileBootstrap(
    val user: AuthUser,
    val questionnaire: QuestionnaireDto,
    val savedQuestionnaire: SavedQuestionnaireDto? = null,
    val contactPreferences: ContactPreferencesDto = ContactPreferencesDto(),
    val dashboard: ProfileDashboardDto = ProfileDashboardDto(),
    val vip: VipStatusDto? = null,
)

@Serializable
data class QuestionnaireDto(
    val id: String = "",
    val questions: List<QuestionDto> = emptyList(),
    val schools: List<SchoolOptionDto> = emptyList(),
)

/**
 * One questionnaire question. The API normalizes every option to `{value,label}` and always serves
 * `required: true`; SCALE/SINGLE_SELECT answers are a string, MULTI_SELECT answers a string array.
 */
@Serializable
data class QuestionDto(
    val key: String = "",
    val prompt: String = "",
    val type: String = "SINGLE_SELECT",
    val required: Boolean = true,
    val selectionLimit: Int? = null,
    val options: List<QuestionOptionDto> = emptyList(),
) {
    val isMultiSelect: Boolean get() = type == MULTI_SELECT

    companion object {
        const val SCALE = "SCALE"
        const val SINGLE_SELECT = "SINGLE_SELECT"
        const val MULTI_SELECT = "MULTI_SELECT"
    }
}

@Serializable
data class QuestionOptionDto(
    val value: String = "",
    val label: String = "",
)

@Serializable
data class SchoolOptionDto(
    val id: String = "",
    val name: String = "",
)

/**
 * `savedQuestionnaire` from the bootstrap. `answers` holds the submitted (or last draft-derived)
 * soft answers plus normalized hard-match fields; `draft` is present while the submission is
 * incomplete. `null` at the call site means "no response yet or the version rotated".
 */
@Serializable
data class SavedQuestionnaireDto(
    val vipFiltersActive: Boolean = false,
    val versionId: String? = null,
    val currentVersionId: String? = null,
    val answers: JsonObject = JsonObject(emptyMap()),
    val submittedAt: String? = null,
    val draft: QuestionnaireDraftDto? = null,
)

@Serializable
data class QuestionnaireDraftDto(
    val softAnswers: JsonObject = JsonObject(emptyMap()),
    val hardMatchForm: JsonObject? = null,
    val displayName: String = "",
)

@Serializable
data class ContactPreferencesDto(
    val email: String = "",
    val revision: Int = 0,
    val preferredContactChannel: String = "EMAIL",
    val methods: List<ContactMethodDto> = emptyList(),
)

@Serializable
data class ContactMethodDto(
    val type: String = "",
    val value: String = "",
)

@Serializable
data class VipStatusDto(
    val active: Boolean = false,
    val expiresAt: String? = null,
    val advancedFiltersAvailable: Boolean = false,
)

@Serializable
data class ProfileDashboardDto(
    val questionnaireSubmittedAt: String? = null,
)

/**
 * `PUT /me/questionnaire`. The server first tries a full submission; anything incomplete falls back
 * to storing this as a draft, so one request covers both paths (account-questionnaire.service.ts).
 */
@Serializable
data class SaveQuestionnaireBody(
    val versionId: String,
    val answers: JsonObject,
    val hardMatchForm: JsonObject,
    val displayName: String,
)

@Serializable
data class SaveQuestionnaireResult(
    val saveState: String = "DRAFT",
    val questionnaireSubmittedAt: String? = null,
    val hasDraft: Boolean = false,
) {
    val submitted: Boolean get() = saveState == "SUBMITTED"
}

/** `PUT /me/contact-preferences`; [revision] is the CAS token returned by the previous read/write. */
@Serializable
data class SaveContactPreferencesBody(
    val revision: Int,
    val preferredContactChannel: String,
    val methods: List<ContactMethodDto>,
)
