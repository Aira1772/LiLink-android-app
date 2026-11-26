package top.lilink.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.data.auth.SessionRepository
import top.lilink.app.data.profile.ContactMethodDto
import top.lilink.app.data.profile.HardMatchForm
import top.lilink.app.data.profile.LIFESTYLE_KEYS
import top.lilink.app.data.profile.ProfileBootstrap
import top.lilink.app.data.profile.ProfileRepository
import top.lilink.app.data.profile.QuestionDto
import top.lilink.app.data.profile.SaveContactPreferencesBody
import top.lilink.app.data.profile.SaveQuestionnaireBody
import top.lilink.app.data.profile.SchoolGenderExclusion
import top.lilink.app.data.profile.SchoolOptionDto
import top.lilink.app.data.profile.toggleValue

enum class ProfileTab(val label: String) {
    SELF("关于你"),
    PARTNER("希望遇见谁"),
    VALUES("价值观"),
}

/** Questionnaire autosave state; mirrors the four phases the web exposes to its save notice. */
sealed interface SaveStatus {
    data object Idle : SaveStatus
    data object Pending : SaveStatus
    data object Saving : SaveStatus
    data class Saved(val submitted: Boolean) : SaveStatus
    data class Failed(val message: String) : SaveStatus
}

enum class ContactStatus { IDLE, PENDING, SAVING, SAVED, ERROR }

data class ContactUiState(
    val email: String = "",
    val revision: Int = 0,
    val channel: String = CHANNEL_EMAIL,
    val values: Map<String, String> = emptyMap(),
    val status: ContactStatus = ContactStatus.IDLE,
    val error: String? = null,
) {
    fun valueFor(type: String): String = values[type].orEmpty()

    companion object {
        const val CHANNEL_EMAIL = "EMAIL"
        const val CHANNEL_WECHAT = "WECHAT"
        const val CHANNEL_QQ = "QQ"
        const val CHANNEL_PHONE = "PHONE"

        /** The order the web renders: email read-only first, then the three editable channels. */
        val CHANNELS: List<Pair<String, String>> = listOf(
            CHANNEL_EMAIL to "邮箱",
            CHANNEL_WECHAT to "微信号",
            CHANNEL_QQ to "QQ 号",
            CHANNEL_PHONE to "手机号",
        )

        val EDITABLE_CHANNELS: List<String> = listOf(CHANNEL_WECHAT, CHANNEL_QQ, CHANNEL_PHONE)
    }
}

data class ProfileUiState(
    val user: AuthUser? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val versionId: String = "",
    val questions: List<QuestionDto> = emptyList(),
    val schools: List<SchoolOptionDto> = emptyList(),
    val displayName: String = "",
    val form: HardMatchForm = HardMatchForm(),
    val softAnswers: Map<String, List<String>> = emptyMap(),
    val submittedAt: String? = null,
    val vipActive: Boolean = false,
    val tab: ProfileTab = ProfileTab.SELF,
    val saveStatus: SaveStatus = SaveStatus.Idle,
    val contact: ContactUiState = ContactUiState(),
) {
    val valuesQuestions: List<QuestionDto> get() = questions.filter { it.key !in LIFESTYLE_KEYS }

    val lifestyleQuestions: List<QuestionDto> get() = questions.filter { it.key in LIFESTYLE_KEYS }

    val answeredCount: Int
        get() = questions.count { !softAnswers[it.key].isNullOrEmpty() }

    val questionnaireComplete: Boolean
        get() = questions.isNotEmpty() &&
            answeredCount == questions.size &&
            form.validationMessage() == null &&
            displayName.trim().length >= 2

    fun answerFor(key: String): List<String> = softAnswers[key].orEmpty()

    /** Everything the server needs before it accepts a save as a submission. */
    val incompleteCount: Int
        get() {
            var missing = questions.size - answeredCount
            if (displayName.trim().length < 2) missing++
            if (form.birthDate == null) missing++
            if (form.gender.isBlank()) missing++
            if (form.looks.isBlank()) missing++
            if (form.heightCm.isBlank()) missing++
            if (form.partnerGenders.isEmpty()) missing++
            if (form.oneLinerIntro.isBlank()) missing++
            return missing
        }

    val firstIncompleteTab: ProfileTab
        get() = when {
            lifestyleQuestions.any { answerFor(it.key).isEmpty() } -> ProfileTab.SELF
            valuesQuestions.any { answerFor(it.key).isEmpty() } -> ProfileTab.VALUES
            form.partnerGenders.isEmpty() -> ProfileTab.PARTNER
            else -> ProfileTab.SELF
        }
}

