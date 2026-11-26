package top.lilink.app.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.data.profile.AGE_OPTIONS
import top.lilink.app.data.profile.FORM_HEIGHT_OPTIONS
import top.lilink.app.data.profile.HARD_MATCH_GENDERS
import top.lilink.app.data.profile.HARD_MATCH_LANGUAGES
import top.lilink.app.data.profile.HARD_MATCH_LOOKS
import top.lilink.app.data.profile.HARD_MATCH_NATIONALITIES
import top.lilink.app.data.profile.HEIGHT_OPTIONS
import top.lilink.app.data.profile.LIFESTYLE_CHOICES
import top.lilink.app.data.profile.LOOKS_DESCRIPTIONS
import top.lilink.app.data.profile.QuestionDto
import top.lilink.app.data.profile.SchoolOptionDto
import top.lilink.app.data.profile.WEIGHT_OPTIONS
import top.lilink.app.data.profile.birthYearOptions
import top.lilink.app.data.profile.buildDayOptions
import top.lilink.app.data.profile.toggleValue
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.keyboardPadding
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * "我的资料" — the whole P2 editor in one scroll: about-you card (name, intro, contacts, hard
 * facts), partner expectations, and the 21 soft questions. Everything autosaves; the server
 * turns a complete payload into a submission and an incomplete one into a draft, so the screen
 * only shows state instead of owning a submit button.
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<PickerSpec?>(null) }
    var schoolDialogOpen by remember { mutableStateOf(false) }
    var vipDialogOpen by remember { mutableStateOf(false) }

    // The debounce window must not swallow the last edits when the user leaves the tab.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flush()
        viewModel.flushContact()
    }
    LaunchedEffect(Unit) { viewModel.load() }

    picker?.let { spec ->
        PickerDialog(
            title = spec.title,
            options = spec.options,
            selected = spec.selected,
            onPick = spec.onPick,
            onDismiss = { picker = null },
            labels = spec.labels,
        )
    }

    if (schoolDialogOpen) {
        SchoolExclusionDialog(
            schools = state.schools,
            selected = state.form.excludedPartnerSchools,
            onToggleSchool = viewModel::toggleSchoolExclusion,
            onDismiss = { schoolDialogOpen = false },
        )
    }

    if (vipDialogOpen) {
        VipGateDialog(onDismiss = { vipDialogOpen = false })
    }

    when {
        state.loading -> LiLinkLoading(modifier = modifier, text = "正在读取你的资料…")
        state.error != null -> LiLinkError(
            message = state.error.orEmpty(),
            modifier = modifier,
            onRetry = viewModel::reload,
        )
        else -> ProfileContent(
            state = state,
            onSelectTab = viewModel::selectTab,
            onDisplayName = viewModel::updateDisplayName,
            onIntro = viewModel::updateIntro,
            onContactChannel = viewModel::setContactChannel,
            onContactValue = viewModel::setContactValue,
            onForm = viewModel::updateForm,
            onAnswer = viewModel::setAnswer,
            onToggleAnswer = viewModel::toggleAnswer,
            onPartnerAgeMin = viewModel::setPartnerAgeMin,
            onPartnerAgeMax = viewModel::setPartnerAgeMax,
            onPartnerHeightMin = viewModel::setPartnerHeightMin,
            onPartnerHeightMax = viewModel::setPartnerHeightMax,
            onPartnerWeightMin = viewModel::setPartnerWeightMin,
            onPartnerWeightMax = viewModel::setPartnerWeightMax,
            onOpenPicker = { picker = it },
            onOpenSchools = { schoolDialogOpen = true },
            onRequireVip = { vipDialogOpen = true },
            onFinish = viewModel::finish,
            modifier = modifier,
        )
    }
}

