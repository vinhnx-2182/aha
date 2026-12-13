# Implementation Plan: F-102 — "Bạn bỏ thêm" và "Đầu tư kiếm được" (gồm F-104 chọn kỳ)

**Trạng thái:** Đã duyệt 2026-12-11; chủ sản phẩm chọn theo đề xuất ở mọi Open Question.

Spec: [`docs/specs/f-102-gain-split/spec.md`](../../specs/f-102-gain-split/spec.md) (rev 1, đã duyệt 2026-12-11) · Spec liên quan: [`f-101`](../../specs/f-101-portfolio-scope/spec.md) (PS1–PS10, bộ mẫu A), [`f-105`](../../specs/f-105-data-status/spec.md), [`f-007`](../../specs/f-007-dashboard/spec.md) (S0), [`f-013`](../../specs/f-013-transactions/spec.md) (sheet chi tiết giao dịch), [`f-014`](../../specs/f-014-reports/spec.md) (H-S2) · Plan trước: [`f-101`](../f-101-portfolio-scope/plan.md) · Thứ tự Phase 2.0: [`phase-2-0`](../phase-2-0/plan.md)

## Overview

Chức năng chính của Phase 2.0:
- **S-201:** thẻ "Phần đầu tư" trên Tổng quan, kỳ "Lần trước".
- **S-202:** khối "Kỳ" và thẻ "Đầu tư kiếm được" ở Lịch sử › Báo cáo.
- **S-203:** màn "Cách tính" tra lại từng số.
- **S-204:** sheet chọn kỳ tuỳ chọn.

Không đổi database. Mọi số đi qua `domain/portfolio` (F-101). Kết quả là một đối tượng `GainResult` (GS3) mà ba màn cùng đọc; F-105, F-107, F-110 đọc cùng kỳ và cùng ledger.

Thứ tự làm:
1. Kỳ (PD1–PD6) và phép tính kiếm được (GS1–GS5), song song được.
2. S-202: khối Kỳ, thẻ kiếm được, sheet tuỳ chọn.
3. S-201 trên Tổng quan, mở thẳng S-202.
4. S-203 Cách tính.
5. Nghiệm thu, đo hiệu năng và kiểm trên máy.

## Hiện trạng repo (đã kiểm 2026-12-11 trên `upstream/main` 35546cf, cộng phần F-101 plan sẽ thêm)

**Từ F-101 (plan):** `ObservePortfolioLedgerUseCase`, `PortfolioLedger.updateDays`, `PortfolioValue.on(ledger, day)` (kèm danh sách tài sản và mốc dùng), `PortfolioFlows.between(ledger, s, e)` (dòng kèm `FlowSource`), `PortfolioFixtureA`.

**Báo cáo (H-S2)**
- `ReportsSection` (`presentation/history/report/ReportsSection.kt`, 72 dòng): `LazyColumn` gồm dòng lưu ý, `CashFlowCard`, `CostValueCard`.
- `ReportsViewModel` (43 dòng) giữ `ReportPeriod` (6 / 12 tháng của F-014) trong `MutableStateFlow`, chưa có `SavedStateHandle`.
- `ReportsActions(onPeriodChange, onOpenAsset)`; `ReportsRoute(onOpenAsset)` gọi từ `HistoryRoute`.
- `HistoryViewModel.section` lưu ở `SavedStateHandle` (khoá `historySection`); `HistorySection` khai báo trong `HistoryTab.kt`.

**Điều hướng**
- `AhaNavHost.kt:35`: `historyAssetId` (`rememberSaveable`) truyền từ S7 sang tab Lịch sử qua `historyGraph(showAssetId, onAssetShown)` (`TransactionNavigation.kt:55`). Đây là mẫu để S-201 mở thẳng "Báo cáo".
- Mở S7: `navController.navigate(AssetRoutes.detail(id))`.

**Sheet chi tiết giao dịch**
- `TransactionDetailSheet(row: TransactionRow, onEdit, onCancel, onDismiss)` (`presentation/history/TransactionDetailSheet.kt:42`). `TransactionRow` dựng bởi `TransactionRowLookup` (`internal`, `domain/transaction`).

