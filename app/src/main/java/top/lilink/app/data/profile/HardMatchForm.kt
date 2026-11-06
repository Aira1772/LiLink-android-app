package top.lilink.app.data.profile

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

/**
 * Kotlin port of `packages/shared/src/hard-match-form.ts` + the constants of
 * `packages/shared/src/hard-match.ts`. The API receives the raw form (all values as strings) and
 * builds the canonical answer record server-side, so this type stays a faithful text form: the
 * only place strings become numbers is the server's `buildHardMatchAnswerRecordFromFormInput`.
 */
data class HardMatchForm(
    val birthYear: String = "",
    val birthMonth: String = "",
    val birthDay: String = "",
    val partnerAgeMin: String = "1",
    val partnerAgeMax: String = "100",
    val gender: String = "",
    val partnerGenders: List<String> = emptyList(),
    val nationality: String = "中国",
    val partnerNationalities: List<String> = emptyList(),
    val languages: List<String> = listOf("中文"),
    val partnerLanguages: List<String> = emptyList(),
    val looks: String = "",
    val partnerSmokingStatus: List<String> = emptyList(),
    val partnerDrinkingFrequency: List<String> = emptyList(),
    val partnerExerciseFrequency: List<String> = emptyList(),
    val partnerLooks: List<String> = HARD_MATCH_LOOKS,
    val heightCm: String = "",
    val partnerHeightMin: String = "120",
    val partnerHeightMax: String = "220",
    val weightKg: String = "",
    val partnerWeightMin: String = "",
    val partnerWeightMax: String = "",
    val oneLinerIntro: String = "",
    val excludedPartnerSchools: List<String> = emptyList(),
    val excludedPartnerSchoolGenders: List<SchoolGenderExclusion> = emptyList(),
) {
    /** The birth date as the API wants it, or null while any part is still blank. */
    val birthDate: String?
        get() {
            val year = birthYear.toIntOrNull() ?: return null
            val month = birthMonth.toIntOrNull() ?: return null
            val day = birthDay.toIntOrNull() ?: return null
            val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
            return "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)
        }

    /** Age in whole years, UTC-based like `calculateAgeOnDate` on the web. */
    fun ageOn(today: LocalDate = LocalDate.now()): Int? {
        val date = birthDate?.let(LocalDate::parse) ?: return null
        var age = today.year - date.year
        if (today.monthValue < date.monthValue ||
            (today.monthValue == date.monthValue && today.dayOfMonth < date.dayOfMonth)
        ) {
            age -= 1
        }
        return age.takeIf { it >= 0 }
    }

    /**
     * Client-side guard mirroring `buildHardMatchAnswerRecord` + `normalizeHardMatchAnswers`.
     * Reversed ranges are a hard 400 on the server (not an "incomplete → draft" signal), so the
     * editor clamps them and this check only reports genuinely missing input.
     */
    fun validationMessage(): String? = when {
        birthDate == null || gender.isBlank() || looks.isBlank() || heightCm.isBlank() ->
            "请先完成所有硬性条件题目。"
        partnerGenders.isEmpty() || partnerLooks.isEmpty() -> "多选题至少要选一项。"
        oneLinerIntro.isBlank() -> "请填写一句话介绍。"
        oneLinerIntro.length > HARD_MATCH_ONE_LINER_MAX_LENGTH -> "一句话介绍请不要超过 200 字。"
        (partnerAgeMin.toIntOrNull() ?: 0) > (partnerAgeMax.toIntOrNull() ?: 0) ->
            "希望对方年龄下限不能大于上限。"
        (partnerHeightMin.toIntOrNull() ?: 0) > (partnerHeightMax.toIntOrNull() ?: 0) ->
            "希望对方身高下限不能大于上限。"
        weightKg.toIntOrNull()?.let { it !in HARD_MATCH_WEIGHT_MIN_KG..HARD_MATCH_WEIGHT_MAX_KG } == true ->
            "体重需要在 30-300 kg 之间。"
        partnerWeightMin.toIntOrNull()?.let { it !in HARD_MATCH_WEIGHT_MIN_KG..HARD_MATCH_WEIGHT_MAX_KG } == true ->
            "希望对方体重需要在 30-300 kg 之间。"
        partnerWeightMax.toIntOrNull()?.let { it !in HARD_MATCH_WEIGHT_MIN_KG..HARD_MATCH_WEIGHT_MAX_KG } == true ->
            "希望对方体重需要在 30-300 kg 之间。"
        (partnerWeightMin.toIntOrNull() ?: 0) > (partnerWeightMax.toIntOrNull() ?: Int.MAX_VALUE) ->
            "希望对方体重下限不能大于上限。"
        else -> null
    }

    fun toJson(): JsonObject = buildJsonObject {
        put("birthYear", birthYear)
        put("birthMonth", birthMonth)
        put("birthDay", birthDay)
        put("partnerAgeMin", partnerAgeMin)
        put("partnerAgeMax", partnerAgeMax)
        put("gender", gender)
        put("partnerGenders", partnerGenders.toJsonArray())
        put("nationality", nationality)
        put("partnerNationalities", partnerNationalities.toJsonArray())
        put("languages", languages.toJsonArray())
        put("partnerLanguages", partnerLanguages.toJsonArray())
        put("looks", looks)
        put("partnerSmokingStatus", partnerSmokingStatus.toJsonArray())
        put("partnerDrinkingFrequency", partnerDrinkingFrequency.toJsonArray())
        put("partnerExerciseFrequency", partnerExerciseFrequency.toJsonArray())
        put("partnerLooks", partnerLooks.toJsonArray())
        put("heightCm", heightCm)
        put("partnerHeightMin", partnerHeightMin)
        put("partnerHeightMax", partnerHeightMax)
        put("weightKg", weightKg)
        put("partnerWeightMin", partnerWeightMin)
        put("partnerWeightMax", partnerWeightMax)
        put("oneLinerIntro", oneLinerIntro)
        put("excludedPartnerSchools", excludedPartnerSchools.toJsonArray())
        put(
            "excludedPartnerSchoolGenders",
            buildJsonArray {
                excludedPartnerSchoolGenders.forEach { exclusion ->
                    add(
                        buildJsonObject {
                            put("schoolId", exclusion.schoolId)
                            put("genders", exclusion.genders.toJsonArray())
                        },
                    )
                }
            },
        )
    }

    companion object {
        /** Reads a stored (already submitted) answer set back into form state. */
        fun fromAnswers(answers: JsonObject): HardMatchForm {
            val defaults = HardMatchForm()
            val (year, month, day) = splitBirthDate(answers.stringOrNull("hard_birth_date"))
            return defaults.copy(
                birthYear = year,
                birthMonth = month,
                birthDay = day,
                partnerAgeMin = answers.intStringOrNull("hard_partner_age_min") ?: defaults.partnerAgeMin,
                partnerAgeMax = answers.intStringOrNull("hard_partner_age_max") ?: defaults.partnerAgeMax,
                gender = answers.stringOrNull("hard_gender").orEmpty(),
                partnerGenders = answers.stringList("hard_partner_genders"),
                nationality = answers.stringOrNull("hard_nationality") ?: defaults.nationality,
                partnerNationalities = answers.stringList("hard_partner_nationalities"),
                languages = answers.stringList("hard_languages").ifEmpty { defaults.languages },
                partnerLanguages = answers.stringList("hard_partner_languages"),
                looks = answers.intStringOrNull("hard_looks").orEmpty(),
                partnerSmokingStatus = answers.stringList("hard_partner_smoking_status"),
                partnerDrinkingFrequency = answers.stringList("hard_partner_drinking_frequency"),
                partnerExerciseFrequency = answers.stringList("hard_partner_exercise_frequency"),
                partnerLooks = answers.stringList("hard_partner_looks").ifEmpty { HARD_MATCH_LOOKS },
                heightCm = answers.intStringOrNull("hard_height_cm").orEmpty(),
                partnerHeightMin = answers.intStringOrNull("hard_partner_height_min")
                    ?: defaults.partnerHeightMin,
                partnerHeightMax = answers.intStringOrNull("hard_partner_height_max")
                    ?: defaults.partnerHeightMax,
                weightKg = answers.intStringOrNull("hard_weight_kg").orEmpty(),
                partnerWeightMin = answers.intStringOrNull("hard_partner_weight_min").orEmpty(),
                partnerWeightMax = answers.intStringOrNull("hard_partner_weight_max").orEmpty(),
                oneLinerIntro = answers.stringOrNull("hard_one_liner_intro").orEmpty(),
                excludedPartnerSchools = answers.stringList("hard_excluded_partner_schools"),
                excludedPartnerSchoolGenders = readSchoolGenderExclusions(
                    answers["hard_excluded_partner_school_genders"],
                ),
            )
        }

        /** Reads the draft form exactly as the server sanitized it (all strings, same shape). */
        fun fromJson(raw: JsonObject): HardMatchForm {
            val defaults = HardMatchForm()
            return HardMatchForm(
                birthYear = raw.stringOrNull("birthYear") ?: "",
                birthMonth = raw.stringOrNull("birthMonth") ?: "",
                birthDay = raw.stringOrNull("birthDay") ?: "",
                partnerAgeMin = raw.stringOrNull("partnerAgeMin") ?: defaults.partnerAgeMin,
                partnerAgeMax = raw.stringOrNull("partnerAgeMax") ?: defaults.partnerAgeMax,
                gender = raw.stringOrNull("gender").orEmpty(),
                partnerGenders = raw.stringList("partnerGenders"),
                nationality = raw.stringOrNull("nationality") ?: defaults.nationality,
                partnerNationalities = raw.stringList("partnerNationalities"),
                languages = raw.stringList("languages").ifEmpty { defaults.languages },
                partnerLanguages = raw.stringList("partnerLanguages"),
                looks = raw.stringOrNull("looks").orEmpty(),
                partnerSmokingStatus = raw.stringList("partnerSmokingStatus"),
                partnerDrinkingFrequency = raw.stringList("partnerDrinkingFrequency"),
                partnerExerciseFrequency = raw.stringList("partnerExerciseFrequency"),
                partnerLooks = raw.stringList("partnerLooks").ifEmpty { HARD_MATCH_LOOKS },
                heightCm = raw.stringOrNull("heightCm").orEmpty(),
                partnerHeightMin = raw.stringOrNull("partnerHeightMin") ?: defaults.partnerHeightMin,
                partnerHeightMax = raw.stringOrNull("partnerHeightMax") ?: defaults.partnerHeightMax,
                weightKg = raw.stringOrNull("weightKg").orEmpty(),
                partnerWeightMin = raw.stringOrNull("partnerWeightMin").orEmpty(),
                partnerWeightMax = raw.stringOrNull("partnerWeightMax").orEmpty(),
                oneLinerIntro = raw.stringOrNull("oneLinerIntro").orEmpty(),
                excludedPartnerSchools = raw.stringList("excludedPartnerSchools"),
                excludedPartnerSchoolGenders = readSchoolGenderExclusions(
                    raw["excludedPartnerSchoolGenders"],
                ),
            )
        }

        private fun splitBirthDate(raw: String?): Triple<String, String, String> {
            val parts = raw?.split("-").orEmpty()
            if (parts.size != 3 || parts.any { it.isBlank() }) return Triple("", "", "")
            return Triple(parts[0], parts[1].trimStart('0').ifEmpty { "0" }, parts[2].trimStart('0').ifEmpty { "0" })
        }

        private fun readSchoolGenderExclusions(element: JsonElement?): List<SchoolGenderExclusion> {
            val array = element as? JsonArray ?: return emptyList()
            return array.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                val schoolId = obj.stringOrNull("schoolId") ?: return@mapNotNull null
                SchoolGenderExclusion(schoolId, obj.stringList("genders"))
            }
        }
    }
}

