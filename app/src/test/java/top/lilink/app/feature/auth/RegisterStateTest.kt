package top.lilink.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import top.lilink.app.data.auth.SchoolOption

class RegisterStateTest {
    private val ordinary = RegisterUiState(
        email = " Person@example.com ",
        sentTo = "person@example.com",
        registrationMode = "ORDINARY_EMAIL",
        code = "123456",
        password = "pass1234",
        confirmPassword = "pass1234",
        acceptedTerms = true,
    )

    @Test
    fun ordinaryEmailCanRegisterWithoutInviteOrSchool() {
        assertNull(ordinary.validationError())
        assertEquals("person@example.com", ordinary.registerBody().email)
        assertNull(ordinary.registerBody().referralCode)
        assertNull(ordinary.registerBody().manualSchoolId)
    }

    @Test
    fun inviteAndSchoolAreEachOptionalAndSentWhenProvided() {
        val withInvite = ordinary.copy(referralCode = "INVITE234")
        val withSchool = ordinary.copy(selectedSchool = SchoolOption("school", "测试学校"))

        assertNull(withInvite.validationError())
        assertEquals("INVITE234", withInvite.registerBody().referralCode)
        assertNull(withInvite.registerBody().manualSchoolId)
        assertNull(withSchool.validationError())
        assertEquals("school", withSchool.registerBody().manualSchoolId)
        assertNull(withSchool.registerBody().referralCode)
    }

    @Test
    fun codeAndRegistrationModeBelongToTheEmailThatRequestedThem() {
        val changed = ordinary.copy(email = "other@example.com")

        assertFalse(changed.codeSent)
        assertFalse(changed.isOrdinaryEmail)
        assertEquals("请先为当前邮箱获取验证码", changed.validationError())
    }

    @Test
    fun schoolEmailLeavesTheSchoolAssignmentToTheServer() {
        val school = ordinary.copy(
            email = "person@school.example",
            sentTo = "person@school.example",
            registrationMode = "SCHOOL_EMAIL",
            selectedSchool = SchoolOption("old-school", "测试学校"),
        )

        assertNull(school.validationError())
        assertNull(school.registerBody().manualSchoolId)
    }
}