@Composable
private fun ProfileContent(
    state: ProfileUiState,
    onSelectTab: (ProfileTab) -> Unit,
    onDisplayName: (String) -> Unit,
    onIntro: (String) -> Unit,
    onContactChannel: (String) -> Unit,
    onContactValue: (String, String) -> Unit,
    onForm: ((top.lilink.app.data.profile.HardMatchForm) -> top.lilink.app.data.profile.HardMatchForm) -> Unit,
    onAnswer: (String, List<String>) -> Unit,
    onToggleAnswer: (QuestionDto, String) -> Unit,
    onPartnerAgeMin: (String) -> Unit,
    onPartnerAgeMax: (String) -> Unit,
    onPartnerHeightMin: (String) -> Unit,
    onPartnerHeightMax: (String) -> Unit,
    onPartnerWeightMin: (String) -> Unit,
    onPartnerWeightMax: (String) -> Unit,
    onOpenPicker: (PickerSpec) -> Unit,
    onOpenSchools: () -> Unit,
    onRequireVip: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val today = remember { java.time.LocalDate.now() }
    LazyColumn(
        // Without this the keyboard simply covers the field being typed into on Android 7–10:
        // those windows keep their full height, so the list never scrolls the field into view.
        modifier = modifier.fillMaxSize().keyboardPadding(),
        contentPadding = PaddingValues(
            start = LiLinkSpacing.Xl,
            end = LiLinkSpacing.Xl,
            top = LiLinkSpacing.Sm,
            bottom = LiLinkSpacing.Xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "让我们更了解你",
                    fontSize = 12.sp,
                    letterSpacing = 2.sp,
                    color = LiLinkColors.Brand,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Text(
                    text = "我的资料",
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontSize = 30.sp,
                    color = LiLinkColors.Ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "从日常习惯到心动偏好，慢慢写下真实的你。",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = LiLinkColors.InkSecondary,
                )
            }
        }

        item(key = "progress") {
            ProgressCard(
                answered = state.answeredCount,
                total = state.questions.size,
                submitted = state.submittedAt != null,
                complete = state.questionnaireComplete,
            )
        }

        item(key = "tabs") {
            Column(verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                ProfileTabs(selected = state.tab, onSelect = onSelectTab)
                SaveStatusLine(
                    status = state.saveStatus,
                    submitted = state.submittedAt != null,
                    error = null,
                )
            }
        }

        when (state.tab) {
            ProfileTab.SELF -> {
                item(key = "self-intro") {
                    ProfileCard {
                        GroupTitle("关于你", "匹配成功后，对方会看到这里的内容。")
                        LiLinkTextField(
                            value = state.displayName,
                            onValueChange = onDisplayName,
                            label = "昵称",
                            placeholder = "希望 TA 怎样称呼你",
                            hint = if (state.displayName.trim().length == 1) {
                                "昵称至少需要 2 个字符"
                            } else {
                                "2–30 个字符"
                            },
                            error = if (state.displayName.trim().length == 1) {
                                "昵称至少需要 2 个字符"
                            } else {
                                null
                            },
                            modifier = Modifier.testTag("profile-nickname"),
                        )
                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        ProfileTextArea(
                            value = form.oneLinerIntro,
                            onValueChange = onIntro,
                            label = "一句话介绍",
                            placeholder = "比如：喜欢散步和独立电影，期待遇见能一起分享日常的人。",
                            maxLength = 200,
                            minLines = 4,
                            fieldTag = "profile-intro",
                        )
                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        ContactEditor(
                            contact = state.contact,
                            onSelectChannel = onContactChannel,
                            onValueChange = onContactValue,
                        )
                    }
                }

                item(key = "self-basics") {
                    ProfileCard {
                        GroupTitle("基本信息", "这些是硬性条件，会直接影响谁能匹配到你。")

                        Text("出生日期", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            PickerField(
                                label = "年",
                                value = form.birthYear,
                                placeholder = "选择",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "出生年份",
                                            options = birthYearOptions(today),
                                            selected = form.birthYear,
                                            labels = { "$it 年" },
                                            onPick = { value -> onForm { it.copy(birthYear = value) } },
                                        ),
                                    )
                                },
                                tag = "profile-birth-year",
                                modifier = Modifier.weight(1.4f),
                            )
                            PickerField(
                                label = "月",
                                value = form.birthMonth,
                                placeholder = "选择",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "出生月份",
                                            options = (1..12).map(Int::toString),
                                            selected = form.birthMonth,
                                            labels = { "$it 月" },
                                            onPick = { value ->
                                                onForm {
                                                    val day = it.birthDay.toIntOrNull()
                                                    val maxDay = buildDayOptions(it.birthYear, value).size
                                                    it.copy(
                                                        birthMonth = value,
                                                        birthDay = if (day != null && day > maxDay) "" else it.birthDay,
                                                    )
                                                }
                                            },
                                        ),
                                    )
                                },
                                tag = "profile-birth-month",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "日",
                                value = form.birthDay,
                                // 年/月/日 are spelled out above each field; repeating them inside made the
                                // value too wide for three fields on a 320dp phone.
                                placeholder = if (form.birthYear.isBlank() || form.birthMonth.isBlank()) "先选" else "选择",
                                enabled = form.birthYear.isNotBlank() && form.birthMonth.isNotBlank(),
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "出生日期",
                                            options = buildDayOptions(form.birthYear, form.birthMonth),
                                            selected = form.birthDay,
                                            labels = { "$it 日" },
                                            onPick = { value -> onForm { it.copy(birthDay = value) } },
                                        ),
                                    )
                                },
                                tag = "profile-birth-day",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            text = form.ageOn(today)?.let { "你现在 $it 岁" } ?: "填写出生日期后会自动计算年龄",
                            fontSize = 11.sp,
                            color = LiLinkColors.InkMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )

                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        Text("性别", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(LiLinkSpacing.Sm))
                        ChoiceChips(
                            options = HARD_MATCH_GENDERS,
                            selected = listOfNotNull(form.gender.takeIf(String::isNotBlank)),
                            onToggle = { value -> onForm { it.copy(gender = value) } },
                        )

                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        Text("颜值自评", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(LiLinkSpacing.Sm))
                        ChoiceChips(
                            options = HARD_MATCH_LOOKS,
                            selected = listOfNotNull(form.looks.takeIf(String::isNotBlank)),
                            labels = { "$it 分" },
                            onToggle = { value -> onForm { it.copy(looks = value) } },
                        )
                        if (form.looks.isNotBlank()) {
                            Text(
                                text = LOOKS_DESCRIPTIONS[form.looks].orEmpty(),
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
                                color = LiLinkColors.InkMuted,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }

                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            PickerField(
                                label = "身高",
                                value = form.heightCm,
                                placeholder = "选择",
                                suffix = " cm",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "身高",
                                            options = HEIGHT_OPTIONS,
                                            selected = form.heightCm,
                                            labels = { "$it cm" },
                                            onPick = { value -> onForm { it.copy(heightCm = value) } },
                                        ),
                                    )
                                },
                                tag = "profile-height",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "体重",
                                value = form.weightKg,
                                placeholder = "选择",
                                suffix = " kg",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "体重",
                                            options = WEIGHT_OPTIONS,
                                            selected = form.weightKg,
                                            labels = { "$it kg" },
                                            onPick = { value -> onForm { it.copy(weightKg = value) } },
                                        ),
                                    )
                                },
                                tag = "profile-weight",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            PickerField(
                                label = "国籍",
                                value = form.nationality,
                                placeholder = "选择",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "国籍",
                                            options = HARD_MATCH_NATIONALITIES,
                                            selected = form.nationality,
                                            onPick = { value -> onForm { it.copy(nationality = value) } },
                                        ),
                                    )
                                },
                                tag = "profile-nationality",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "常用语言",
                                value = form.languages.firstOrNull().orEmpty(),
                                placeholder = "选择",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "常用语言（可多选）",
                                            options = HARD_MATCH_LANGUAGES,
                                            selected = form.languages.firstOrNull().orEmpty(),
                                            onPick = { value ->
                                                onForm { it.copy(languages = toggleValue(it.languages, value)) }
                                            },
                                        ),
                                    )
                                },
                                tag = "profile-languages",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (form.languages.isNotEmpty()) {
                            Text(
                                text = "已选：${form.languages.joinToString("、")}",
                                fontSize = 11.sp,
                                color = LiLinkColors.InkMuted,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }

                item(key = "self-lifestyle") {
                    ProfileCard {
                        GroupTitle("生活习惯", "没有对错，只用来找到更合拍的人。")
                        state.lifestyleQuestions.forEachIndexed { index, question ->
                            if (index > 0) Spacer(Modifier.height(LiLinkSpacing.Lg))
                            Text(
                                text = question.prompt,
                                fontSize = 13.sp,
                                color = LiLinkColors.Ink,
                            )
                            Spacer(Modifier.height(2.dp))
                            question.options.forEach { option ->
                                RadioOptionRow(
                                    label = option.label,
                                    selected = state.answerFor(question.key).contains(option.value),
                                    onClick = { onToggleAnswer(question, option.value) },
                                )
                            }
                        }
                    }
                }
            }

            ProfileTab.PARTNER -> {
                item(key = "partner-identity") {
                    ProfileCard {
                        GroupTitle("期待的另一半", "年龄和性别决定谁能被你看到。")
                        Text("希望对方年龄", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            PickerField(
                                label = "下限",
                                value = form.partnerAgeMin,
                                placeholder = "选择",
                                suffix = " 岁",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方年龄下限",
                                            options = AGE_OPTIONS,
                                            selected = form.partnerAgeMin,
                                            labels = { "$it 岁" },
                                            onPick = onPartnerAgeMin,
                                        ),
                                    )
                                },
                                tag = "profile-partner-age-min",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "上限",
                                value = form.partnerAgeMax,
                                placeholder = "选择",
                                suffix = " 岁",
                                onClick = {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方年龄上限",
                                            options = AGE_OPTIONS,
                                            selected = form.partnerAgeMax,
                                            labels = { "$it 岁" },
                                            onPick = onPartnerAgeMax,
                                        ),
                                    )
                                },
                                tag = "profile-partner-age-max",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(LiLinkSpacing.Xl))
                        Text("希望对方的性别", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(LiLinkSpacing.Sm))
                        ChoiceChips(
                            options = HARD_MATCH_GENDERS,
                            selected = form.partnerGenders,
                            onToggle = { value ->
                                onForm { it.copy(partnerGenders = toggleValue(it.partnerGenders, value)) }
                            },
                        )
                        Text(
                            text = if (form.partnerGenders.isEmpty()) "至少选择一项；全选表示不限。" else "已选：${form.partnerGenders.joinToString("、")}",
                            fontSize = 11.sp,
                            color = LiLinkColors.InkMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                item(key = "partner-lifestyle") {
                    ProfileCard {
                        GroupTitle("相处偏好", "可多选；不选表示都可以。")
                        LIFESTYLE_CHOICES.forEachIndexed { index, choice ->
                            if (index > 0) Spacer(Modifier.height(LiLinkSpacing.Lg))
                            val selected = when (choice.key) {
                                "exercise_frequency" -> form.partnerExerciseFrequency
                                "smoking_status" -> form.partnerSmokingStatus
                                else -> form.partnerDrinkingFrequency
                            }
                            Text(choice.prompt, fontSize = 13.sp, color = LiLinkColors.Ink)
                            Spacer(Modifier.height(LiLinkSpacing.Sm))
                            ChoiceChips(
                                options = choice.options,
                                selected = selected,
                                onToggle = { value ->
                                    onForm { current ->
                                        when (choice.key) {
                                            "exercise_frequency" -> current.copy(
                                                partnerExerciseFrequency = toggleValue(current.partnerExerciseFrequency, value),
                                            )
                                            "smoking_status" -> current.copy(
                                                partnerSmokingStatus = toggleValue(current.partnerSmokingStatus, value),
                                            )
                                            else -> current.copy(
                                                partnerDrinkingFrequency = toggleValue(current.partnerDrinkingFrequency, value),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "partner-vip") {
                    ProfileCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GroupTitle("高级筛选")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VipBadge()
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.vipActive) "已开通 VIP，以下条件会参与硬性匹配。" else "开通 VIP 后解锁颜值、身高、体重与学校排除。",
                                fontSize = 12.sp,
                                color = LiLinkColors.InkSecondary,
                            )
                        }
                        Spacer(Modifier.height(LiLinkSpacing.Lg))

                        val enabled = state.vipActive
                        PickerField(
                            label = "希望对方的颜值",
                            value = form.partnerLooks.minOrNull().orEmpty(),
                            placeholder = "选择",
                            suffix = " 分及以上",
                            enabled = enabled,
                            onClick = {
                                if (!enabled) {
                                    onRequireVip()
                                } else {
                                    onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方的颜值",
                                            options = HARD_MATCH_LOOKS,
                                            selected = form.partnerLooks.minOrNull().orEmpty(),
                                            labels = { "$it 分及以上" },
                                            onPick = { value ->
                                                val floor = value.toIntOrNull() ?: 1
                                                onForm { it.copy(partnerLooks = (floor..10).map(Int::toString)) }
                                            },
                                        ),
                                    )
                                }
                            },
                        )

                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        Text("希望对方身高", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            PickerField(
                                label = "下限",
                                value = form.partnerHeightMin,
                                placeholder = "选择",
                                suffix = " cm",
                                enabled = enabled,
                                onClick = {
                                    if (!enabled) onRequireVip() else onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方身高下限",
                                            options = FORM_HEIGHT_OPTIONS,
                                            selected = form.partnerHeightMin,
                                            labels = { "$it cm" },
                                            onPick = onPartnerHeightMin,
                                        ),
                                    )
                                },
                                tag = "profile-partner-height-min",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "上限",
                                value = form.partnerHeightMax,
                                placeholder = "选择",
                                suffix = " cm",
                                enabled = enabled,
                                onClick = {
                                    if (!enabled) onRequireVip() else onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方身高上限",
                                            options = FORM_HEIGHT_OPTIONS,
                                            selected = form.partnerHeightMax,
                                            labels = { "$it cm" },
                                            onPick = onPartnerHeightMax,
                                        ),
                                    )
                                },
                                tag = "profile-partner-height-max",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        Text("希望对方体重", fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm)) {
                            val weightOptions = listOf("") + WEIGHT_OPTIONS
                            PickerField(
                                label = "下限",
                                value = form.partnerWeightMin,
                                placeholder = "不限",
                                suffix = " kg",
                                enabled = enabled,
                                onClick = {
                                    if (!enabled) onRequireVip() else onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方体重下限",
                                            options = weightOptions,
                                            selected = form.partnerWeightMin,
                                            labels = { if (it.isEmpty()) "不限" else "$it kg" },
                                            onPick = onPartnerWeightMin,
                                        ),
                                    )
                                },
                                tag = "profile-partner-weight-min",
                                modifier = Modifier.weight(1f),
                            )
                            PickerField(
                                label = "上限",
                                value = form.partnerWeightMax,
                                placeholder = "不限",
                                suffix = " kg",
                                enabled = enabled,
                                onClick = {
                                    if (!enabled) onRequireVip() else onOpenPicker(
                                        PickerSpec(
                                            title = "希望对方体重上限",
                                            options = weightOptions,
                                            selected = form.partnerWeightMax,
                                            labels = { if (it.isEmpty()) "不限" else "$it kg" },
                                            onPick = onPartnerWeightMax,
                                        ),
                                    )
                                },
                                tag = "profile-partner-weight-max",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        PickerField(
                            label = "按学校排除",
                            value = if (form.excludedPartnerSchools.isEmpty()) {
                                "不限"
                            } else {
                                "已排除 ${form.excludedPartnerSchools.size} 所"
                            },
                            placeholder = "不限",
                            enabled = enabled,
                            onClick = { if (!enabled) onRequireVip() else onOpenSchools() },
                        )
                        if (!enabled) {
                            LockedHint("非 VIP 用户会忽略这些条件，匹配时按不限处理。")
                        }
                    }
                }
            }

            ProfileTab.VALUES -> {
                item(key = "values-header") {
                    ProfileCard {
                        GroupTitle(
                            "价值观与相处偏好",
                            "共 ${state.valuesQuestions.size} 题，帮助算法了解你更在意什么。",
                        )
                        Text(
                            text = "全部题目答完后会自动提交。",
                            fontSize = 12.sp,
                            color = LiLinkColors.InkMuted,
                        )
                    }
                }
                state.valuesQuestions.forEach { question ->
                    item(key = "q-${question.key}") {
                        QuestionCard(
                            question = question,
                            selected = state.answerFor(question.key),
                            onToggle = { value -> onToggleAnswer(question, value) },
                        )
                    }
                }
            }
        }

        // Mirrors the web reader footer: it never posts a separate submit, it points at what is
        // still missing and otherwise waits for the autosave that the server accepts as a submit.
        item(key = "finish") {
            FinishCard(
                state = state,
                onGoToIncomplete = { onSelectTab(state.firstIncompleteTab) },
                onFinish = onFinish,
            )
        }
    }
}