**Tổng quan (S0)**
- `DashboardContent` (52 dòng): `TotalCard`, `StaleSummaryBanner`, `WealthHistoryCard`, `AllocationCard`. Thẻ mới chen giữa `TotalCard` và `AllocationCard` (spec: giữa "Tổng tài sản" và "Phân bổ").

**Thành phần có sẵn**
- `rememberSignedMoney()` (`SignedMoney.kt`): "+x", "−x", 0 thì "0 ₫"; ẩn số tiền thì "•••".
- `AhaChoiceChip` và `AhaSegmentedSwitch` chỉ có ở working tree của checkout chính (việc pill controls chưa commit), **chưa có trên `main`**. Chip chọn kỳ dùng `FilterChip` của Material 3 nếu hai thành phần này chưa merge.
- `DatePickerDialog` đã dùng ở F-005 / F-013 (ngày giao dịch).

## Architecture Decisions

- **`domain/analytics`** (tên theo spec): `AnalysisPeriod`, `PeriodChoice`, `PeriodResolver` (PD), `GainResult`, `GainBreakdown` (GS), `ObserveGainUseCase`.
  - `PeriodChoice` = `LastUpdate`, `Months(3)`, `Months(6)`, `YearToDate`, `Months(12)`, `All`, `Custom(from, to)`.
  - `PeriodResolver.resolve(updateDays, choice, today)` trả `AnalysisPeriod(start, end, choice, truncated, updateCount)` hoặc `PeriodGap` (chưa có ngày cập nhật; s = e; PD-E1; PD-E2).
- **`GainResult` là sealed:** `Available(period, start: PortfolioValueOn, end: PortfolioValueOn, flows, deposits, withdrawals, net, change, gain)` và `Unavailable(period?, gap)`. F-105 thêm `dataStatus` vào cả hai nhánh ở plan của nó.
- **`ObserveGainUseCase(choice: Flow<PeriodChoice>)`** `combine` ledger với kỳ, tính trên `@DefaultDispatcher`. Ngày hôm nay đọc ở mỗi lần phát (như `ObserveCashFlowReportUseCase`).
- **Kỳ ở `ReportsViewModel`, lưu bằng `SavedStateHandle`** (khoá `analysisPeriod`; `Custom` lưu hai epoch day). `ReportsViewModel` nhận `SavedStateHandle` và `ObserveGainUseCase`; bộ kỳ 6 / 12 tháng của F-014 giữ riêng.
- **S-201 → S-202:** `AhaNavHost` thêm cờ `historyShowsReports` (`rememberSaveable`), cùng mẫu `historyAssetId`. `HistoryRoute` nhận `showReports` và `onReportsShown`: đặt `section = REPORTS` và gọi `ReportsViewModel.resetToLastUpdate()` (PD7).
- **S-203 là route `analytics/calculation/{start}/{end}`** (epoch day), ẩn thanh điều hướng dưới. `CalculationViewModel` đọc s, e từ `SavedStateHandle` rồi gọi `ObserveGainUseCase` với `Custom(s, e)` đã giải sẵn (mốc đúng ngày nên cho lại cùng kỳ).
- **Chạm khoản giao dịch ở S-203 mở `TransactionDetailSheet`:** thêm `ObserveTransactionRowUseCase(id): Flow<TransactionRow?>` trong `domain/transaction` dùng `TransactionRowLookup`, để không phải mở `internal`.
- **Thứ tự thẻ S-202** (spec): mỗi thẻ là một `item` có `key`; thẻ của chức năng chưa có thì không thêm item. Plan này đặt: kỳ, kiếm được, (chỗ trống cho 2–4), giá vốn F-014, dòng tiền F-014.
- **Hiệu năng (GS6):** không cache. Test JVM dựng ledger 100 tài sản / 120 ngày / 5.000 giao dịch, kỳ "Toàn bộ" < 500 ms. Đo thật trên máy ở T9.
- **Mỗi file code dưới 200 dòng.**

