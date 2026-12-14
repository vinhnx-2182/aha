package com.aha.wealth.presentation.asset.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.core.navigation.AssetRoutes
import com.aha.wealth.domain.analytics.holding.ObserveHoldingProfitLossUseCase
import com.aha.wealth.domain.asset.AddValuationUseCase
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.DeleteAssetUseCase
import com.aha.wealth.domain.asset.DeleteValuationUseCase
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ObserveAssetDetailUseCase
import com.aha.wealth.domain.asset.ObserveAssetsUseCase
import com.aha.wealth.domain.asset.ReopenAssetUseCase
import com.aha.wealth.domain.asset.StopTrackingAssetUseCase
import com.aha.wealth.domain.asset.UpdateValuationUseCase
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.customCategory
import com.aha.wealth.domain.asset.defaultCategory
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.sequentialIds
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.goal.InMemoryGoalRepository
import com.aha.wealth.domain.goal.ObserveAssetAllocationsUseCase
import com.aha.wealth.domain.goal.allocation.SetAssetAllocationsUseCase
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.ObserveTransactionsUseCase
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.testing.AmountsVisible
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AssetDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val openedPlatforms = mutableListOf<String>()
    private val edited = mutableListOf<String>()
    private val calls = mutableListOf<String>()

    private val actions =
        AssetDetailActions(
            onBack = {},
            onOpenPlatform = { openedPlatforms += it },
            onEdit = { edited += it },
            onStop = { calls += "stop" },
            onConfirmStop = { calls += "confirmStop" },
            onReopen = { calls += "reopen" },
            onDelete = { calls += "delete" },
            onConfirmDelete = { calls += "confirmDelete" },
            onDismissDialog = { calls += "dismiss" },
            onRecordTransaction = { calls += "record" },
        )
    private val createdAt = 1_764_979_200_000L

    private val fpt =
        Asset(
            id = "fpt",
            name = "FPT",
            categoryId = "stock",
            platformId = "tcbs",
            valuationMethod = ValuationMethod.QUANTITY_PRICE,
            unit = AssetUnit.SHARE,
            currency = "VND",
            costBasis = BigDecimal("72000000"),
            note = null,
            status = AssetStatus.TRACKED,
            stoppedAt = null,
            createdAt = createdAt,
            updatedAt = createdAt,
        )

    private fun stockValuation(
        id: String,
        date: LocalDate,
        price: String,
    ) = Valuation(
        id,
        "fpt",
        date,
        BigDecimal("1000"),
        BigDecimal(price),
        BigDecimal(price).multiply(BigDecimal("1000")),
        "VND",
        ValuationSource.MANUAL,
        1L,
    )

    private val latest = stockValuation("new", LocalDate.of(2026, 12, 6), "85000")
    private val older = stockValuation("old", LocalDate.of(2026, 11, 1), "80000")

    private val fptDetail =
        AssetDetail(fpt, latest, "TCBS", listOf(latest, older), BigDecimal("72000"), defaultCategory("stock"))

    private val deposit =
        AssetDetail(
            asset =
                fpt.copy(
                    id = "sav",
                    name = "Sổ tiết kiệm 12 tháng",
                    categoryId = "deposit",
                    platformId = "vcb",
                    valuationMethod = ValuationMethod.TOTAL_VALUE,
                    unit = null,
                    costBasis = null,
                    note = "Đáo hạn tháng 6",
                ),
            current =
                Valuation(
                    "d",
                    "sav",
                    LocalDate.of(2026, 12, 5),
                    null,
                    null,
                    BigDecimal("200000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            platformName = "Vietcombank",
            valuations = emptyList(),
            averageCost = null,
            category = defaultCategory("deposit"),
        )

    private fun show(
        state: AssetDetailUiState,
        dialog: AssetDetailDialog? = null,
        transactionCanceled: Boolean = false,
    ) {
        composeRule.setContent {
            AmountsVisible {
                AssetDetailScreen(
                    state = state,
                    actions = actions,
                    dialog = dialog,
                    transactionCanceled = transactionCanceled,
                )
            }
        }
    }

    private fun openMenu() = composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()

    private fun count(value: String) = composeRule.onAllNodesWithText(value).fetchSemanticsNodes().size

    private val singleValuation = deposit.copy(valuations = listOf(deposit.current))

    private fun row(date: String) = composeRule.onNode(hasText(date) and hasClickAction())

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    @Test
    fun aQuantityPriceAssetShowsItsValuationLineAndEveryStat() {
        show(AssetDetailUiState.Loaded(fptDetail))

        text("Cổ phiếu · TCBS").assertIsDisplayed()
        text("FPT").assertIsDisplayed()
        val value = composeRule.onAllNodesWithText("85.000.000\u00A0₫", useUnmergedTree = true)
        assertEquals(2, value.fetchSemanticsNodes().size)
        value[0].assertIsDisplayed()
        text("1.000 cổ phiếu × 85.000\u00A0₫ · định giá 06/12/2026 · nhập tay").assertIsDisplayed()
        text("Số lượng").assertIsDisplayed()
        text("1.000 cổ phiếu").assertIsDisplayed()
        text("Giá vốn trung bình").assertIsDisplayed()
        text("72.000\u00A0₫").assertIsDisplayed()
        text("Tổng giá vốn").assertIsDisplayed()
        text("72.000.000\u00A0₫").assertIsDisplayed()
    }

    @Test
    fun theHistoryListsEveryValuationInTheGivenOrderWithQuantityTimesPrice() {
        show(AssetDetailUiState.Loaded(fptDetail))

        // The rows, not the chart's end dates, which repeat the first and last day.
        val newer =
            row("06/12/2026")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot.top
        val old =
            row("01/11/2026")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertEquals(true, newer < old)
        text("1.000 × 85.000\u00A0₫").performScrollTo().assertIsDisplayed()
        text("1.000 × 80.000\u00A0₫").performScrollTo().assertIsDisplayed()
        assertEquals(2, composeRule.onAllNodesWithText("Nhập tay", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun aCsvValuationKeepsTheCapitalsOfItsSource() {
        val imported = fptDetail.current.copy(source = ValuationSource.CSV_IMPORT)
        show(AssetDetailUiState.Loaded(fptDetail.copy(current = imported)))
        text("1.000 cổ phiếu × 85.000\u00A0₫ · định giá 06/12/2026 · nhập từ CSV").assertIsDisplayed()
    }

    @Test
    fun aCsvTotalValueKeepsTheCapitalsOfItsSource() {
        val imported = deposit.current.copy(source = ValuationSource.CSV_IMPORT)
        show(AssetDetailUiState.Loaded(deposit.copy(current = imported)))
        text("Định giá 05/12/2026 · nhập từ CSV").assertIsDisplayed()
    }

    @Test
    fun aTotalValueAssetHasNoQuantityAndShowsADashForAMissingNote() {
        show(AssetDetailUiState.Loaded(deposit.copy(asset = deposit.asset.copy(note = null))))

        text("Định giá 05/12/2026 · nhập tay").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Số lượng").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Đơn vị").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Tổng giá vốn").fetchSemanticsNodes().size)
        text("Ghi chú").performScrollTo().assertIsDisplayed()
        text("—").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theInfoSectionHasEveryFieldAndThePlatformOpensItsScreen() {
        show(AssetDetailUiState.Loaded(fptDetail.copy(asset = fpt.copy(note = "Mua đợt 1"))))

        listOf(
            "Thông tin",
            "Nhóm",
            "Nền tảng",
            "Cách định giá",
            "Số lượng × giá",
            "Đơn vị",
            "Tiền tệ",
            "VND",
            "Ngày tạo",
            AssetFormat.dateOf(createdAt),
            "Ghi chú",
            "Mua đợt 1",
        ).forEach { text(it).performScrollTo().assertIsDisplayed() }

        text("Nền tảng").performScrollTo().performClick()

        assertEquals(listOf("tcbs"), openedPlatforms)
    }

    @Test
    fun aStoppedAssetShowsTheStoppedBanner() {
        show(AssetDetailUiState.Loaded(fptDetail.copy(asset = fpt.copy(status = AssetStatus.STOPPED, stoppedAt = 9L))))

        composeRule
            .onNodeWithText("Đã ngừng theo dõi. Không tính vào tổng tài sản, lịch sử vẫn được giữ.")
            .assertIsDisplayed()
    }

    @Test
    fun aTrackedAssetHasNoStoppedBanner() {
        show(AssetDetailUiState.Loaded(fptDetail))

        assertEquals(
            0,
            composeRule.onAllNodesWithText("Đã ngừng theo dõi.", substring = true).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun aStaleAssetShowsTheStaleBannerAboveTheUpdateButton() {
        show(AssetDetailUiState.Loaded(fptDetail.copy(staleDays = 38)))

        val body = "Giá trị đang hiển thị có thể khác giá thị trường. Cập nhật để số liệu đáng tin hơn."
        composeRule.onNode(hasText("Số liệu đã cũ 38 ngày") and hasText(body)).assertIsDisplayed()
        assertTrue(
            text("Số liệu đã cũ 38 ngày").fetchSemanticsNode().boundsInRoot.bottom <=
                text("Cập nhật giá").fetchSemanticsNode().boundsInRoot.top,
        )
    }

    @Test
    fun anAssetThatIsNotStaleHasNoStaleBanner() {
        show(AssetDetailUiState.Loaded(fptDetail))

        assertEquals(0, composeRule.onAllNodesWithText("Số liệu đã cũ", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun theMenuOffersEditForTheAsset() {
        show(AssetDetailUiState.Loaded(fptDetail))

        openMenu()
        composeRule.onNodeWithText("Sửa").performClick()

        assertEquals(listOf("fpt"), edited)
    }

    @Test
    fun aTrackedAssetWithHistoryCanBeStoppedButNotDeleted() {
        show(AssetDetailUiState.Loaded(fptDetail))

        openMenu()
        assertEquals(0, count("Xoá"))
        assertEquals(0, count("Mở lại theo dõi"))
        composeRule.onNodeWithText("Ngừng theo dõi").performClick()

        assertEquals(listOf("stop"), calls)
    }

    @Test
    fun anAssetWithATransactionCannotBeDeleted() {
        show(AssetDetailUiState.Loaded(singleValuation.copy(hasTransactions = true)))

        openMenu()

        assertEquals(0, count("Xoá"))
    }

    @Test
    fun anAssetWithItsFirstValuationAloneCanBeDeleted() {
        show(AssetDetailUiState.Loaded(singleValuation))

        openMenu()
        composeRule.onNodeWithText("Xoá").performClick()

        assertEquals(listOf("delete"), calls)
    }

    @Test
    fun aStoppedAssetReopensFromTheMenuOrTheBanner() {
        show(AssetDetailUiState.Loaded(fptDetail.copy(asset = fpt.copy(status = AssetStatus.STOPPED, stoppedAt = 9L))))

        composeRule.onNodeWithText("Mở lại").performClick()
        openMenu()
        assertEquals(0, count("Ngừng theo dõi"))
        composeRule.onNodeWithText("Mở lại theo dõi").performClick()

        assertEquals(listOf("reopen", "reopen"), calls)
    }

    @Test
    fun stoppingAQuantityAssetAsksAndMentionsWhatIsStillHeld() {
        show(AssetDetailUiState.Loaded(fptDetail), AssetDetailDialog.ConfirmStop)

        composeRule.onNodeWithText("Ngừng theo dõi «FPT»?").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Tài sản sẽ không còn tính vào tổng tài sản. Lịch sử định giá vẫn được giữ, có thể mở lại bất cứ lúc nào.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Bạn vẫn đang có 1.000 cổ phiếu.").assertIsDisplayed()
        composeRule
            .onNodeWithText("Nếu đã bán, hãy ghi giao dịch Bán trước để giá vốn và dòng tiền được tính đúng.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Huỷ").performClick()
        composeRule.onNodeWithText("Ngừng theo dõi").performClick()

        assertEquals(listOf("dismiss", "confirmStop"), calls)
    }

    @Test
    fun aTrackedAssetRecordsATransactionFromTheButtonOrTheMenu() {
        show(AssetDetailUiState.Loaded(fptDetail))

        composeRule.onNodeWithText("Ghi giao dịch").performClick()
        openMenu()
        composeRule.onAllNodesWithText("Ghi giao dịch")[1].performClick()

        assertEquals(listOf("record", "record"), calls)
    }

    @Test
    fun aStoppedAssetRecordsNoTransaction() {
        show(AssetDetailUiState.Loaded(fptDetail.copy(asset = fpt.copy(status = AssetStatus.STOPPED, stoppedAt = 9L))))

        openMenu()

        assertEquals(0, count("Ghi giao dịch"))
    }

    @Test
    fun aTransactionCanceledFromTheCardIsAnnounced() {
        show(AssetDetailUiState.Loaded(fptDetail), transactionCanceled = true)

        composeRule.onNodeWithText("Đã huỷ giao dịch").assertIsDisplayed()
    }

    @Test
    fun stoppingATotalValueAssetHasNoQuantityLine() {
        show(AssetDetailUiState.Loaded(singleValuation), AssetDetailDialog.ConfirmStop)

        composeRule.onNodeWithText("Ngừng theo dõi «Sổ tiết kiệm 12 tháng»?").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Bạn vẫn đang có", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun deletingAsksFirst() {
        show(AssetDetailUiState.Loaded(singleValuation), AssetDetailDialog.ConfirmDelete)

        composeRule.onNodeWithText("Xoá vĩnh viễn «Sổ tiết kiệm 12 tháng»?").assertIsDisplayed()
        composeRule.onNodeWithText("Xoá").performClick()

        assertEquals(listOf("confirmDelete"), calls)
    }

    @Test
    fun aReopenBlockedByAnArchivedPlatformIsExplained() {
        show(AssetDetailUiState.Loaded(fptDetail), AssetDetailDialog.PlatformArchived("TCBS"))

        composeRule
            .onNodeWithText("Nền tảng «TCBS» đang được lưu trữ. Hãy khôi phục nền tảng trước.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Đã hiểu").performClick()

        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun aReopenBlockedByATakenNameIsExplained() {
        show(AssetDetailUiState.Loaded(fptDetail), AssetDetailDialog.NameTaken)

        composeRule.onNodeWithText("Nền tảng này đã có tài sản đang theo dõi tên này").assertIsDisplayed()
    }

    @Test
    fun anUnknownAssetGoesBack() {
        var backs = 0
        val assets = InMemoryAssetRepository()
        val handle = SavedStateHandle(mapOf(AssetRoutes.ARG_ID to "gone"))
        val viewModel =
            AssetDetailViewModel(
                handle,
                ObserveAssetDetailUseCase(
                    assets,
                    InMemoryPlatformRepository(),
                    InMemoryAssetCategoryRepository(),
                    InMemoryTransactionRepository(assets),
                    fixedAssetClock,
                    testZone,
                ),
                ObserveHoldingProfitLossUseCase(
                    ObservePortfolioLedgerUseCase(
                        InMemoryAssetCategoryRepository(),
                        assets,
                        InMemoryTransactionRepository(assets),
                        InMemoryQuickUpdateRepository(assets),
                        testZone,
                        Dispatchers.Unconfined,
                    ),
                    fixedAssetClock,
                    testZone,
                    Dispatchers.Unconfined,
                ),
                StopTrackingAssetUseCase(assets, fixedAssetClock),
                ReopenAssetUseCase(
                    assets,
                    InMemoryPlatformRepository(),
                    InMemoryAssetCategoryRepository(),
                    fixedAssetClock,
                ),
                DeleteAssetUseCase(assets, InMemoryTransactionRepository(assets)),
            )
        val sheetViewModel =
            ValuationSheetViewModel(
                handle,
                ObserveAssetDetailUseCase(
                    assets,
                    InMemoryPlatformRepository(),
                    InMemoryAssetCategoryRepository(),
                    InMemoryTransactionRepository(assets),
                    fixedAssetClock,
                    testZone,
                ),
                AddValuationUseCase(assets, sequentialIds(), fixedAssetClock, testZone),
                UpdateValuationUseCase(assets, fixedAssetClock, testZone),
                DeleteValuationUseCase(assets),
                fixedAssetClock,
                testZone,
            )
        val transactionsViewModel =
            AssetTransactionsViewModel(
                handle,
                ObserveTransactionsUseCase(
                    InMemoryTransactionRepository(assets),
                    assets,
                    InMemoryPlatformRepository(),
                    InMemoryAssetCategoryRepository(),
                    fixedAssetClock,
                    testZone,
                    Dispatchers.Unconfined,
                ),
                CancelTransactionUseCase(assets, InMemoryTransactionRepository(assets), fixedAssetClock),
            )
        val allocationsViewModel =
            AssetAllocationsViewModel(
                handle,
                ObserveAssetAllocationsUseCase(
                    InMemoryGoalRepository(),
                    ObserveAssetsUseCase(
                        assets,
                        InMemoryPlatformRepository(),
                        InMemoryAssetCategoryRepository(),
                        fixedAssetClock,
                        testZone,
                    ),
                    Dispatchers.Unconfined,
                ),
                SetAssetAllocationsUseCase(InMemoryGoalRepository(), assets, fixedAssetClock),
            )

        composeRule.setContent {
            AmountsVisible {
                AssetDetailRoute(
                    onBack = { backs++ },
                    onOpenPlatform = {},
                    onEdit = {},
                    viewModel = viewModel,
                    sheetViewModel = sheetViewModel,
                    allocationsViewModel = allocationsViewModel,
                    transactionsViewModel = transactionsViewModel,
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) { backs == 1 }
    }

    @Test
    fun anAssetInACustomGroupShowsTheGroupNameInTheHeaderAndTheInfoSection() {
        show(
            AssetDetailUiState.Loaded(
                deposit.copy(
                    asset = deposit.asset.copy(categoryId = "c1"),
                    category = customCategory("c1", "Bảo hiểm"),
                ),
            ),
        )

        text("Bảo hiểm · Vietcombank").assertIsDisplayed()
        composeRule.onNodeWithText("Bảo hiểm").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aReopenBlockedByAnArchivedGroupIsExplained() {
        show(AssetDetailUiState.Loaded(fptDetail), AssetDetailDialog.CategoryArchived("Crypto"))

        composeRule.onNodeWithText("Nhóm «Crypto» đang được lưu trữ. Hãy khôi phục nhóm trước.").assertIsDisplayed()
        composeRule.onNodeWithText("Đã hiểu").performClick()

        assertEquals(listOf("dismiss"), calls)
    }
}