data class SchoolGenderExclusion(
    val schoolId: String,
    val genders: List<String>,
)

private fun List<String>.toJsonArray(): JsonArray = buildJsonArray { forEach { add(JsonPrimitive(it)) } }

// JsonNull is a JsonPrimitive whose content is the literal "null", so it has to be filtered out
// before it leaks into the form as a value (the server sends null for e.g. an unset weight).
private fun JsonObject.stringOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    return (element as? JsonPrimitive)?.content
}

private fun JsonObject.intStringOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    return primitive.content.trim().takeIf { it.isNotEmpty() }
}

private fun JsonObject.stringList(key: String): List<String> {
    val array = this[key] as? JsonArray ?: return emptyList()
    return array.mapNotNull { element ->
        if (element is JsonNull) null else (element as? JsonPrimitive)?.content?.takeIf(String::isNotBlank)
    }
}

// === Constants ported from packages/shared/src/hard-match.ts ==============================

const val HARD_MATCH_ONE_LINER_MAX_LENGTH = 200
const val HARD_MATCH_HEIGHT_MIN_CM = 120
const val HARD_MATCH_HEIGHT_MAX_CM = 230
const val HARD_MATCH_FORM_HEIGHT_MAX_CM = 220
const val HARD_MATCH_WEIGHT_MIN_KG = 30
const val HARD_MATCH_WEIGHT_MAX_KG = 300
const val HARD_MATCH_AGE_MIN = 1
const val HARD_MATCH_AGE_MAX = 100