## Dependencies

Phụ thuộc ngoài: F-101 T2 (ledger) cho T1; F-101 T5 (PS8) cho T2.

| Wave | Task | Blocked by | Parallel with |
|------|------|------------|---------------|
| 0 | T1 Kỳ (PD1–PD6) | - | T2 |
| 0 | T2 Kiếm được (GS1–GS5) | - | T1 |
| 1 | T3 Khối "Kỳ" ở S-202 | T1 | T6, T7 |
| 1 | T6 Thẻ S-201 và mở thẳng S-202 | T2 | T3, T7 |
| 1 | T7 S-203: công thức và giá trị danh mục | T2 | T3, T6 |
| 2 | T4 Thẻ "Đầu tư kiếm được" ở S-202 | T2, T3 | T5, T8 |
| 2 | T8 S-203: nạp vào, rút ra | T7 | T4 |
| 3 | T5 S-204 chọn kỳ tuỳ chọn | T3, T4 | - (chung `ReportsViewModel.kt` với T4) |
| 4 | T9 Nghiệm thu, hiệu năng, kiểm trên máy | all | - |

Critical path: T1 → T3 → T4 → T5 → T9

## Task List

### Phase 1: Domain

#### Task 1: Kỳ (PD1–PD6)

**Description:**
- `domain/analytics/PeriodChoice.kt`, `AnalysisPeriod.kt`, `PeriodResolver.kt` (mới) như Architecture Decisions.
- PD2: mốc của x = ngày cập nhật gần nhất ≤ x; x < Q0 thì Q0 và `truncated = true`.
- PD3 từng kỳ; "Từ đầu năm" lấy mốc của 01/01 năm của L; `minusMonths` cho 3 / 6 / 12 tháng.
- PD5 kiểm "Từ ngày" ≤ "Đến ngày" ≤ hôm nay; trả lỗi E1 / E2.

**Acceptance criteria:**
- [x] Bộ A (hôm nay 15/12/2026): "Lần trước" = 10/11 → 10/12, 2 lần cập nhật; "Toàn bộ" = 10/10 → 10/12, 3 lần; "3 tháng", "Từ đầu năm", "1 năm" = 10/10 → 10/12, `truncated`.
- [x] Tuỳ chọn 15/11 → 05/12: lỗi E2 (10/11/2026); 01/10 → 05/12: 10/10 → 10/11 · 2 lần cập nhật. "Đến ngày" < Q0: lỗi E1.
- [x] Biên: hai lượt cùng ngày là một ngày; "1 năm" qua năm nhuận; 31/03 lùi 1 tháng; chưa có ngày cập nhật; một ngày cập nhật (s = e).

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.analytics.*"`; cổng đầy đủ.

**Blocked by:** None trong plan này (cần F-101 T2).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/analytics/PeriodChoice.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/AnalysisPeriod.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/PeriodResolver.kt` (mới)
- `app/src/test/java/com/aha/wealth/domain/analytics/PeriodResolverTest.kt` (mới)

**Estimated scope:** S.

#### Task 2: Kiếm được (GS1–GS5)

**Description:**
- `domain/analytics/GainResult.kt`, `GainBreakdown.kt` (mới): `GainBreakdown.of(ledger, period)` theo GS1; `Unavailable` theo GS2 a, b, c.
- `domain/analytics/ObserveGainUseCase.kt` (mới): `combine(ledger, choice)` → `PeriodResolver` → `GainBreakdown`; `flowOn(@DefaultDispatcher)`.
- Test bảo vệ hiệu năng: ledger quy mô GS6, kỳ "Toàn bộ" < 500 ms trên JVM.

**Acceptance criteria:**
- [x] Bộ A: ba dòng của bảng Success Criteria (Lần trước +5.500.000; Toàn bộ +8.900.000; Tuỳ chọn 01/10 → 30/11 +3.400.000) với đủ đầu kỳ, cuối kỳ, nạp, rút, bỏ thêm, thay đổi. Phép tính tay ghi trong test.
- [x] GS2 a, b, c đều `Unavailable` với lý do riêng, không có số.
- [x] Huỷ giao dịch nạp 15/11 của Quỹ C trong repository → `Flow` phát "bỏ thêm" +8.000.000, kiếm được +10.500.000. Đổi công tắc nhóm → phát lại.
- [x] Test hiệu năng xanh; độ phủ `domain/analytics` ≥ 90% / 80%.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.analytics.*"`; Kover; cổng đầy đủ.

