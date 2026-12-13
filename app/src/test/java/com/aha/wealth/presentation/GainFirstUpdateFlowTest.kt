package com.aha.wealth.presentation

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.platform.Platform
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.platform.PlatformType
import com.aha.wealth.domain.portfolio.PortfolioSampleA
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import javax.inject.Inject

/** F-102 on a fresh install with a single quick update: there is no period yet, so no figure anywhere. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GainFirstUpdateFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val sample = PortfolioSampleA(LocalDate.now().minusDays(1))

    @Before
    fun doOneQuickUpdate() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(
                Platform("vcb", "Vietcombank", PlatformType.BANK, null, PlatformStatus.ACTIVE, null, 1L, 1L),
            )
            quickUpdates.save(QuickUpdate("q3", sample.q3, 1L, 0, 0), emptyList(), emptyList())
            val savings = sample.assets.first { it.id == "sav-a" }
            assets.create(
                savings.copy(status = AssetStatus.TRACKED, stoppedAt = null),
                sample.valuations.last { it.assetId == savings.id },
            )
        }
    }

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule
            .onAllNodes(hasText(text, substring = substring), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isNotEmpty()
    }

    @Test
    fun withOneQuickUpdateTheCardAndTheReportSayTheGainCannotBeToldYet() {
        waitFor("Chưa tính được")
        waitFor("Cần ít nhất 2 lần cập nhật nhanh", substring = true)

        composeRule.onNodeWithText("Chưa tính được").performClick()

        waitFor("Kỳ")
        waitFor("Chưa tính được")
        waitFor("Kỳ này chỉ có 1 lần cập nhật nhanh", substring = true)
        composeRule.onNodeWithText("= Kiếm được").assertDoesNotExist()
    }
}