val HARD_MATCH_GENDERS: List<String> = listOf("男", "女", "非二元")
val HARD_MATCH_LOOKS: List<String> = (1..10).map(Int::toString)

val HARD_MATCH_NATIONALITIES: List<String> = listOf(
    "中国", "美国", "加拿大", "英国", "法国", "德国", "意大利", "西班牙", "葡萄牙", "荷兰",
    "比利时", "瑞士", "瑞典", "挪威", "丹麦", "芬兰", "爱尔兰", "奥地利", "波兰", "捷克",
    "俄罗斯", "乌克兰", "土耳其", "日本", "韩国", "新加坡", "马来西亚", "泰国", "越南", "印度尼西亚",
    "菲律宾", "印度", "巴基斯坦", "孟加拉国", "尼泊尔", "斯里兰卡", "澳大利亚", "新西兰", "巴西", "阿根廷",
    "墨西哥", "智利", "哥伦比亚", "秘鲁", "南非", "埃及", "摩洛哥", "阿联酋", "沙特阿拉伯", "以色列",
)

val HARD_MATCH_LANGUAGES: List<String> = listOf(
    "中文", "粤语", "英语", "日语", "韩语", "法语", "德语", "西班牙语", "葡萄牙语", "意大利语",
    "荷兰语", "俄语", "乌克兰语", "波兰语", "捷克语", "瑞典语", "挪威语", "丹麦语", "芬兰语", "希腊语",
    "土耳其语", "阿拉伯语", "希伯来语", "印地语", "乌尔都语", "孟加拉语", "泰米尔语", "泰卢固语", "马拉地语", "旁遮普语",
    "古吉拉特语", "尼泊尔语", "僧伽罗语", "泰语", "越南语", "印度尼西亚语", "马来语", "菲律宾语", "缅甸语", "高棉语",
    "老挝语", "波斯语", "库尔德语", "斯瓦希里语", "阿姆哈拉语", "豪萨语", "祖鲁语", "南非荷兰语", "罗马尼亚语", "匈牙利语",
)

