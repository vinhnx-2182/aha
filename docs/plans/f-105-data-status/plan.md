# Implementation Plan: F-105 — Trạng thái dữ liệu

**Trạng thái:** Đã duyệt 2026-12-11; chủ sản phẩm chọn theo đề xuất ở mọi Open Question.

Spec: [`docs/specs/f-105-data-status/spec.md`](../../specs/f-105-data-status/spec.md) (rev 1, đã duyệt 2026-12-11) · Spec liên quan: [`f-101`](../../specs/f-101-portfolio-scope/spec.md) (PS1–PS8), [`f-102`](../../specs/f-102-gain-split/spec.md) (PD2, GS2, GS3, S-201–S-203), [`f-008`](../../specs/f-008-stale-data/spec.md) (S1, S2), [`f-004`](../../specs/f-004-custom-asset-groups/spec.md) (S8), [`f-014`](../../specs/f-014-reports/spec.md) (dòng lưu ý H-S2) · Plan trước: [`f-102`](../f-102-gain-split/plan.md) · Thứ tự Phase 2.0: [`phase-2-0`](../phase-2-0/plan.md)

## Overview

Mỗi số Phase 2 đi kèm lời nói rõ dữ liệu cũ ở đâu, thiếu gì, và chỉ số nào bị ảnh hưởng:
- **S-201:** dòng "{x}% giá trị đang là số liệu cũ" trong thẻ "Phần đầu tư".
- **S-202:** thẻ "Độ tin cậy của số liệu" (vị trí 4), thay dòng lưu ý của F-014.
- **S-203:** ba thẻ cuối "Số liệu cũ ở cuối kỳ", "Số liệu cũ ở đầu kỳ", "Không tính vào danh mục", và vế "· {m} tài sản là số liệu cũ (xem dưới)".

Không đổi database. `DataStatus.of(ledger, period)` là hàm riêng, không dựa vào phép tính tiền (DS1), nhưng chạy cùng lượt với F-102 (DS9) và nằm trong `GainResult`.

Thứ tự làm:
1. `DataStatus` trong `domain/analytics`, rồi gắn vào `GainResult`.
2. Dòng ở S-201 và thẻ ở S-202, song song được.
3. Ba thẻ cuối của S-203.
4. Nghiệm thu và kiểm trên máy.

## Hiện trạng repo (đã kiểm 2026-12-11 trên `upstream/main` 35546cf, cộng phần F-101, F-102 plan sẽ thêm)

**Từ F-101, F-102 (plan):** `PortfolioLedger`, `PortfolioValue.on` (tài sản kèm mốc dùng), `PortfolioFlows.between` (nguồn `NewAsset` / `StoppedAsset`), `AnalysisPeriod` (`truncated`), `GainResult` (`Available` / `Unavailable`), `ObserveGainUseCase`, `InvestmentCard`, `GainCard`, `CalculationScreen`, `PortfolioValueSection`.

**Số liệu cũ (F-008)**
- `StaleRule.ageDays(currentDate, today)` (`domain/stale/StaleRule.kt`) đếm ngày lịch; `staleDays` so `> thresholdDays`. DS2 dùng `ageDays(valuationDate, x)` với x là s hoặc e thay cho hôm nay; không cần sửa `StaleRule`.
- `AssetCategory.staleAfterDays` (mặc định theo `DefaultStaleThresholds`).
- `SharePercent.of(part, whole)` ở `domain/asset/ObserveAssetsUseCase.kt:111`: 1 chữ số, HALF_UP, `null` khi whole = 0.
- `StaleBadge`, `StaleBanner`, `StaleSummaryBanner` (`presentation/stale/`) có sẵn biểu tượng và màu `warning`.

**F-014**
- Dòng lưu ý: `ManagementNotice()` trong `ReportsSection.kt` dùng `R.string.report_notice`.
- Thẻ giá vốn F-014 (`CostValueCard`) còn trên S-202 tới khi F-106 thay. DS4 nói "Ảnh hưởng: bảng giá vốn bên dưới" trong thời gian đó.

**Điều hướng**
- S8: `CategoryRoutes.MANAGE` (`navController.navigate(CategoryRoutes.MANAGE)`, `AhaNavHost.kt:102`).

## Architecture Decisions

- **`domain/analytics/DataStatus.kt`:** `DataStatus(staleAtEnd: StaleAt?, staleAtStart: StaleAt?, startedOrStopped: StartedStopped?, withoutCost: List<LedgerAsset>, excludedGroups: List<ExcludedGroup>, excludedTotal, gap: GainGap?)`.
  - `StaleAt(day, assets: List<StaleAsset(asset, valuationDate, ageDays, thresholdDays, value)>, percent)`.
  - `DataStatusRules` (DS2–DS6) là hàm thuần; `DataStatus.of(ledger, period?, today)`.
  - Khi `period` không tính được (GS2), chỉ tính DS4 và DS5 (DS6). DS5 khi chưa có kỳ dùng hôm nay làm e.
