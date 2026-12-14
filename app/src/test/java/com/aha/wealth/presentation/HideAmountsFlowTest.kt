package com.aha.wealth.presentation

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.MainActivity
import com.aha.wealth.core.designsystem.MaskedAmount
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.settings.AppSettingsRepository
import com.aha.wealth.testing.assertNoAmountShown
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

/**
 * F-009 end to end: the eye on S0 hides the amounts on every screen, the choice outlives the activity, and the switch
 * in the settings is the same setting. FPT: 1.000 shares at 85.000 ₫.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HideAmountsFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var settings: AppSettingsRepository

    private val total = "85.000.000 ₫"

    @Before
    fun addFpt() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(testPlatform("tcbs", "TCBS"))
            assets.create(
                storedAsset("fpt", "FPT", "tcbs"),
                Valuation(
                    "fpt-v",
                    "fpt",
                    LocalDate.now(),
                    BigDecimal("1000"),
                    BigDecimal("85000"),
                    BigDecimal("85000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
    }

    private fun waitFor(
        matcher: SemanticsMatcher,
        unmerged: Boolean = true,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun theEyeHidesEveryScreenKeepsItAfterRestartAndTheSwitchShowsTheAmountsAgain() {
        // A new install: the setting is missing, so S0 shows the total once it has been read.
        waitFor(hasText(total))
        composeRule.onNodeWithContentDescription("Ẩn số tiền").performClick()
        waitFor(hasContentDescription("Hiện số tiền"))
        composeRule.assertNoAmountShown()

        // S7 follows without its own button.
        composeRule.onNodeWithText("Tài sản").performClick()
        waitFor(hasText("FPT"))
        composeRule.assertNoAmountShown()
        composeRule.onNodeWithText("FPT").performClick()
        waitFor(hasText("cổ phiếu × ${MaskedAmount.TEXT} · định giá", substring = true))
        composeRule.assertNoAmountShown()

        // The choice is saved, and a new activity still hides.
        assertTrue(runBlocking { settings.observeHideAmounts().first() })
        composeRule.activityRule.scenario.recreate()
        waitFor(hasText("cổ phiếu × ${MaskedAmount.TEXT} · định giá", substring = true))
        composeRule.assertNoAmountShown()

        // The switch in the settings is the same setting.
        pressBack()
        pressBack()
        waitFor(hasContentDescription("Hiện số tiền"))
        composeRule.onNodeWithContentDescription("Cài đặt").performClick()
        // The switch row reads as one node with its label only in the merged tree.
        waitFor(isToggleable() and hasText("Ẩn số tiền"), unmerged = false)
        composeRule.onNode(isToggleable() and hasText("Ẩn số tiền")).performClick()
        pressBack()
        waitFor(hasText(total))
        composeRule.onNodeWithContentDescription("Ẩn số tiền").assertExists()
    }
}