/** The three lifestyle single-selects, in the order the profile page renders them. */
val LIFESTYLE_CHOICES: List<LifestyleChoice> = listOf(
    LifestyleChoice(
        key = "exercise_frequency",
        prompt = "锻炼频率",
        options = listOf("很少或不锻炼", "每周 1–2 次", "每周 3–4 次", "每周 5 次及以上"),
    ),
    LifestyleChoice(
        key = "smoking_status",
        prompt = "吸烟情况",
        options = listOf("不吸烟", "偶尔吸烟", "经常吸烟", "每天吸烟"),
    ),
    LifestyleChoice(
        key = "drinking_frequency",
        prompt = "饮酒频率",
        options = listOf("不饮酒", "偶尔社交饮酒", "每周 1–2 次", "每周 3 次及以上"),
    ),
)

data class LifestyleChoice(
    val key: String,
    val prompt: String,
    val options: List<String>,
)

val LIFESTYLE_KEYS: Set<String> = LIFESTYLE_CHOICES.map(LifestyleChoice::key).toSet()

/** Scores 1–10 as the web describes them (`profile-field-state.ts` LOOKS_DESCRIPTIONS). */
val LOOKS_DESCRIPTIONS: Map<String, String> = mapOf(
    "1" to "1–3分：五官存在明显硬伤，第一眼不太容易留下好印象。",
    "2" to "1–3分：五官存在明显硬伤，第一眼不太容易留下好印象。",
    "3" to "1–3分：五官存在明显硬伤，第一眼不太容易留下好印象。",
    "4" to "4分：普通路人长相，收拾一下会好一些。",
    "5" to "5分：干净顺眼，属于大多数人的水平。",
    "6" to "6分：在人群里比较显眼，容易被人记住。",
    "7" to "7分：明显的清秀或帅气，常有被搭讪的经历。",
    "8" to "8分：非常出挑，走到哪里都会被多看几眼。",
    "9" to "9分：接近模特或艺人的水准。",
    "10" to "10分：极为少见的高颜值，几乎无可挑剔。",
)

val AGE_OPTIONS: List<String> = (HARD_MATCH_AGE_MIN..HARD_MATCH_AGE_MAX).map(Int::toString)
val HEIGHT_OPTIONS: List<String> = (HARD_MATCH_HEIGHT_MIN_CM..HARD_MATCH_HEIGHT_MAX_CM).map(Int::toString)
val WEIGHT_OPTIONS: List<String> = (HARD_MATCH_WEIGHT_MIN_KG..HARD_MATCH_WEIGHT_MAX_KG).map(Int::toString)
val FORM_HEIGHT_OPTIONS: List<String> =
    (HARD_MATCH_HEIGHT_MIN_CM..HARD_MATCH_FORM_HEIGHT_MAX_CM).map(Int::toString)

/** `currentYear - 1` back a full century, newest first, like `BIRTH_YEAR_OPTIONS`. */
fun birthYearOptions(today: LocalDate = LocalDate.now()): List<String> =
    (1..100).map { (today.year - it).toString() }

fun buildDayOptions(year: String, month: String): List<String> {
    val parsedYear = year.toIntOrNull() ?: return emptyList()
    val parsedMonth = month.toIntOrNull() ?: return emptyList()
    if (parsedMonth !in 1..12) return emptyList()
    val days = LocalDate.of(parsedYear, parsedMonth, 1).lengthOfMonth()
    return (1..days).map(Int::toString)
}

fun toggleValue(values: List<String>, value: String): List<String> =
    if (value in values) values - value else values + value