/**
 * Owns the whole profile editor: bootstrap, debounced autosave, contact preferences with their
 * revision CAS, and the VIP gate. Save semantics follow the server's single endpoint — every
 * `PUT /me/questionnaire` first attempts a submission and silently degrades to a draft, so the UI
 * only has to decide *when* to send, never *what kind* of save to send.
 */
class ProfileViewModel(
    private val session: SessionRepository,
    private val repository: ProfileRepository,
    /** Fired when the questionnaire flips from draft to submitted, so home can unlock opt-in. */
    private val onSubmitted: () -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private var started = false
    private var sessionGeneration = session.state.value.generation
    private var loadJob: Job? = null
    private var saveJob: Job? = null
    private var contactJob: Job? = null
    private var editSequence = 0
    private var contactSequence = 0

    init {
        viewModelScope.launch {
            session.state.collect { current ->
                if (sessionGeneration != current.generation) {
                    sessionGeneration = current.generation
                    started = false
                    loadJob?.cancel()
                    saveJob?.cancel()
                    contactJob?.cancel()
                    _state.value = ProfileUiState(user = current.user)
                } else {
                    _state.update { it.copy(user = current.user) }
                }
            }
        }
    }

    /** First composition of the tab. A second call is a no-op so switching tabs never refetches. */
    fun load() {
        if (started) return
        reload()
    }

    /** Explicit reload (version rotation, retry button). */
    fun reload() {
        started = true
        loadJob?.cancel()
        loadJob = viewModelScope.launch { doLoad() }
    }

    private suspend fun doLoad() {
        _state.update { it.copy(loading = it.versionId.isEmpty(), error = null) }
        try {
            applyBootstrap(repository.load())
        } catch (error: ApiException) {
            // 401 already owns the screen: the shell leaves for login.
            if (error.status == 401) return
            _state.update {
                it.copy(loading = false, error = error.inlineMessage() ?: "资料加载失败，请稍后重试。")
            }
        } catch (error: NetworkException) {
            _state.update { it.copy(loading = false, error = error.message) }
        }
    }

    private fun applyBootstrap(bootstrap: ProfileBootstrap) {
        val saved = bootstrap.savedQuestionnaire
        val draft = saved?.draft
        val softSource = draft?.softAnswers ?: saved?.answers ?: JsonObject(emptyMap())
        val form = when {
            draft?.hardMatchForm != null -> HardMatchForm.fromJson(draft.hardMatchForm)
            saved != null -> HardMatchForm.fromAnswers(saved.answers)
            else -> HardMatchForm()
        }
        val soft = buildMap {
            bootstrap.questionnaire.questions.forEach { question ->
                val values = readAnswerValues(softSource[question.key])
                if (values.isNotEmpty()) put(question.key, values)
            }
        }
        val contact = bootstrap.contactPreferences
        _state.update {
            it.copy(
                user = bootstrap.user,
                loading = false,
                error = null,
                versionId = bootstrap.questionnaire.id,
                questions = bootstrap.questionnaire.questions,
                schools = bootstrap.questionnaire.schools,
                displayName = draft?.displayName?.takeIf(String::isNotBlank)
                    ?: bootstrap.user.displayName.orEmpty(),
                form = form,
                softAnswers = soft,
                submittedAt = saved?.submittedAt ?: bootstrap.dashboard.questionnaireSubmittedAt,
                vipActive = bootstrap.vip?.active == true,
                saveStatus = SaveStatus.Idle,
                contact = ContactUiState(
                    email = contact.email.ifBlank { bootstrap.user.email },
                    revision = contact.revision,
                    channel = contact.preferredContactChannel,
                    values = contact.methods.associate { it.type to it.value },
                    status = ContactStatus.IDLE,
                ),
            )
        }
    }

    fun selectTab(tab: ProfileTab) {
        _state.update { it.copy(tab = tab) }
    }

    // ==== questionnaire edits ===============================================================

    fun updateDisplayName(value: String) {
        edit { it.copy(displayName = value.take(DISPLAY_NAME_MAX_LENGTH)) }
    }

    fun updateForm(transform: (HardMatchForm) -> HardMatchForm) {
        edit { it.copy(form = transform(it.form)) }
    }

    fun updateIntro(value: String) {
        edit { it.copy(form = it.form.copy(oneLinerIntro = value.take(INTRO_MAX_LENGTH))) }
    }

    fun setAnswer(key: String, values: List<String>) {
        edit {
            it.copy(softAnswers = it.softAnswers.toMutableMap().apply { put(key, values) })
        }
    }

    fun toggleAnswer(question: QuestionDto, value: String) {
        edit {
            val current = it.softAnswers[question.key].orEmpty()
            val next = when {
                !question.isMultiSelect -> listOf(value)
                value in current -> current - value
                question.selectionLimit != null && current.size >= question.selectionLimit -> current
                else -> current + value
            }
            it.copy(softAnswers = it.softAnswers.toMutableMap().apply { put(question.key, next) })
        }
    }

    // Picker helpers keep the two ends of every range ordered: a reversed range is a hard 400 on
    // the server (not a draft fallback), so the UI must never produce one.

    fun setPartnerAgeMin(value: String) = updateForm { form ->
        form.copy(
            partnerAgeMin = value,
            partnerAgeMax = if ((value.toIntOrNull() ?: 0) > (form.partnerAgeMax.toIntOrNull() ?: 0)) {
                value
            } else {
                form.partnerAgeMax
            },
        )
    }

    fun setPartnerAgeMax(value: String) = updateForm { form ->
        form.copy(
            partnerAgeMax = value,
            partnerAgeMin = if ((value.toIntOrNull() ?: 0) < (form.partnerAgeMin.toIntOrNull() ?: 0)) {
                value
            } else {
                form.partnerAgeMin
            },
        )
    }

    fun setPartnerHeightMin(value: String) = updateForm { form ->
        form.copy(
            partnerHeightMin = value,
            partnerHeightMax = if ((value.toIntOrNull() ?: 0) > (form.partnerHeightMax.toIntOrNull() ?: 0)) {
                value
            } else {
                form.partnerHeightMax
            },
        )
    }

    fun setPartnerHeightMax(value: String) = updateForm { form ->
        form.copy(
            partnerHeightMax = value,
            partnerHeightMin = if ((value.toIntOrNull() ?: 0) < (form.partnerHeightMin.toIntOrNull() ?: 0)) {
                value
            } else {
                form.partnerHeightMin
            },
        )
    }

    fun setPartnerWeightMin(value: String) {
        updateForm { form ->
            val nextMax = form.partnerWeightMax
            val clamped = if (
                value.isNotEmpty() && nextMax.isNotEmpty() &&
                (value.toIntOrNull() ?: 0) > (nextMax.toIntOrNull() ?: 0)
            ) {
                nextMax
            } else {
                value
            }
            form.copy(partnerWeightMin = clamped)
        }
    }

    fun setPartnerWeightMax(value: String) {
        updateForm { form ->
            val nextMin = form.partnerWeightMin
            val clamped = if (
                value.isNotEmpty() && nextMin.isNotEmpty() &&
                (value.toIntOrNull() ?: 0) < (nextMin.toIntOrNull() ?: 0)
            ) {
                nextMin
            } else {
                value
            }
            form.copy(partnerWeightMax = clamped)
        }
    }

    fun toggleSchoolExclusion(schoolId: String) {
        updateForm { form ->
            val excluded = toggleValue(form.excludedPartnerSchools, schoolId)
            form.copy(
                excludedPartnerSchools = excluded,
                excludedPartnerSchoolGenders = form.excludedPartnerSchoolGenders
                    .filter { it.schoolId in excluded },
            )
        }
    }

    fun toggleSchoolGender(schoolId: String, gender: String) {
        updateForm { form ->
            val current = form.excludedPartnerSchoolGenders.firstOrNull { it.schoolId == schoolId }
            val genders = toggleValue(current?.genders.orEmpty(), gender)
            val updated = form.excludedPartnerSchoolGenders.filterNot { it.schoolId == schoolId } +
                SchoolGenderExclusion(schoolId, genders)
            form.copy(excludedPartnerSchoolGenders = updated.filter { it.genders.isNotEmpty() })
        }
    }

    private fun edit(transform: (ProfileUiState) -> ProfileUiState) {
        if (_state.value.versionId.isEmpty()) return
        editSequence += 1
        _state.update { transform(it).copy(saveStatus = SaveStatus.Pending) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DEBOUNCE_MS)
            persist()
        }
    }

    /** Called from ON_STOP: the debounce window must never swallow the last keystrokes. */
    fun flush() {
        if (_state.value.saveStatus !is SaveStatus.Pending) return
        saveJob?.cancel()
        saveJob = viewModelScope.launch { persist() }
    }

    /**
     * The web reader ends with "完成问卷" instead of a submit endpoint: the server turns a
     * complete autosave into a submission, so this only forces the pending save out.
     */
    fun finish() {
        val snapshot = _state.value
        if (snapshot.incompleteCount > 0) {
            selectTab(snapshot.firstIncompleteTab)
            return
        }
        saveJob?.cancel()
        saveJob = viewModelScope.launch { persist() }
    }

    private suspend fun persist(attempt: Int = 0) {
        val snapshot = _state.value
        if (snapshot.versionId.isEmpty()) return
        val sequence = editSequence
        val body = SaveQuestionnaireBody(
            versionId = snapshot.versionId,
            answers = encodeAnswers(snapshot.questions, snapshot.softAnswers),
            hardMatchForm = snapshot.form.toJson(),
            displayName = snapshot.displayName.trim(),
        )
        _state.update { it.copy(saveStatus = SaveStatus.Saving) }

        try {
            val result = repository.saveQuestionnaire(body)
            val wasSubmitted = snapshot.submittedAt != null
            _state.update {
                it.copy(
                    submittedAt = result.questionnaireSubmittedAt ?: it.submittedAt,
                    saveStatus = SaveStatus.Saved(result.submitted),
                )
            }
            if (result.submitted && !wasSubmitted) onSubmitted()
            // Typing while the request was in flight: send the newer text too.
            if (editSequence != sequence) {
                saveJob = viewModelScope.launch { persist() }
            }
        } catch (error: ApiException) {
            when {
                error.status == 401 -> Unit
                error.status == 400 && error.message.contains("outdated", ignoreCase = true) -> {
                    _state.update {
                        it.copy(saveStatus = SaveStatus.Failed("问卷已更新，正在重新载入…"))
                    }
                    doLoad()
                }
                error.status >= 500 && attempt < MAX_SAVE_ATTEMPTS -> {
                    _state.update { it.copy(saveStatus = SaveStatus.Pending) }
                    delay(RETRY_DELAY_MS)
                    persist(attempt + 1)
                }
                else -> _state.update {
                    it.copy(
                        saveStatus = SaveStatus.Failed(
                            error.inlineMessage()?.let(::saveFailureMessage) ?: "保存失败，请稍后重试。",
                        ),
                    )
                }
            }
        } catch (error: NetworkException) {
            if (attempt < MAX_SAVE_ATTEMPTS) {
                _state.update { it.copy(saveStatus = SaveStatus.Pending) }
                delay(RETRY_DELAY_MS)
                persist(attempt + 1)
            } else {
                _state.update { it.copy(saveStatus = SaveStatus.Failed(error.message ?: "网络异常，稍后会自动重试。")) }
            }
        }
    }

    // ==== contact preferences ===============================================================

    fun setContactChannel(type: String) {
        contactEdit { it.copy(channel = type, error = null) }
    }

    fun setContactValue(type: String, value: String) {
        contactEdit {
            it.copy(
                values = it.values.toMutableMap().apply { put(type, value.take(CONTACT_VALUE_MAX_LENGTH)) },
                error = null,
            )
        }
    }

    private fun contactEdit(transform: (ContactUiState) -> ContactUiState) {
        contactSequence += 1
        _state.update { it.copy(contact = transform(it.contact).copy(status = ContactStatus.PENDING)) }
        contactJob?.cancel()
        contactJob = viewModelScope.launch {
            delay(CONTACT_DEBOUNCE_MS)
            persistContact()
        }
    }

    fun flushContact() {
        if (_state.value.contact.status != ContactStatus.PENDING) return
        contactJob?.cancel()
        contactJob = viewModelScope.launch { persistContact() }
    }

    private suspend fun persistContact(attempt: Int = 0) {
        val contact = _state.value.contact
        val methodValues = ContactUiState.EDITABLE_CHANNELS
            .mapNotNull { type ->
                val value = contact.valueFor(type).trim()
                if (value.isEmpty()) null else ContactMethodDto(type, value)
            }

        val validation = validateContact(contact)
        if (validation != null) {
            _state.update { it.copy(contact = it.contact.copy(status = ContactStatus.IDLE, error = validation)) }
            return
        }

        val sequence = contactSequence
        _state.update { it.copy(contact = it.contact.copy(status = ContactStatus.SAVING, error = null)) }
        try {
            val result = repository.saveContactPreferences(
                SaveContactPreferencesBody(
                    revision = contact.revision,
                    preferredContactChannel = contact.channel,
                    methods = methodValues,
                ),
            )
            _state.update {
                it.copy(
                    contact = it.contact.copy(
                        revision = result.revision,
                        channel = result.preferredContactChannel,
                        email = result.email.ifBlank { it.contact.email },
                        values = ContactUiState.EDITABLE_CHANNELS
                            .associateWith { type -> result.methods.firstOrNull { m -> m.type == type }?.value.orEmpty() },
                        status = ContactStatus.SAVED,
                        error = null,
                    ),
                )
            }
            if (contactSequence != sequence) {
                contactJob = viewModelScope.launch { persistContact() }
            }
        } catch (error: ApiException) {
            when {
                error.status == 401 -> Unit
                // Another device saved first: refresh the CAS token and replay once with our drafts.
                error.status == 409 && attempt == 0 -> {
                    runCatching {
                        val fresh = repository.loadContactPreferences()
                        _state.update {
                            it.copy(contact = it.contact.copy(revision = fresh.revision))
                        }
                    }
                    persistContact(attempt = 1)
                }
                error.status == 409 -> _state.update {
                    it.copy(
                        contact = it.contact.copy(
                            status = ContactStatus.ERROR,
                            error = "联系方式已在其他页面更新。当前填写内容已保留，下拉刷新后可重试。",
                        ),
                    )
                }
                else -> _state.update {
                    it.copy(
                        contact = it.contact.copy(
                            status = ContactStatus.ERROR,
                            error = error.inlineMessage() ?: "联系方式保存失败，请稍后重试。",
                        ),
                    )
                }
            }
        } catch (error: NetworkException) {
            _state.update {
                it.copy(contact = it.contact.copy(status = ContactStatus.ERROR, error = error.message))
            }
        }
    }

    private fun validateContact(contact: ContactUiState): String? {
        val selected = contact.channel
        if (selected in ContactUiState.EDITABLE_CHANNELS && contact.valueFor(selected).isBlank()) {
            return "请填写选中的联系方式，填写后自动保存。"
        }
        contact.values.forEach { (type, value) ->
            if (value.length > CONTACT_VALUE_MAX_LENGTH) {
                return "联系方式内容请不要超过 120 个字符。"
            }
            if (type == ContactUiState.CHANNEL_PHONE && value.isNotBlank() && !isPlausiblePhone(value)) {
                return "手机号请带国家码，例如 +8613800138000。"
            }
        }
        return null
    }

    // ==== encoding ==========================================================================

    private fun encodeAnswers(
        questions: List<QuestionDto>,
        answers: Map<String, List<String>>,
    ): JsonObject = buildJsonObject {
        questions.forEach { question ->
            val values = answers[question.key].orEmpty().filter(String::isNotBlank)
            if (values.isEmpty()) return@forEach
            if (question.isMultiSelect) {
                put(question.key, JsonArray(values.map(::JsonPrimitive)))
            } else {
                put(question.key, JsonPrimitive(values.first()))
            }
        }
    }

    private fun readAnswerValues(element: JsonElement?): List<String> =
        when (element) {
            is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.content }.filter(String::isNotBlank)
            is JsonPrimitive -> listOf(element.content).filter(String::isNotBlank)
            else -> emptyList()
        }

    companion object {
        private const val AUTOSAVE_DEBOUNCE_MS = 800L
        private const val CONTACT_DEBOUNCE_MS = 500L
        private const val RETRY_DELAY_MS = 2_000L
        private const val MAX_SAVE_ATTEMPTS = 2
        private const val DISPLAY_NAME_MAX_LENGTH = 30
        private const val INTRO_MAX_LENGTH = 200
        private const val CONTACT_VALUE_MAX_LENGTH = 120

        /** The server counts UTF-16 units too, so the limit is checked on the raw string. */
        private fun isPlausiblePhone(value: String): Boolean =
            value.startsWith("+") && value.count(Char::isDigit) in 7..15

        /**
         * `displayName must be longer than or equal to 2 characters` is the one server message worth
         * translating; everything else is already Chinese or too raw to show verbatim.
         */
        private fun saveFailureMessage(raw: String): String =
            if (raw.contains("displayName", ignoreCase = true)) {
                "昵称至少需要 2 个字符，请到「关于你 → 昵称」修改。"
            } else {
                raw
            }
    }
}