- **`AffectedMetric`** là `enum` (`GAIN`, `XIRR`, `CONTRIBUTED_CHART`, `HOLDINGS`, `COST_TABLE`). Danh sách ảnh hưởng chỉ gồm chỉ số đã có (DS9): lúc làm F-105 là `GAIN` cho DS2 / DS3 và `COST_TABLE` cho DS4. F-106, F-107, F-110 sửa danh sách này trong plan của chúng.
- **Gắn vào `GainResult`:** cả `Available` và `Unavailable` có `dataStatus`. `ObserveGainUseCase` gọi `DataStatus.of` sau `GainBreakdown`, cùng ledger, cùng dispatcher.
- **Tuổi theo ngày mốc của kỳ** (Open Question 1 của spec): không dùng `StaleRule.staleDays` vì hàm đó chỉ nhận tài sản `TRACKED` và đo theo hôm nay.
- **Mỗi mục có biểu tượng** (cảnh báo / thông tin), không chỉ dựa vào màu.
- **Mỗi file code dưới 200 dòng.**

## Dependencies

Phụ thuộc ngoài: F-102 T2 (`GainResult`, `ObserveGainUseCase`) cho T1; F-102 T6 (S-201), T4 (S-202), T7 (S-203) cho T2, T3, T4.

| Wave | Task | Blocked by | Parallel with |
|------|------|------------|---------------|
| 0 | T1 `DataStatus` (DS1–DS9) | - | - |
| 1 | T2 Dòng số liệu cũ ở S-201 | T1 | T3, T4 |
| 1 | T3 Thẻ "Độ tin cậy của số liệu" ở S-202 | T1 | T2, T4 |
| 1 | T4 Ba thẻ cuối ở S-203 | T1 | T2, T3 |
| 2 | T5 Nghiệm thu và kiểm trên máy | all | - |

Critical path: T1 → T3 → T5

## Task List

### Phase 1: Domain

#### Task 1: `DataStatus` và gắn vào `GainResult`

**Description:**
- `domain/analytics/DataStatus.kt`, `DataStatusRules.kt`, `StaleAt.kt`, `AffectedMetric.kt` (mới).
- DS2 tại s và e trên danh sách tài sản của `PortfolioValue.on`; % qua `SharePercent`, `null` khi PS3(x) = 0.
- DS3 đếm tài sản có dòng `NewAsset` / `StoppedAsset` trong (s, e].
- DS4 tại hôm nay: `TRACKED`, trong danh mục, `costBasis == null`.
- DS5: nhóm `counts_as_investment = 0` có ≥ 1 tài sản được tính tại e; số tài sản; tổng giá trị ngoài danh mục.
- DS6, DS7 (thứ tự, mức), DS8 (không có mục "tính hai lần"), DS9.
- `GainResult` thêm `dataStatus`; `ObserveGainUseCase` tính cùng lượt.

**Acceptance criteria:**
- [x] Bộ A, "Lần trước" (hôm nay 15/12/2026): cũ tại e: Vàng miếng 69 ngày, 14,7%; tại s: 39 ngày, 15,4%; 1 mới (Sổ D), 1 ngừng (Sổ B); 3 chưa có giá vốn (Vàng miếng, Sổ D, Tiền chờ đầu tư); không tính: Tiền mặt (1), Bất động sản (1), 2.540.000.000.
- [x] "Toàn bộ": tại 10/10 Vàng miếng 8 ngày, không cũ ở đầu kỳ.
- [x] Biên: tuổi đúng bằng ngưỡng (không cũ), hơn một ngày (cũ); ngưỡng 365 của `bond` / `real_estate`; PS3(x) = 0; nhóm tắt mà không có tài sản tính tại e thì không có trong DS5; GS2 chỉ còn DS4, DS5.
- [x] Thêm mốc Vàng miếng 10/12 → `staleAtEnd = null` (Turbine trên `ObserveGainUseCase`).
- [x] Độ phủ `domain/analytics` ≥ 90% / 80%.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.analytics.*"`; Kover; cổng đầy đủ.