**Blocked by:** None trong plan này (cần F-101 T5).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/analytics/GainResult.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/GainBreakdown.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/ObserveGainUseCase.kt` (mới)
- Test: `GainBreakdownTest.kt`, `ObserveGainUseCaseTest.kt`, `GainPerformanceTest.kt` (mới)

**Estimated scope:** M.

### Checkpoint: Domain
- [x] Cổng xanh; số của bộ A khớp spec; test hiệu năng xanh.

### Phase 2: Báo cáo (S-202, S-204)

#### Task 3: Khối "Kỳ" ở S-202

**Description:**
- `ReportsViewModel` nhận `SavedStateHandle` và `ObserveGainUseCase`; `analysisPeriod` (mặc định `LastUpdate`), `onAnalysisPeriodChange`, `resetToLastUpdate()`. Sửa chỗ tạo ViewModel trong test.
- `PeriodSelector.kt` (mới): chip cuộn ngang "Lần trước" · "3 tháng" · "6 tháng" · "Từ đầu năm" · "1 năm" · "Toàn bộ"; nút chữ "Tuỳ chọn" có biểu tượng lịch (chọn khi kỳ `Custom`, không chip nào chọn); dòng "Từ lần cập nhật dd/MM/yyyy đến dd/MM/yyyy · {n} lần cập nhật"; dòng kỳ bị cắt "Dữ liệu chỉ có từ dd/MM/yyyy (lần cập nhật nhanh đầu tiên)."
- `ReportsSection` đặt khối Kỳ ở đầu, dùng `key` cho từng item.

**Acceptance criteria:**
- [x] ViewModel: đổi kỳ đổi kết quả; kỳ giữ qua `SavedStateHandle` (tạo lại với cùng handle).
- [x] UI bộ A: "Lần trước" chọn sẵn, dòng "… 10/11/2026 đến 10/12/2026 · 2 lần cập nhật"; "1 năm" có dòng kỳ bị cắt.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.history.report.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsViewModel.kt`
- `app/src/main/java/com/aha/wealth/presentation/history/report/PeriodSelector.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsSection.kt`
- `app/src/main/res/values/strings.xml`
- Test: `ReportsViewModelTest.kt`, `PeriodSelectorTest.kt` (mới)

**Estimated scope:** M.

#### Task 4: Thẻ "Đầu tư kiếm được" ở S-202

**Description:**
- `GainCard.kt` (mới):
  - Có số: số kiếm được kiểu `AmountHero` (GS4: dấu, ▲ / ▼, `gain` / `loss`, 0 thì `onSurfaceVariant`); dòng "Đã trừ tiền bạn tự bỏ thêm. Không phải %."; bảng bốn dòng ("Giá trị cuối kỳ (dd/MM/yyyy)", "− Giá trị đầu kỳ (…)", "− Bạn bỏ thêm (nạp ròng)" với dòng con "Nạp vào {x} · Rút ra {y}", "= Kiếm được" đậm); nút chữ "Xem cách tính" →.
  - Chưa tính được: "Chưa tính được" + câu GS2 a / b / c.
- `ReportsActions` thêm `onOpenCalculation(start, end)`; `ReportsRoute` / `HistoryRoute` / `historyGraph` truyền tới route S-203 (route khai báo ở T7; T4 chỉ cần hằng route).

**Acceptance criteria:**
- [x] UI bộ A "Lần trước": bốn dòng với "407.500.000 ₫", "389.000.000 ₫", "+13.000.000 ₫" · "Nạp vào 63.000.000 ₫ · Rút ra 50.000.000 ₫", "+5.500.000 ₫".
- [x] Ba lý do chưa tính được; không có số nào.
- [x] Ẩn số tiền: `assertNoAmountShown()`, ngày vẫn hiện. Chạm "Xem cách tính" gọi `onOpenCalculation(10/11, 10/12)`.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.history.*"`; cổng đầy đủ.

