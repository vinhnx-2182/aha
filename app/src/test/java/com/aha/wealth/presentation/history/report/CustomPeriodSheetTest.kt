package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.PeriodResolver
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** S-204 on sample data A (update days 10/10, 10/11, 10/12/2026), seen on 15/12/2026. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CustomPeriodSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun draft(
        from: String,
        to: String,
    ): CustomPeriodDraft {
        val (start, end) = LocalDate.parse(from) to LocalDate.parse(to)
        return CustomPeriodDraft(
            start,
            end,
            LocalDate.of(2026, 12, 15),
            PeriodResolver.resolve(PortfolioFixtureA.updateDays, PeriodChoice.Custom(start, end)),
        )
    }

    private fun show(draft: CustomPeriodDraft) =
        composeRule.setContent {
            AhaTheme {
                CustomPeriodContent(
                    draft,
                    CustomPeriodActions(
                        onPickFrom = { calls += "from" },
                        onPickTo = { calls += "to" },
                        onApply = { calls += "apply" },
                        onCancel = { calls += "cancel" },
                    ),
                )
            }
        }

    @Test
    fun aValidRangePreviewsTheTwoUpdatesItWillUse() {
        show(draft("2026-10-01", "2026-12-05"))

        composeRule.onNodeWithText("Chọn kỳ").assertIsDisplayed()
        composeRule.onNodeWithText("Từ ngày").assertIsDisplayed()
        composeRule.onNodeWithText("01/10/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Đến ngày").assertIsDisplayed()
        composeRule.onNodeWithText("05/12/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Sẽ tính theo lần cập nhật nhanh").assertIsDisplayed()
        composeRule.onNodeWithText("10/10/2026 → 10/11/2026 · 2 lần cập nhật").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Mỗi đầu mút lấy lần cập nhật gần nhất tại hoặc trước ngày bạn chọn. " +
                    "App không đoán giá trị giữa hai lần cập nhật.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Dữ liệu chỉ có từ 10/10/2026.").assertIsDisplayed()
        composeRule.onNodeWithText("Áp dụng").assertIsEnabled()
    }

    @Test
    fun aRangeInsideTheDataIsNotSaidToBeCut() {
        show(draft("2026-10-20", "2026-12-20"))

        composeRule.onNodeWithText("10/10/2026 → 10/12/2026 · 3 lần cập nhật").assertIsDisplayed()
        composeRule.onNodeWithText("Dữ liệu chỉ có từ", substring = true).assertDoesNotExist()
    }

    @Test
    fun twoDaysInOneUpdateShowErrorE2InPlaceOfThePreviewAndTurnApplyOff() {
        show(draft("2026-11-15", "2026-12-05"))

        composeRule
            .onNodeWithText(
                "Hai ngày này rơi vào cùng một lần cập nhật (10/11/2026). " +
                    "Chọn khoảng rộng hơn để có đầu kỳ và cuối kỳ khác nhau.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Sẽ tính theo lần cập nhật nhanh").assertDoesNotExist()
        composeRule.onNodeWithText("Áp dụng").assertIsNotEnabled()
    }

    @Test
    fun anEndBeforeTheFirstUpdateShowsErrorE1AndTurnsApplyOff() {
        show(draft("2026-09-01", "2026-10-05"))

        composeRule
            .onNodeWithText("Chưa có lần cập nhật nhanh nào tại hoặc trước 05/10/2026.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Áp dụng").assertIsNotEnabled()
    }

    @Test
    fun withNoUpdateAtAllItIsTheSameErrorAsE1() {
        val none =
            CustomPeriodDraft(
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 15),
                PeriodResolver.resolve(emptyList(), PeriodChoice.LastUpdate),
            )

        show(none)

        assertEquals(
            PeriodGap.NoUpdates,
            (none.resolution as com.aha.wealth.domain.analytics.PeriodResolution.Unresolved).gap,
        )
        composeRule
            .onNodeWithText("Chưa có lần cập nhật nhanh nào tại hoặc trước 15/12/2026.")
            .assertIsDisplayed()
    }

    @Test
    fun theButtonsAndTheTwoFieldsCallBack() {
        show(draft("2026-10-01", "2026-12-05"))

        composeRule.onNodeWithText("Từ ngày").performClick()
        composeRule.onNodeWithText("Đến ngày").performClick()
        composeRule.onNodeWithText("Áp dụng").performClick()
        composeRule.onNodeWithText("Huỷ").performClick()

        assertEquals(listOf("from", "to", "apply", "cancel"), calls)
    }
}