**Blocked by:** None trong plan này (cần F-102 T2).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/analytics/DataStatus.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/DataStatusRules.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/StaleAt.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/AffectedMetric.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/GainResult.kt`, `ObserveGainUseCase.kt`
- Test: `DataStatusRulesTest.kt` (mới), `ObserveGainUseCaseTest.kt`

**Estimated scope:** M.

### Checkpoint: Domain
- [x] Cổng xanh; số tính tay của spec khớp.

### Phase 2: Màn hình

#### Task 2: Dòng số liệu cũ ở S-201

**Description:** `InvestmentCard` thêm dòng dưới hai dòng nhãn – số khi `staleAtEnd.percent > 0`: biểu tượng cảnh báo, "**{x}% giá trị** đang là số liệu cũ" (màu `warning`).

**Acceptance criteria:**
- [x] Bộ A: "14,7% giá trị đang là số liệu cũ"; thêm mốc Vàng 10/12 → dòng biến mất.
- [x] Ẩn số tiền: % vẫn hiện.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.dashboard.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/dashboard/InvestmentCard.kt`
- `app/src/main/res/values/strings.xml`
- Test: `InvestmentCardTest.kt`

**Estimated scope:** S.

#### Task 3: Thẻ "Độ tin cậy của số liệu" ở S-202

**Description:**
- `DataStatusCard.kt` (mới), vị trí 4 trong `ReportsSection` (sau chỗ của F-107, F-110).
- Mục DS2 (gồm vế "Đầu kỳ: {y}% ({m} tài sản)." và trường hợp chỉ đầu kỳ cũ), DS3, DS4, DS5 với câu chữ và "Ảnh hưởng: …" theo spec; không có mục nào: "Không thấy vấn đề nào với số liệu của kỳ này."
- Chạm DS2 / DS3 → S-203 (`onOpenCalculation`); chạm DS5 → S8 (`onOpenCategories`, thêm vào `ReportsActions` và `historyGraph`).
- Bỏ `ManagementNotice` và chuỗi `report_notice` khỏi `ReportsSection` (và test của nó).

**Acceptance criteria:**
- [x] Bộ A: đúng bốn mục, đúng thứ tự và câu chữ của spec, gồm "Ảnh hưởng: Kiếm được. Đầu kỳ: 15,4% (1 tài sản)." và "2.540.000.000 ₫ nằm ngoài danh mục."
- [x] Không còn câu "không phải báo cáo hiệu suất đầu tư" trên S-202.
- [x] GS2: chỉ còn mục giá vốn và nhóm không tính. Ẩn số tiền: "14,7%" vẫn hiện, "2.540.000.000 ₫" thành "•••".

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.history.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/history/report/DataStatusCard.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsSection.kt`
- `app/src/main/java/com/aha/wealth/core/navigation/TransactionNavigation.kt`, `presentation/history/HistoryRoute.kt`
- `app/src/main/res/values/strings.xml`
- Test: `DataStatusCardTest.kt` (mới), `HistoryTabTest.kt` (đang kiểm dòng lưu ý)

**Estimated scope:** M.

#### Task 4: Ba thẻ cuối ở S-203

**Description:**
- `StaleSection.kt` (mới): "Số liệu cũ ở cuối kỳ" / "Số liệu cũ ở đầu kỳ", mỗi tài sản "{tên} · {tuổi} ngày", "Mốc dd/MM/yyyy · ngưỡng {n} ngày", giá trị; giá trị giảm dần; chạm → S7.
- `ExcludedGroupsSection.kt` (mới): "Không tính vào danh mục", câu theo spec; chạm → S8.
- `PortfolioValueSection` thêm "· {m} tài sản là số liệu cũ (xem dưới)" ở dòng đầu kỳ / cuối kỳ khi m > 0.

**Acceptance criteria:**
- [x] Bộ A "Lần trước": "Cuối kỳ · 10/12/2026 · 6 tài sản · 1 tài sản là số liệu cũ (xem dưới)"; "Vàng miếng · 69 ngày" / "Mốc 02/10/2026 · ngưỡng 35 ngày" / 60.000.000 ₫; đầu kỳ "Vàng miếng · 39 ngày"; "Tiền mặt (1 tài sản), Bất động sản (1 tài sản). Đổi ở Cài đặt › Nhóm tài sản › "Tính vào phần đầu tư"."
- [x] "Toàn bộ": không có thẻ "Số liệu cũ ở đầu kỳ". Không có nhóm tắt: không có thẻ "Không tính…".

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.analytics.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/StaleSection.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/ExcludedGroupsSection.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/analytics/calculation/PortfolioValueSection.kt`, `CalculationScreen.kt`
- `app/src/main/res/values/strings.xml`
- Test: `StaleSectionTest.kt` (mới), `CalculationScreenTest.kt`

**Estimated scope:** M.

### Checkpoint: Màn hình
- [x] Cổng xanh; ba màn hiện đúng mục cho bộ A.