**Blocked by:** T2, T3.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/history/report/GainCard.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsSection.kt`
- `app/src/main/java/com/aha/wealth/presentation/history/HistoryRoute.kt`
- `app/src/main/res/values/strings.xml`
- Test: `GainCardTest.kt` (mới)

**Estimated scope:** M.

#### Task 5: S-204 chọn kỳ tuỳ chọn

**Description:**
- `CustomPeriodSheet.kt` (mới): `ModalBottomSheet` "Chọn kỳ"; hai ô "Từ ngày" / "Đến ngày" mang s, e của kỳ đang chọn; `DatePickerDialog` chặn "Đến ngày" sau hôm nay và "Từ ngày" sau "Đến ngày".
- Xem trước khi hợp lệ: "Sẽ tính theo lần cập nhật nhanh", "dd/MM/yyyy → dd/MM/yyyy · {n} lần cập nhật", câu "Mỗi đầu mút…", và "Dữ liệu chỉ có từ …" khi bị cắt.
- Lỗi E1 / E2 có biểu tượng, `liveRegion` (`role=alert`), tắt "Áp dụng".
- `ReportsViewModel.previewCustom(from, to)` dùng `PeriodResolver` trên ngày cập nhật hiện có.

**Acceptance criteria:**
- [x] 15/11 → 05/12: "Hai ngày này rơi vào cùng một lần cập nhật (10/11/2026)…", "Áp dụng" tắt. Đổi "Từ ngày" 01/10 → xem trước "10/10/2026 → 10/11/2026 · 2 lần cập nhật"; "Áp dụng" → kỳ `Custom`, nút "Tuỳ chọn" ở trạng thái chọn.
- [x] "Huỷ" không đổi kỳ.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.history.report.*"`; cổng đầy đủ.

**Blocked by:** T3, T4 (chung `ReportsViewModel.kt`).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/history/report/CustomPeriodSheet.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsViewModel.kt`
- `app/src/main/java/com/aha/wealth/presentation/history/report/PeriodSelector.kt`
- `app/src/main/res/values/strings.xml`
- Test: `CustomPeriodSheetTest.kt` (mới), `ReportsViewModelTest.kt`

**Estimated scope:** M.

### Checkpoint: Báo cáo
- [x] Cổng xanh; S-202 đủ khối Kỳ, thẻ kiếm được, sheet tuỳ chọn.

### Phase 3: Tổng quan (S-201)

#### Task 6: Thẻ "Phần đầu tư" và mở thẳng S-202

**Description:**
- `DashboardViewModel` gộp `ObserveGainUseCase(flowOf(LastUpdate))` và cờ "có tài sản `TRACKED` thuộc danh mục" (từ ledger).
- `InvestmentCard.kt` (mới): cả thẻ là một vùng chạm; "Phần đầu tư", dòng phụ "Từ lần cập nhật dd/MM đến dd/MM/yyyy", mũi tên; "Đầu tư kiếm được" (`AmountLarge`, GS4); "Thay đổi phần đầu tư {±x}", "Bạn bỏ thêm {±y}"; chưa tính được (GS2 a, b) thì "Chưa tính được" / "Cần ít nhất 2 lần cập nhật nhanh…", ẩn dòng phụ ngày. Mô tả cho trình đọc màn hình theo spec.
- `DashboardContent` đặt thẻ ngay dưới `TotalCard` và banner số liệu cũ, trên `WealthHistoryCard` (đã chốt, xem Open Questions); ẩn khi không có tài sản danh mục.
- Điều hướng: `AhaNavHost` thêm `historyShowsReports`; `HistoryRoute(showReports, onReportsShown)` chuyển sang "Báo cáo" và đặt kỳ "Lần trước".

**Acceptance criteria:**
- [x] UI bộ A: "Phần đầu tư" · "Từ lần cập nhật 10/11 đến 10/12/2026", "Đầu tư kiếm được ▲ +5.500.000 ₫", "Thay đổi phần đầu tư +18.500.000 ₫", "Bạn bỏ thêm +13.000.000 ₫".
- [x] Một lượt cập nhật: "Chưa tính được" + câu. Không có tài sản danh mục: không có thẻ. Ẩn số tiền: "Đầu tư kiếm được •••", ngày vẫn hiện.
- [x] Chạm thẻ gọi `onOpenInvestment`; luồng đầy đủ kiểm ở T9.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.dashboard.*" --tests "com.aha.wealth.presentation.history.*"`; cổng đầy đủ.

