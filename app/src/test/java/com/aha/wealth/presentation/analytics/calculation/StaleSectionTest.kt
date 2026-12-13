package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.R
import com.aha.wealth.domain.analytics.StaleAsset
import com.aha.wealth.domain.analytics.StaleAt
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** S-203's "Số liệu cũ ở cuối kỳ" and "Số liệu cũ ở đầu kỳ": one row per stale asset, in the order it is given. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StaleSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val ledger = PortfolioFixtureA.ledger()
    private val opened = mutableListOf<String>()

    private fun stale(
        id: String,
        age: Int,
        threshold: Int,
        value: String,
        marked: LocalDate,
    ) = StaleAsset(ledger.asset(id)!!, marked, age, threshold, BigDecimal(value))

    private fun show(
        title: Int,
        at: StaleAt,
    ) = composeRule.setContent { AmountsVisible { StaleSection(title, at) { opened += it } } }

    private val endOfPeriod =
        StaleAt(
            PortfolioFixtureA.q3,
            listOf(
                stale("gold", 69, 35, "60000000", LocalDate.of(2026, 10, 2)),
                stale("fund-c", 41, 35, "25000000", LocalDate.of(2026, 10, 30)),
            ),
            BigDecimal("20.9"),
        )

    @Test
    fun eachRowHasTheAgeTheMarkAndTheValue() {
        show(R.string.calc_stale_end_title, endOfPeriod)

        composeRule.onNodeWithText("Số liệu cũ ở cuối kỳ").assertIsDisplayed()
        composeRule.onNodeWithText("Vàng miếng · 69 ngày").assertIsDisplayed()
        composeRule.onNodeWithText("Mốc 02/10/2026 · ngưỡng 35 ngày").assertIsDisplayed()
        composeRule.onNodeWithText("60.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Quỹ mở C · 41 ngày").assertIsDisplayed()
    }

    @Test
    fun theRowsKeepTheOrderGivenAndTheTitleFollowsTheEnd() {
        show(R.string.calc_stale_start_title, endOfPeriod)

        composeRule.onNodeWithText("Số liệu cũ ở đầu kỳ").assertIsDisplayed()
        val first = composeRule.onNodeWithText("Vàng miếng · 69 ngày").getBoundsInRoot().top
        val second = composeRule.onNodeWithText("Quỹ mở C · 41 ngày").getBoundsInRoot().top
        assertTrue("$first < $second", first < second)
    }

    @Test
    fun touchingARowOpensTheAsset() {
        show(R.string.calc_stale_end_title, endOfPeriod)

        composeRule.onNodeWithText("Quỹ mở C · 41 ngày").performClick()

        assertEquals(listOf("fund-c"), opened)
    }
}