### Phase 3: Nghiệm thu

#### Task 5: Luồng nghiệm thu và kiểm trên máy

**Description:**
- `DataStatusAcceptanceFlowTest` (Hilt + `MainActivity`), bộ A:
  1. S-202 → chạm mục DS5 → S8 Nhóm tài sản.
  2. S-202 → chạm mục DS2 → S-203 có thẻ "Số liệu cũ ở cuối kỳ".
  3. Thêm mốc Vàng miếng ngày e ở S7 → S-201 không còn dòng số liệu cũ.
- Kiểm trên máy thật, sáng và tối: S-201, S-202, S-203. Bật `stay awake` khi test, tắt khi xong; sao lưu DB trước, khôi phục sau.
- Đếm số cảnh báo F-105 trên bản sao dữ liệu thật của chủ sở hữu (giả định của brief), ghi vào plan.

**Acceptance criteria:**
- [x] Luồng xanh; không thêm `Log.`. Luồng 3 thêm mốc Vàng miếng ngày e bằng `AssetRepository.addValuation`, không qua sheet của S7: sheet ghi mốc ngày hôm nay, không đặt được ngày e của kỳ.
- [x] Mọi Success Criteria có test hoặc đã kiểm trên máy. Mọi tiêu chí có test. Đã xem trên Z2461 ngày 13/12/2026 với bộ A (ngày thật 10/10, 10/11, 10/12/2026; DB debug nạp bằng script, đã khôi phục bản gốc, nội dung giống hệt; `stay awake` bật khi kiểm, đã tắt): sáng S-201 ("14,7% giá trị đang là số liệu cũ"), S-202 (bốn mục đúng thứ tự và câu chữ, không còn dòng lưu ý F-014), S-203 (dòng "6 tài sản · 1 tài sản là số liệu cũ (xem dưới)", hai thẻ "Vàng miếng · 69 ngày" / "39 ngày", thẻ "Không tính vào danh mục"); tối S-201 (ẩn số tiền: "14,7%" còn, số tiền thành chấm), S-202, S-203. Chưa xem trên máy: GS2 khi cài mới, "Không thấy vấn đề nào…", chạm các mục (đã có test luồng), kỳ "Toàn bộ".
- [ ] Số cảnh báo F-105 trên bản sao dữ liệu thật của chủ sở hữu: chưa đếm. Bản release không cho `run-as`, và DB debug trên máy không phải dữ liệu thật. Cần chủ sản phẩm đưa bản sao lưu (`.aha`) hoặc tự đếm.

**Verification:** cổng đầy đủ; kiểm tay trên máy.

**Blocked by:** T1–T4.

**Files likely touched:**
- `app/src/test/java/com/aha/wealth/presentation/DataStatusAcceptanceFlowTest.kt` (mới)
- `docs/plans/f-105-data-status/plan.md`

**Estimated scope:** S.

### Checkpoint: Xong
- [x] Mọi Success Criteria của spec đã có test hoặc đã kiểm trên máy.
- [ ] Người dùng duyệt trước khi mở PR.

## Đối chiếu Success Criteria của spec

| Tiêu chí | Task |
|---|---|
| S-201 "14,7% giá trị đang là số liệu cũ" | T1, T2 |
| S-202 bốn mục đúng thứ tự và câu | T1, T3 |
| Không còn dòng lưu ý F-014 | T3 |
| S-203 dòng cuối kỳ, hai thẻ số liệu cũ, thẻ không tính | T1, T4 |
| "Toàn bộ" không có đầu kỳ cũ | T1, T4 |
| Thêm mốc Vàng 10/12 → mục và dòng S-201 biến mất | T1, T2, T5 |
| GS2 chỉ còn DS4, DS5 | T1, T3 |
| Không có mục nào → câu trống | T3 |
| Ẩn số tiền | T2, T3 |
| Cổng xanh, không log | mọi task |
| Kiểm trên máy, sáng / tối | T5 |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| "Ảnh hưởng" nêu tên chỉ số chưa có, hoặc quên thêm khi F-106 / F-107 / F-110 xong | Thấp | `AffectedMetric` là `enum`; plan F-106, F-107, F-110 mỗi plan có bước sửa danh sách và test câu "Ảnh hưởng: …". |
| `GainResult` phình vì gom thêm trạng thái | Thấp | `DataStatus` là đối tượng riêng; `GainResult` chỉ giữ tham chiếu. |
| DS5 khi GS2 không có e | Thấp | Dùng hôm nay làm e (Architecture Decisions); test riêng. |

## Open Questions

Không có. Các điểm tự điền đã được duyệt cùng spec.
</content>
</invoke>