**Blocked by:** T2.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/dashboard/InvestmentCard.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/dashboard/DashboardContent.kt`, `DashboardViewModel.kt`, `DashboardRoute.kt`
- `app/src/main/java/com/aha/wealth/core/navigation/AhaNavHost.kt`, `TransactionNavigation.kt`
- `app/src/main/java/com/aha/wealth/presentation/history/HistoryRoute.kt`
- Test: `InvestmentCardTest.kt` (mới), `DashboardViewModelTest.kt`

**Estimated scope:** L (7 file) — nếu khó giữ trong một phiên, tách phần điều hướng ra task riêng.

### Phase 4: Cách tính (S-203)

#### Task 7: S-203 — công thức và giá trị danh mục

**Description:**
- Route `analytics/calculation/{start}/{end}` (`core/navigation/AnalyticsRoutes.kt`, mới), màn toàn trang, ẩn thanh điều hướng dưới.
- `CalculationViewModel` (mới) đọc s, e từ `SavedStateHandle`.
- `CalculationScreen.kt` (mới): thanh trên "Cách tính"; dòng kỳ; thẻ công thức "Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm" và "{cuối} − {đầu} − {nạp ròng} = {kiếm được}" (nạp ròng âm viết "− (−{|x|})"); thẻ "Giá trị danh mục" hai dòng "Đầu kỳ · dd/MM/yyyy" / "Cuối kỳ · dd/MM/yyyy" với "{n} tài sản…", chạm mở / thu danh sách tài sản (tên, "Mốc dd/MM/yyyy", giá trị; giá trị giảm dần rồi tên).
- Chưa tính được: chỉ hiện lý do như S-202.

**Acceptance criteria:**
- [x] Bộ A "Lần trước": "407.500.000 − 389.000.000 − 13.000.000 = +5.500.000 ₫"; đầu kỳ "6 tài sản", cuối kỳ "6 tài sản"; mở cuối kỳ thấy Sổ A 210.000.000 đứng đầu.
- [x] Nạp ròng âm viết đúng "− (−…)"; ẩn số tiền không lộ số.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.analytics.*"`; cổng đầy đủ.

**Blocked by:** T2.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/core/navigation/AnalyticsRoutes.kt` (mới), `AhaNavHost.kt`
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/CalculationViewModel.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/CalculationScreen.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/PortfolioValueSection.kt` (mới)
- `app/src/main/res/values/strings.xml`
- Test: `CalculationScreenTest.kt`, `CalculationViewModelTest.kt` (mới)

**Estimated scope:** M.

#### Task 8: S-203 — "Nạp vào", "Rút ra" và chạm từng khoản

**Description:**
- `FlowSection.kt` (mới): thẻ "Nạp vào" / "Rút ra", tổng ở đầu, từng khoản (ngày tăng dần, rồi tên). Nhãn theo `FlowSource` và loại giao dịch: "Nạp" · "Mua bằng tiền mới" · "Chuyển từ {nguồn}" · "Tài sản mới"; "Rút" · "Bán, rút tiền ra ngoài" · "Chuyển sang {đích}" · "Ngừng theo dõi". Dòng phụ theo spec, kể cả "giá trị ban đầu {v}, trừ {a} đã ghi". Danh sách trống có câu riêng. Dòng triệt tiêu khi có cả tài sản mới và ngừng.
- `domain/transaction/ObserveTransactionRowUseCase.kt` (mới): một `TransactionRow` theo id.
- Chạm khoản giao dịch → `TransactionDetailSheet` (sửa / huỷ đi như H-S1); chạm tài sản mới / ngừng → S7.