@Composable
private fun FinishCard(
    state: ProfileUiState,
    onGoToIncomplete: () -> Unit,
    onFinish: () -> Unit,
) {
    val missing = state.incompleteCount
    ProfileCard {
        Text(
            text = when {
                missing > 0 -> "还有 $missing 项必填待完善"
                state.submittedAt != null -> "资料已提交"
                else -> "必答项已完成"
            },
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 15.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                missing > 0 -> "补全后会自动提交；提交后才能报名本周匹配。"
                state.submittedAt != null -> "报名时会使用你现在的资料。"
                else -> "正在保存，稍等片刻即可提交。"
            },
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Md))
        if (missing > 0) {
            LiLinkSecondaryButton(
                text = "去补全 →",
                onClick = onGoToIncomplete,
                modifier = Modifier.fillMaxWidth().testTag("profile-finish"),
            )
        } else {
            LiLinkButton(
                text = if (state.submittedAt != null) "完成问卷" else "保存并提交",
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().testTag("profile-finish"),
            )
        }
    }
}

@Composable
private fun QuestionCard(
    question: QuestionDto,
    selected: List<String>,
    onToggle: (String) -> Unit,
) {
    val labels = remember(question.key) {
        question.options.associate { it.value to it.label }
    }
    val values = question.options.map { it.value }
    ProfileCard {
        Text(
            text = question.prompt,
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = LiLinkColors.Ink,
        )
        if (question.isMultiSelect) {
            Text(
                text = question.selectionLimit?.let { "最多选择 $it 项 · 已选 ${selected.size} / $it" }
                    ?: "可多选 · 已选 ${selected.size} 项",
                fontSize = 11.sp,
                color = if (question.selectionLimit != null && selected.size == question.selectionLimit) {
                    LiLinkColors.Success
                } else {
                    LiLinkColors.InkMuted
                },
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        when {
            question.isMultiSelect || question.type == QuestionDto.SCALE ->
                ChoiceChips(
                    options = values,
                    selected = selected,
                    labels = { labels[it] ?: it },
                    onToggle = onToggle,
                    limit = if (question.isMultiSelect) question.selectionLimit else 1,
                    tagPrefix = "profile-q-${question.key}",
                )
            else -> values.forEachIndexed { index, value ->
                RadioOptionRow(
                    label = labels[value] ?: value,
                    selected = selected.contains(value),
                    onClick = { onToggle(value) },
                    tag = "profile-q-${question.key}-$index",
                )
            }
        }
    }
}

/** Called from ON_STOP by [ProfileScreen]; kept for symmetry with the contact editor. */
@Composable
private fun SchoolExclusionDialog(
    schools: List<SchoolOptionDto>,
    selected: List<String>,
    onToggleSchool: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiLinkColors.Surface,
        title = {
            Text(
                text = "按学校排除",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .height(380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "勾选后，这些学校的人不会进入你的匹配。",
                    fontSize = 12.sp,
                    color = LiLinkColors.InkSecondary,
                    modifier = Modifier.padding(bottom = LiLinkSpacing.Md),
                )
                if (schools.isEmpty()) {
                    Text("学校列表暂不可用。", fontSize = 13.sp, color = LiLinkColors.InkMuted)
                }
                schools.forEach { school ->
                    val checked = school.id in selected
                    RadioOptionRow(
                        label = school.name,
                        selected = checked,
                        onClick = { onToggleSchool(school.id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", style = MaterialTheme.typography.labelLarge, color = LiLinkColors.Brand)
            }
        },
    )
}

@Composable
private fun VipGateDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiLinkColors.Surface,
        title = {
            Text(
                text = "VIP 高级筛选",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
            )
        },
        text = {
            Text(
                text = "颜值、身高、体重与学校排除会作为硬性条件参与匹配，开通 VIP 后可以设置。开通入口在「用户中心 · 会员」中开放。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = LiLinkColors.InkSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了", style = MaterialTheme.typography.labelLarge, color = LiLinkColors.Brand)
            }
        },
    )
}

/** Everything a picker needs, so one dialog serves every enum and number choice on the page. */
data class PickerSpec(
    val title: String,
    val options: List<String>,
    val selected: String,
    val onPick: (String) -> Unit,
    val labels: (String) -> String = { it },
)
