package top.lilink.app.feature.match

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The history/label rules are copied from the web (`MatchHistoryList`, `limitedHistoryExplanation`),
 * so these cases double as a cross-language contract check.
 */
class MatchFormatTest {

    @Test
    fun `visible match reads as success, limited wins over it`() {
        assertEquals("匹配成功", historyResultLabel("MATCHED", "VISIBLE"))
        assertEquals("展示受限", historyResultLabel("MATCHED", "LIMITED"))
        assertEquals("未匹配到", historyResultLabel("UNMATCHED", "NOT_APPLICABLE"))
        assertEquals("未参与匹配", historyResultLabel("NOT_PARTICIPATED", "NOT_APPLICABLE"))
    }

    @Test
    fun `questions from older snapshots fall back to the unmatched label`() {
        assertEquals("未匹配到", historyResultLabel(null, null))
    }

    @Test
    fun `description only explains the rounds that need it`() {
        assertEquals("这轮你没有报名，未参与匹配。", historyDescription("NOT_PARTICIPATED", "NOT_APPLICABLE", null))
        assertEquals(
            "你已参加这轮匹配，但暂未找到合适的同学。",
            historyDescription("UNMATCHED", "NOT_APPLICABLE", null),
        )
        assertNull(historyDescription("MATCHED", "VISIBLE", null))
        assertEquals(
            "该条记录因你曾举报相关匹配而隐藏了对方可识别信息。",
            historyDescription("MATCHED", "LIMITED", "REPORTED"),
        )
    }

    @Test
    fun `limited reasons map to the three web explanations`() {
        assertEquals(
            "该条记录因你曾举报相关匹配而隐藏了对方可识别信息。",
            limitedExplanation("REPORTED"),
        )
        assertEquals(
            "对方已注销账号，不再展示相关资料与联系方式。",
            limitedExplanation("ACCOUNT_DEACTIVATED"),
        )
        assertEquals(
            "该条记录因你与对方存在屏蔽关系，仅保留流程信息。",
            limitedExplanation("BLOCKED"),
        )
        assertEquals(
            "该条匹配记录的可识别信息已被系统隐藏。",
            limitedExplanation(null),
        )
    }

    @Test
    fun `report handling label hides the button once reported`() {
        assertNull(reportHandlingLabel(null))
        assertEquals("举报处理中", reportHandlingLabel("OPEN"))
        assertEquals("处理完成", reportHandlingLabel("RESOLVED"))
        assertEquals("已驳回", reportHandlingLabel("DISMISSED"))
    }

    @Test
    fun `partner gender line joins with a separator`() {
        assertEquals("期待认识你", partnerGendersLine(emptyList()))
        assertEquals("希望认识女", partnerGendersLine(listOf("女")))
        assertEquals("希望认识女、非二元", partnerGendersLine(listOf("女", "非二元")))
    }

    @Test
    fun `intent subtitle matches the web weekly intent labels`() {
        assertEquals("认识朋友", intentSubtitle("FRIEND"))
        assertEquals("浪漫约会", intentSubtitle("DATE"))
        assertEquals("都可以", intentSubtitle("BOTH"))
        assertEquals("意向未填写", intentSubtitle(null))
    }
}