**Acceptance criteria:**
- [x] Bộ A "Lần trước": "Nạp vào +63.000.000 ₫" gồm "Quỹ mở C · Nạp" (15/11), "Sổ tiết kiệm D · Tài sản mới" (01/12), "Sổ tiết kiệm A · Nạp" (10/12); "Rút ra −50.000.000 ₫" gồm "Sổ tiết kiệm B · Ngừng theo dõi" (01/12) và dòng triệt tiêu.
- [x] Kỳ (10/10, 10/11]: "Không có khoản nạp nào trong kỳ.", "Không có khoản rút nào trong kỳ."
- [x] Chạm "Quỹ mở C · Nạp" mở sheet chi tiết; chạm "Sổ tiết kiệm D" gọi mở S7.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.analytics.*" --tests "com.aha.wealth.domain.transaction.*"`; cổng đầy đủ.

**Blocked by:** T7.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/FlowSection.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/CalculationScreen.kt`, `CalculationViewModel.kt`
- `app/src/main/java/com/aha/wealth/domain/transaction/ObserveTransactionRowUseCase.kt` (mới)
- `app/src/main/res/values/strings.xml`
- Test: `FlowSectionTest.kt`, `ObserveTransactionRowUseCaseTest.kt` (mới)

**Estimated scope:** M.

### Checkpoint: Cách tính
- [x] Cổng xanh; mọi số của S-201 / S-202 tra lại được ở S-203.

### Phase 5: Nghiệm thu

#### Task 9: Luồng nghiệm thu, hiệu năng và kiểm trên máy

**Description:**
- `GainAcceptanceFlowTest` (Hilt + `MainActivity`), `PortfolioFixtureA.seed` dời theo ngày hiện tại:
  1. Chạm S-201 → S-202 chip "Lần trước" chọn, bảng phép tính đúng.
  2. "Xem cách tính" → chạm "Quỹ mở C · Nạp" → sheet chi tiết giao dịch.
  3. Huỷ giao dịch đó → quay lại, S-202 và S-201 hiện "+8.000.000 ₫" / "▲ +10.500.000 ₫".
  4. Cài mới, một lượt cập nhật → S-201 và S-202 "Chưa tính được".
- Đo hiệu năng trên máy thật: nạp database quy mô GS6 (100 tài sản, 120 ngày cập nhật, 5.000 giao dịch) bằng script test, đo thời gian tới khi S-201 và S-202 "Toàn bộ" hiện đủ. Ghi số đo vào plan. Không đạt ≤ 2 s thì dừng và hỏi (D-204).
- Kiểm trên máy thật, sáng và tối: S-201, S-202 (chip cuộn, dòng ngày, kỳ bị cắt), S-203 (mở / thu, sheet), S-204 (date picker, lỗi). Bật `stay awake` khi test, tắt khi xong; sao lưu DB trước, khôi phục sau.

**Acceptance criteria:**
- [x] Luồng xanh (`GainAcceptanceFlowTest`, `GainFirstUpdateFlowTest`); không thêm `Log.`.
- [ ] Số đo hiệu năng ≤ 2 s, ghi trong plan. Đo ngày 13/12/2026 trên Z2461 (bản debug, DB quy mô GS6: 100 tài sản, 120 ngày cập nhật, 5.000 giao dịch, dựng bằng script; đo bằng chụp màn hình nên có sai số ≈ 0,35 s mỗi khung): S-202 chạm "Toàn bộ" (máy đã chạy): khung đầu (0,35 s) còn số cũ, khung kế (≈ 0,7 s) và khung 1,05 s đã hiện "120 lần cập nhật" và +34.675.665.723 ₫. S-201 khởi động nguội: khung đầu vẽ sau ≈ 1,5 s (`am start -W`), thẻ có số ở khung chụp lúc 1,1–1,5 s sau đó, tức 2,6–3,0 s tính từ lúc gọi mở app. Phần này lẫn khởi động tiến trình và các thẻ khác của Tổng quan, chưa tách được phần của F-102 (cần đo bản upstream/main trên cùng DB). Chờ chủ sản phẩm quyết có tính mốc S-201 từ lúc mở app hay từ khung đầu.
- [ ] Mọi Success Criteria có test hoặc đã kiểm trên máy. Mọi tiêu chí có test. Đã xem trên Z2461 ngày 13/12/2026 với bộ A (ngày thật 10/10, 10/11, 10/12/2026): sáng S-201, S-202 (chip cuộn, dòng ngày), S-203 (mở danh sách, sheet giao dịch), S-204 (date picker chặn ngày tương lai, lỗi E2, "Áp dụng" tắt); tối S-201 (ẩn số tiền), S-202, S-203. Chưa xem trên máy: kỳ bị cắt, S-204 ở chế độ tối, thu danh sách ở S-203, "Chưa tính được" khi cài mới.

**Verification:** cổng đầy đủ; đo và kiểm tay trên máy.

**Blocked by:** T1–T8.

**Files likely touched:**
- `app/src/test/java/com/aha/wealth/presentation/GainAcceptanceFlowTest.kt` (mới)
- `docs/plans/f-102-gain-split/plan.md`

**Estimated scope:** S.

### Checkpoint: Xong
- [ ] Mọi Success Criteria của spec đã có test hoặc đã kiểm trên máy.
- [ ] Người dùng duyệt trước khi mở PR.

## Đối chiếu Success Criteria của spec

| Tiêu chí | Task |
|---|---|
| S-201 bốn dòng của bộ A | T6, T9 |
| Chạm S-201 → S-202 "Lần trước", dòng ngày, bảng phép tính | T3, T4, T6, T9 |
| "Toàn bộ" +8.900.000; "3 tháng" / "Từ đầu năm" / "1 năm" bị cắt | T1, T2, T3 |
| S-203 công thức, 6 / 6 tài sản, ba khoản nạp, một khoản rút, dòng triệt tiêu | T7, T8 |
| Huỷ nạp 15/11 → +8.000.000 / +10.500.000 | T2, T9 |
| S-204 lỗi E2, xem trước 10/10 → 10/11 | T1, T5 |
| Một lượt cập nhật → "Chưa tính được" ở S-201, S-202 | T2, T4, T6, T9 |
| Ẩn số tiền ở S-201 | T6 |
| Hiệu năng ≤ 2 s trên máy | T2 (JVM), T9 (máy) |
| Cổng xanh, độ phủ, không log | mọi task |
| Kiểm S-201 → S-204 trên máy, sáng / tối | T9 |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Kỳ "Toàn bộ" tính PS3 cho mọi ngày cập nhật chậm ở quy mô GS6 | Trung bình | `AssetTimeline.valueAt` đã tìm nhị phân; test JVM < 500 ms ở T2; đo trên máy ở T9; cache chỉ khi đo không đạt và đã hỏi. |
| `ReportsViewModel` phình vì gộp nhiều thẻ Phase 2 | Trung bình | Mỗi thẻ sau (F-105 → F-110) có use case riêng; nếu `ReportsViewModel` vượt 200 dòng, tách `AnalysisViewModel` giữ kỳ và các thẻ theo kỳ. |
| Chip của việc pill controls chưa merge | Thấp | Dùng `FilterChip` Material 3; đổi sang `AhaChoiceChip` khi nó có trên `main`, không chờ. |
| T6 chạm 7 file | Trung bình | Tách phần điều hướng S-201 → S-202 thành task riêng nếu cần. |

## Open Questions

**Đã chốt với chủ sản phẩm (2026-12-11):**
1. **Vị trí thẻ S-201:** ngay dưới `TotalCard` (và banner số liệu cũ nếu có), trên biểu đồ lịch sử, theo bản mẫu S-201 ("Tổng tài sản" → "Phần đầu tư" → "Phân bổ tài sản").
