package top.lilink.app.data.profile

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HardMatchFormTest {
    private fun completeForm() = HardMatchForm(
        birthYear = "1995",
        birthMonth = "3",
        birthDay = "12",
        gender = "女",
        partnerGenders = listOf("男"),
        looks = "8",
        heightCm = "172",
        oneLinerIntro = "喜欢散步和独立电影。",
    )

    @Test
    fun `birth date is padded the way the API expects`() {
        val form = HardMatchForm(birthYear = "1995", birthMonth = "3", birthDay = "2")
        assertEquals("1995-03-02", form.birthDate)
        assertNull(HardMatchForm(birthYear = "1995", birthMonth = "3").birthDate)
        assertNull(HardMatchForm(birthYear = "1995", birthMonth = "2", birthDay = "31").birthDate)
    }

    @Test
    fun `age turns over on the birthday itself`() {
        val form = HardMatchForm(birthYear = "1995", birthMonth = "3", birthDay = "12")
        assertEquals(30, form.ageOn(LocalDate.of(2026, 3, 11)))
        assertEquals(31, form.ageOn(LocalDate.of(2026, 3, 12)))
    }

    @Test
    fun `validation follows the same order as the web form`() {
        assertEquals("请先完成所有硬性条件题目。", HardMatchForm().validationMessage())
        assertEquals(
            "多选题至少要选一项。",
            completeForm().copy(partnerGenders = emptyList()).validationMessage(),
        )
        assertEquals(
            "请填写一句话介绍。",
            completeForm().copy(oneLinerIntro = "  ").validationMessage(),
        )
        assertEquals(
            "一句话介绍请不要超过 200 字。",
            completeForm().copy(oneLinerIntro = "很".repeat(201)).validationMessage(),
        )
        assertEquals(
            "希望对方年龄下限不能大于上限。",
            completeForm().copy(partnerAgeMin = "30", partnerAgeMax = "25").validationMessage(),
        )
        assertEquals(
            "希望对方体重下限不能大于上限。",
            completeForm().copy(partnerWeightMin = "70", partnerWeightMax = "60").validationMessage(),
        )
        assertEquals(
            "体重需要在 30-300 kg 之间。",
            completeForm().copy(weightKg = "20").validationMessage(),
        )
        assertNull(completeForm().validationMessage())
    }

    @Test
    fun `a null weight from the draft never becomes the text null`() {
        val draft = buildJsonObject {
            put("weightKg", JsonNull)
            put("partnerWeightMin", JsonNull)
            put("birthYear", "1995")
        }
        val form = HardMatchForm.fromJson(draft)
        assertEquals("", form.weightKg)
        assertEquals("", form.partnerWeightMin)
        assertEquals("1995", form.birthYear)
    }

    @Test
    fun `submitted answers map back into the form`() {
        val answers = buildJsonObject {
            put("hard_birth_date", "1995-03-12")
            put("hard_gender", "女")
            put("hard_looks", 8)
            put("hard_height_cm", 172)
            put("hard_partner_age_min", 20)
            put("hard_partner_age_max", 35)
            put(
                "hard_partner_genders",
                buildJsonArray { add(JsonPrimitive("男")) },
            )
            put("hard_one_liner_intro", "喜欢散步和独立电影。")
            put(
                "hard_languages",
                buildJsonArray { add(JsonPrimitive("中文")) },
            )
        }
        val form = HardMatchForm.fromAnswers(answers)
        assertEquals("1995", form.birthYear)
        assertEquals("3", form.birthMonth)
        assertEquals("12", form.birthDay)
        assertEquals("女", form.gender)
        assertEquals("8", form.looks)
        assertEquals("172", form.heightCm)
        assertEquals("20", form.partnerAgeMin)
        assertEquals("35", form.partnerAgeMax)
        assertEquals(listOf("男"), form.partnerGenders)
        assertEquals("喜欢散步和独立电影。", form.oneLinerIntro)
    }

    @Test
    fun `draft round trip keeps every field`() {
        val form = completeForm().copy(
            partnerWeightMin = "50",
            partnerWeightMax = "80",
            weightKg = "55",
            excludedPartnerSchools = listOf("school-1"),
            excludedPartnerSchoolGenders = listOf(SchoolGenderExclusion("school-2", listOf("男"))),
        )
        assertEquals(form, HardMatchForm.fromJson(form.toJson()))
    }

    @Test
    fun `empty form round trips as an empty form`() {
        val form = HardMatchForm()
        assertEquals(form, HardMatchForm.fromJson(form.toJson() as JsonObject))
    }
}
