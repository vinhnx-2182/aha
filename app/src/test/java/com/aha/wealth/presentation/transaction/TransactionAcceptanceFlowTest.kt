package com.aha.wealth.presentation.transaction

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.transaction.RecordTransactionUseCase
import com.aha.wealth.domain.transaction.TransactionInput
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.presentation.asset.AssetFormat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

/** F-013's Success Criteria end to end on [TransactionFlowSample]. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class TransactionAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var record: RecordTransactionUseCase

    @Inject lateinit var transactions: TransactionRepository

    @Before
    fun addTheSample() {
        hiltRule.inject()
        runBlocking { TransactionFlowSample.add(platforms, assets) }
    }

    private fun waitFor(text: String) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tab(label: String) =
        composeRule.onNode(
            hasText(label) and isSelectable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
        )

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    private fun search() = composeRule.onNodeWithContentDescription("Tìm tài sản")

    private fun openAsset(name: String) {
        tab("Tài sản").performClick()
        waitFor(name)
        composeRule.onNodeWithText(name).performClick()
        waitFor("Lịch sử định giá")
    }

    private fun recordFromTheDetail(type: String) {
        composeRule.onNode(hasText("Ghi giao dịch") and hasClickAction()).performScrollTo().performClick()
        waitFor(type)
        composeRule.onNodeWithText(type).performClick()
    }

    private fun buyFpt() =
        runBlocking {
            record(
                "fpt",
                TransactionInput(
                    TransactionType.BUY,
                    LocalDate.now(),
                    quantity = "100",
                    unitPrice = "90000",
                    fee = "13500",
                ),
            )
        }

    private fun current(assetId: String) = runBlocking { assets.observeById(assetId).first()!! }

    @Test
    fun fromTheOverviewTheAssetIsChosenFirstAndCanBeChangedKeepingTheType() {
        waitFor("Tổng tài sản")
        composeRule.onNodeWithContentDescription("Thêm mới").performClick()
        composeRule.onNodeWithText("Ghi giao dịch").performClick()

        waitFor("Ghi giao dịch · Bước 1/3")
        composeRule.onNode(hasText("FPT") and hasText("1.000 cổ phiếu")).assertExists()
        composeRule.onNode(hasText("Tài khoản Vietcombank") and hasText("Số dư")).assertExists()
        search().performTextInput("quy mo")
        composeRule.onNodeWithText("Quỹ mở B").assertExists()
        composeRule.onNodeWithText("FPT").assertDoesNotExist()
        search().performTextReplacement("zzz")
        composeRule.onNodeWithText("Không tìm thấy tài sản phù hợp.").assertExists()
        search().performTextReplacement("")

        composeRule.onNodeWithText("FPT").performClick()
        waitFor("Ghi giao dịch · Bước 2/3")
        listOf("Mua", "Bán", "Nhận lãi", "Nhận cổ tức", "Phí", "Khác").forEach {
            composeRule.onNodeWithText(it).assertExists()
        }
        composeRule.onNodeWithText("Bán").performClick()
        composeRule.onNodeWithText("Đổi").performClick()
        waitFor("Ghi giao dịch · Bước 1/3")
        composeRule.onNodeWithText("FPT").performClick()

        waitFor("Ghi giao dịch · Bước 2/3")
        composeRule.onNode(hasText("Bán") and isSelected()).assertExists()
    }

    @Test
    fun fromTheAssetDetailTheFlowStartsAtTheDetailsWithoutChange() {
        openAsset("FPT")
        composeRule.onNode(hasText("Ghi giao dịch") and hasClickAction()).performScrollTo().performClick()

        waitFor("1.000 cổ phiếu · 85.000.000\u00A0₫")
        composeRule.onNodeWithText("Ghi giao dịch · Bước 2/3").assertExists()
        composeRule.onNodeWithText("Đổi").assertDoesNotExist()
        composeRule.onNodeWithText("Ghi giao dịch · Bước 1/3").assertDoesNotExist()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun recordTheDepositOfTenMillion() {
        field("Số tiền").performTextInput("10000000")
        composeRule.onNodeWithText("Xem trước tác động").performClick()
        waitFor("Ghi giao dịch · Bước 3/3")
        composeRule.onNodeWithText("Cập nhật giá trị thành 60.000.000\u00A0₫").assertExists()
        composeRule.onNodeWithText("Giá vốn: 45.000.000\u00A0₫ → 55.000.000\u00A0₫").assertExists()
        composeRule.onNodeWithText("Ghi giao dịch").performClick()
        waitFor("Đã ghi giao dịch")
    }

    @Test
    fun anotherTransactionFromTheAssetStartsOnItsDetailsAndBackReturnsToTheAsset() {
        openAsset("Quỹ mở B")
        recordFromTheDetail("Nạp tiền")
        recordTheDepositOfTenMillion()

        composeRule.onNodeWithText("Ghi giao dịch khác").performClick()
        waitFor("Số dư 50.000.000\u00A0₫")
        composeRule.onNodeWithText("Ghi giao dịch · Bước 2/3").assertExists()
        composeRule.onNodeWithText("Đổi").assertDoesNotExist()
        pressBack()

        waitFor("Lịch sử định giá")
        pressBack()
        waitFor("Quỹ mở B")
        composeRule.onNodeWithText("Lịch sử định giá").assertDoesNotExist()
    }

    @Test
    fun fromTheOverviewAnotherTransactionStartsByChoosingAndBackReturnsToTheOverview() {
        waitFor("Tổng tài sản")
        composeRule.onNodeWithContentDescription("Thêm mới").performClick()
        composeRule.onNodeWithText("Ghi giao dịch").performClick()
        waitFor("Ghi giao dịch · Bước 1/3")
        composeRule.onNodeWithText("Quỹ mở B").performClick()
        waitFor("Ghi giao dịch · Bước 2/3")
        composeRule.onNodeWithText("Nạp tiền").performClick()
        recordTheDepositOfTenMillion()

        composeRule.onNodeWithText("Về Tổng quan").assertExists()
        composeRule.onNodeWithText("Ghi giao dịch khác").performClick()
        waitFor("Ghi giao dịch · Bước 1/3")
        pressBack()

        waitFor("Tổng tài sản")
        composeRule.onNodeWithText("Đã ghi giao dịch").assertDoesNotExist()
    }

    @Test
    fun buyingFptFromItsDetailAndTakingTheSuggestionUpdatesTheQuantityAndCost() {
        openAsset("FPT")
        recordFromTheDetail("Mua")
        field("Số lượng (cổ phiếu)").performTextInput("100")
        field("Giá 1 cổ phiếu").performTextInput("90000")
        field("Phí và thuế").performTextInput("13500")
        waitFor("Giá vốn: 80.000.000\u00A0₫ → 89.013.500\u00A0₫")
        composeRule.onNodeWithText("Xem trước tác động").performClick()

        waitFor("Ghi giao dịch · Bước 3/3")
        val suggestion = composeRule.onNode(hasText("Cập nhật số lượng thành 1.100 cổ phiếu") and isToggleable())
        suggestion.assertIsOff()
        suggestion.performClick()
        composeRule.onNodeWithText("Ghi giao dịch").performClick()

        waitFor("Đã ghi giao dịch")
        composeRule
            .onNodeWithText(
                "Đã lưu giá trị 99.000.000\u00A0₫ ngày ${AssetFormat.date(LocalDate.now())}",
            ).assertExists()
        composeRule.onNodeWithText("Về chi tiết tài sản").performClick()
        waitFor("99.000.000\u00A0₫")
        waitFor("89.013.500\u00A0₫")
        assertEquals(BigDecimal("1100"), current("fpt").current.quantity)
    }

    @Test
    fun leavingTheSuggestionOffRecordsOnlyTheTransaction() {
        openAsset("FPT")
        recordFromTheDetail("Mua")
        field("Số lượng (cổ phiếu)").performTextInput("100")
        field("Giá 1 cổ phiếu").performTextInput("90000")
        field("Phí và thuế").performTextInput("13500")
        composeRule.onNodeWithText("Xem trước tác động").performClick()
        waitFor("Ghi giao dịch · Bước 3/3")
        composeRule.onNodeWithText("Ghi giao dịch").performClick()

        waitFor("Đã ghi giao dịch")
        composeRule.onNodeWithText("Đã lưu giá trị", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Về chi tiết tài sản").performClick()
        waitFor("Lịch sử định giá")
        val fpt = current("fpt")
        assertEquals(BigDecimal("85000000"), fpt.current.value)
        assertEquals(BigDecimal("89013500"), fpt.asset.costBasis)
    }

    @Test
    fun editingTheBuyFromTheHistorySavesAndClosesWithoutAPreview() {
        buyFpt()
        tab("Lịch sử").performClick()
        waitFor("Mua · FPT")
        composeRule.onNodeWithText("Mua · FPT").performClick()
        waitFor("Phân loại")
        composeRule.onNodeWithText("Sửa").performClick()

        waitFor("Ghi chú (tuỳ chọn)")
        field("Ghi chú (tuỳ chọn)").performTextInput("Mua theo kế hoạch")
        composeRule.onNodeWithText("Lưu giao dịch").performClick()

        waitFor("Mua · FPT")
        composeRule.onNodeWithText("Sửa giao dịch").assertDoesNotExist()
        composeRule.onNodeWithText("Xem trước tác động").assertDoesNotExist()
        assertEquals("Mua theo kế hoạch", runBlocking { transactions.observeAll().first() }.single().note)
    }

    @Test
    fun cancelingTheBuyInTheHistoryGivesTheCostBackAndKeepsTheValue() {
        buyFpt()
        tab("Lịch sử").performClick()
        waitFor("Mua · FPT")
        composeRule.onNodeWithText("Mua · FPT").performClick()
        waitFor("Phân loại")
        composeRule.onNodeWithText("Huỷ giao dịch").performClick()
        waitFor("Huỷ giao dịch này?")
        // The sheet is a dialog window too; the confirmation sits on top of it.
        composeRule.onAllNodes(hasText("Huỷ giao dịch") and hasClickAction()).onLast().performClick()

        waitFor("Đã huỷ giao dịch")
        waitFor("Đã huỷ")
        val fpt = current("fpt")
        assertEquals(BigDecimal("80000000"), fpt.asset.costBasis)
        assertEquals(BigDecimal("85000000"), fpt.current.value)
    }

    @Test
    fun aTransferFromCashIntoTheFundCountsAsADepositAndMovesNoValue() {
        openAsset("Tài khoản Vietcombank")
        recordFromTheDetail("Chuyển nội bộ")
        field("Số tiền").performTextInput("20000000")
        composeRule.onNode(hasText("Chuyển đến") and hasClickAction()).performClick()
        waitFor("Quỹ mở B")
        composeRule.onNodeWithText("Quỹ mở B").performClick()
        waitFor("Tính là nạp vào phần đầu tư.")
        composeRule.onNodeWithText("Xem trước tác động").performClick()

        waitFor("Ghi giao dịch · Bước 3/3")
        composeRule.onNodeWithText("Chuyển nội bộ · Tài khoản Vietcombank → Quỹ mở B").assertExists()
        composeRule.onNodeWithText("Tính là nạp vào phần đầu tư.").assertExists()
        pressBack()
        waitFor("Ghi giao dịch · Bước 2/3")
        field("Số tiền").assert(hasText("20.000.000"))
        composeRule.onNodeWithText("Quỹ mở B").assertExists()
        composeRule.onNodeWithText("Xem trước tác động").performClick()
        waitFor("Ghi giao dịch · Bước 3/3")
        composeRule.onNodeWithText("Ghi giao dịch").performClick()
        waitFor("Đã ghi giao dịch")
        composeRule.onNodeWithText("Về chi tiết tài sản").performClick()
        waitFor("Lịch sử định giá")
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        tab("Lịch sử").performClick()
        waitFor("Chuyển nội bộ · Tài khoản Vietcombank → Quỹ mở B")
        composeRule.onNodeWithText("+20.000.000 ₫").assertExists()
        assertEquals(BigDecimal("30000000"), current("vcb-cash").current.value)
        assertEquals(BigDecimal("50000000"), current("fund-b").current.value)
    }

    @Test
    fun aRiseOfTheFundInAQuickUpdateIsRecordedAsADeposit() {
        tab("Tài sản").performClick()
        waitFor("FPT")
        composeRule.onNode(hasText("Cập nhật nhanh") and hasClickAction()).performClick()
        waitFor("Quỹ mở B")
        field("Giá trị hiện tại").performTextReplacement("70000000")
        composeRule.onNode(hasText("Lưu", substring = true) and hasClickAction()).performClick()

        waitFor("Có tiền vào hoặc ra không?")
        composeRule.onNodeWithText("50.000.000 ₫ → 70.000.000 ₫ (+40,0%)").assertExists()
        composeRule.onNodeWithText("Ghi nạp 20.000.000 ₫").performScrollTo().performClick()
        waitFor("✓ Đã ghi nạp 20.000.000 ₫")
        composeRule.onNodeWithText("Xong").performScrollTo().performClick()

        tab("Lịch sử").performClick()
        waitFor("Nạp tiền · Quỹ mở B")
        composeRule.onNode(hasText("Từ cập nhật nhanh", substring = true)).assertExists()
    }

    @Test
    fun fptWithATransactionOffersNoDelete() {
        buyFpt()
        openAsset("FPT")

        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        waitFor("Ngừng theo dõi")
        composeRule.onNodeWithText("Xoá").assertDoesNotExist()
    }
}
