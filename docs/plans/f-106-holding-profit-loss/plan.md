# Implementation Plan: F-106 — Lãi / lỗ theo tài sản

**Trạng thái:** Đã duyệt 2026-12-11; chủ sản phẩm chọn theo đề xuất ở mọi Open Question.

Spec: [`docs/specs/f-106-holding-profit-loss/spec.md`](../../specs/f-106-holding-profit-loss/spec.md) (rev 1, đã duyệt 2026-12-11) · Spec liên quan: [`f-101`](../../specs/f-101-portfolio-scope/spec.md) (PS1, PS5), [`f-102`](../../specs/f-102-gain-split/spec.md) (S-202, thứ tự thẻ), [`f-002`](../../specs/f-002-asset-management/spec.md) (S6, S7), [`f-013`](../../specs/f-013-transactions/spec.md) (T2, T4, T6, T9), [`f-014`](../../specs/f-014-reports/spec.md) (thẻ giá vốn bị thay), [`f-105`](../../specs/f-105-data-status/spec.md) (DS4) · Plan trước: [`f-102`](../f-102-gain-split/plan.md), [`f-105`](../f-105-data-status/plan.md) · Thứ tự Phase 2.0: [`phase-2-0`](../phase-2-0/plan.md)

## Overview

Mức Should, làm sau khi phát hành F-101 → F-105.
- **S-208:** phần "Lãi / lỗ" trong chi tiết tài sản (S7): chưa thực hiện, giá vốn bình quân, đã thực hiện từ lệnh bán, dải "Có chuyển nội bộ", trạng thái chưa có giá vốn.
- **S-209:** thẻ "Lãi / lỗ theo tài sản" ở S-202 (vị trí 5), thay thẻ "Giá vốn và giá trị hiện tại" của F-014.

Không đổi database, không đổi T6. Phạm vi danh mục lấy từ `domain/portfolio` (F-101).

Thứ tự làm:
1. Phép tính một tài sản (HP1–HP6), rồi gom nhóm (HP7, HP8).
2. S-208 trong S7.
3. S-209 thay thẻ F-014; gỡ `CostValueReport`.
4. Nghiệm thu và kiểm trên máy.

## Hiện trạng repo (đã kiểm 2026-12-11 trên `upstream/main` 35546cf, cộng phần F-101 → F-105 plan sẽ thêm)

**S7 (chi tiết tài sản)**
- `ObserveAssetDetailUseCase` trả `AssetDetail(asset, current, platformName, valuations, averageCost, category, staleDays, hasTransactions)`. `averageCost` = `costBasis ÷ quantity`, 0 chữ số, HALF_UP, `null` khi không có giá vốn hoặc số lượng 0 (`ObserveAssetDetailUseCase.kt:68`) — đúng công thức HP3.
- `AssetDetailStats.kt` đã có ô "Giá vốn bình quân" (`detail.averageCost`) và ô "Giá vốn" (`asset.costBasis`).
- `AssetDetailHeader.kt:123–133` đã có dòng "{q} {đơn vị} × {giá} · định giá dd/MM/yyyy · {nguồn}", nguồn lấy từ `current.source.labelRes` viết thường. Spec: "S7 đã có dòng này thì chỉ thêm phần nguồn" → phần nguồn đã có; chỉ cần kiểm chữ "nhập tay" / "nhập từ CSV" và dòng của `TOTAL_VALUE`.
- `AssetDetailScreen` nhận các slot `transactionsCard`, `allocationCard` (`AssetDetailScreen.kt:57–62`). Phần "Lãi / lỗ" thêm theo cùng cách.
- Sửa giá vốn: S6 (`AssetRoutes`, form sửa tài sản) có sẵn; `AssetDetailActions.onEdit` mở nó.

**F-014**
- `CostValueReport`, `ObserveCostValueReportUseCase` (`domain/report`), `CostValueCard`, `CostValueRows` (`presentation/history/report`), dùng trong `ReportsViewModel` / `ReportsSection`. `grep -rln "CostValue" app/src` → 10 file (main và test).

**Giao dịch**
- `TransactionRepository.observeAll()`; `AssetTransaction` có `type`, `status`, `amount`, `quantity`, `costDelta`, `date`, `counterAssetId`.

**Từ F-105 (plan):** `AffectedMetric.COST_TABLE` cho DS4 ("Ảnh hưởng: bảng giá vốn bên dưới").

## Architecture Decisions

- **`domain/analytics/holding`** (tên theo spec):
  - `HoldingProfitLoss.of(asset: LedgerAsset, transactions, today)` (HP2–HP6): `unrealized?`, `percent?`, `averageCost?`, `realized: Realized(amount?, soldQuantity, latestSale, unknownSales)`, `transfer: LocalDate?` (ngày chuyển nội bộ mới nhất còn `ACTIVE`).
  - `HoldingsReport.of(ledger, today, collator)` (HP7, HP8): nhóm, tổng, dòng "đã ngừng".
  - `ObserveHoldingProfitLossUseCase(assetId)` và `ObserveHoldingsReportUseCase()` đọc `ObservePortfolioLedgerUseCase`, `flowOn(@DefaultDispatcher)`.
- **Giá vốn bình quân dùng lại công thức của `ObserveAssetDetailUseCase.averageCost`:** chuyển hàm đó thành hàm dùng chung (`AverageCost.of(costBasis, quantity)`) để HP3 và ô ở S7 không lệch nhau.
- **S-209 thay hẳn thẻ F-014:** gỡ `CostValueReport`, `ObserveCostValueReportUseCase`, `CostValueCard`, `CostValueRows` và test của chúng; giữ dòng/hàm nào `HoldingsProfitLossCard` dùng lại được (ví dụ `GainTone`) bằng cách chuyển sang file mới.
- **DS4 đổi tên chỉ số:** `AffectedMetric.COST_TABLE` → `HOLDINGS` ("Ảnh hưởng: Lãi / lỗ theo tài sản."), theo DS9 của F-105.
- **Mỗi file code dưới 200 dòng.**

## Dependencies

Phụ thuộc ngoài: F-101 T2 (ledger) cho T1; F-102 T3 (`ReportsSection` có `key`) và F-105 T3 (`DataStatusCard`) cho T4.

| Wave | Task | Blocked by | Parallel with |
|------|------|------------|---------------|
| 0 | T1 Lãi / lỗ một tài sản (HP1–HP6) | - | - |
| 1 | T2 Gom nhóm (HP7, HP8) | T1 | T3 |
| 1 | T3 S-208 trong S7 | T1 | T2 |
| 2 | T4 S-209 thay thẻ F-014 | T2 | - |
| 3 | T5 Nghiệm thu và kiểm trên máy | all | - |

Critical path: T1 → T2 → T4 → T5

## Task List

### Phase 1: Domain

#### Task 1: Lãi / lỗ một tài sản (HP1–HP6)

**Description:**
- `domain/analytics/holding/HoldingProfitLoss.kt`, `Realized.kt` (mới); `domain/asset/AverageCost.kt` (mới, chuyển từ `ObserveAssetDetailUseCase`).
- HP1 qua `PortfolioScope`; HP2 % qua `SharePercent`; HP4 / HP5 trên `SELL` `ACTIVE`; HP6 trên `TRANSFER` `ACTIVE` ở vai trò nguồn hoặc đích.
- `ObserveHoldingProfitLossUseCase(assetId): Flow<HoldingProfitLoss?>` (`null` khi ngoài danh mục).

**Acceptance criteria:**
- [x] Ví dụ XYZ của spec: +12.000.000 (+14,0%), bình quân 43.000, đã thực hiện +3.500.000, 1 lệnh bán 500 cp ngày 15/08/2026. Huỷ lệnh bán → đã thực hiện `null`.
- [x] Bộ A: ABC +1.500.000 (+11,8%), bình quân 85.000, đã thực hiện `null`; Quỹ C +8.000.000 (+16,0%); Sổ A +2.000.000 (+1,0%); Vàng / Sổ D / Tiền chờ: chưa có giá vốn; Vietcombank / Căn hộ: `null`.
- [x] Biên: giá vốn 0 (không %); % half-up ở biên ,x5; số lượng thập phân; nhiều lệnh bán; lệnh đã huỷ; phí bán; `WITHDRAW` không tính; lệnh `cost_delta = null` đếm vào `unknownSales`; chuyển đã huỷ không gắn nhãn.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.analytics.holding.*" --tests "com.aha.wealth.domain.asset.*"`; cổng đầy đủ.

**Blocked by:** None trong plan này (cần F-101 T2).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/analytics/holding/HoldingProfitLoss.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/holding/Realized.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/holding/ObserveHoldingProfitLossUseCase.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/asset/AverageCost.kt` (mới), `ObserveAssetDetailUseCase.kt`
- Test: `HoldingProfitLossTest.kt` (mới)

**Estimated scope:** M.

#### Task 2: Gom nhóm và tổng (HP7, HP8)

**Description:**
- `domain/analytics/holding/HoldingsReport.kt` (mới): nhóm (tổng vốn, tổng giá trị, chưa thực hiện, %, đã thực hiện), tài sản trong nhóm (giá trị giảm dần, rồi tên theo `Collator` vi-VN), tổng đầu thẻ, phần "Tài sản đã ngừng theo dõi" (đã thực hiện và danh sách), `withCost` / `tracked`.
- `ObserveHoldingsReportUseCase` (mới).
- `AffectedMetric`: DS4 đổi sang `HOLDINGS`.

**Acceptance criteria:**
- [x] Bộ A: "3 / 6"; tổng chưa thực hiện +11.500.000, đã thực hiện `null`; nhóm theo thứ tự Tiền gửi (208 / 210, +1,0%), Quỹ mở (50 / 58, +16,0%), Cổ phiếu (12,75 / 14,25, +11,8%); không có phần "đã ngừng".
- [x] Tài sản đã ngừng có lệnh bán: tổng đã thực hiện gồm nó, nằm ở phần "đã ngừng", không ở nhóm.
- [x] Ngừng theo dõi một tài sản → `Flow` phát lại, tài sản chuyển xuống phần "đã ngừng" (nếu có lệnh bán).

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.analytics.*"`; Kover; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/analytics/holding/HoldingsReport.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/holding/ObserveHoldingsReportUseCase.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/analytics/AffectedMetric.kt`, `DataStatusRules.kt`
- Test: `HoldingsReportTest.kt`, `ObserveHoldingsReportUseCaseTest.kt` (mới), `DataStatusRulesTest.kt`

**Estimated scope:** M.

### Checkpoint: Domain
- [ ] Cổng xanh; độ phủ `domain/analytics/holding` ≥ 90% / 80%.

### Phase 2: Màn hình

#### Task 3: S-208 — phần "Lãi / lỗ" trong S7

**Description:**
- `ProfitLossSection.kt` (mới, `presentation/asset/detail/`):
  - Có giá vốn: "Chưa thực hiện (đang giữ)" (`AmountLarge`, ▲ / ▼, "({±x,x}%)"), "Giá vốn còn lại", "Giá vốn bình quân {x} / {đơn vị}" (chỉ `QUANTITY_PRICE`), "Đã thực hiện (từ lệnh bán)" (hoặc "—"), dòng giải thích lệnh bán, dòng HP5.
  - Dải `warning` HP6: "Có chuyển nội bộ ngày dd/MM/yyyy…" + "Sửa giá vốn" (→ S6).
  - Chưa có giá vốn: câu + "Thêm giá vốn" (→ S6); vẫn hiện "Đã thực hiện" nếu có.
  - Tài sản đã ngừng: chỉ phần đã thực hiện; không có lệnh bán thì ẩn cả phần.
  - Ngoài danh mục: không có phần.
- `AssetDetailViewModel` / `AssetDetailRoute` gộp `ObserveHoldingProfitLossUseCase`; `AssetDetailScreen` thêm slot `profitLossSection` dưới khối giá trị hiện tại.
- Dòng nguồn định giá: kiểm chữ "nhập tay" / "nhập từ CSV" của `ValuationSource.labelRes`; thêm dòng "Định giá dd/MM/yyyy · {nguồn}" cho `TOTAL_VALUE` nếu header chưa có.
- `AssetDetailStats`: tài sản trong danh mục bỏ ô "Giá vốn bình quân" và "Giá vốn" (đã có ở phần "Lãi / lỗ"); tài sản ngoài danh mục giữ hai ô như Phase 1 (đã chốt, xem Open Questions).

**Acceptance criteria:**
- [ ] XYZ: "2.000 cp × 49.000 ₫ · định giá 10/12/2026 · nhập tay", "▲ +12.000.000 ₫ (+14,0%)", "Giá vốn còn lại 86.000.000 ₫", "Giá vốn bình quân 43.000 ₫ / cp", "▲ +3.500.000 ₫", "… 1 lệnh bán: 500 cp ngày 15/08/2026."
- [ ] Sổ D có chuyển 05/12 → dải và "Sửa giá vốn"; huỷ chuyển → dải biến mất.
- [ ] Vàng / Sổ D / Tiền chờ: "Chưa có giá vốn…" + "Thêm giá vốn"; Vietcombank / Căn hộ: không có phần. Ẩn số tiền: % vẫn hiện.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.asset.detail.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/asset/detail/ProfitLossSection.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/asset/detail/AssetDetailScreen.kt`, `AssetDetailRoute.kt`, `AssetDetailViewModel.kt`
- `app/src/main/java/com/aha/wealth/presentation/asset/detail/AssetDetailStats.kt`, `AssetDetailHeader.kt` (bỏ hai ô giá vốn cho tài sản trong danh mục; dòng nguồn)
- `app/src/main/res/values/strings.xml`
- Test: `ProfitLossSectionTest.kt` (mới), `AssetDetailViewModelTest.kt`

**Estimated scope:** M.

#### Task 4: S-209 thay thẻ giá vốn của F-014

**Description:**
- `HoldingsProfitLossCard.kt` (mới; tách `HoldingsProfitLossRows.kt` nếu quá 200 dòng): dòng phụ "Tính từ lúc mua…{n} / {m}…", hai tổng, dòng nhóm (chấm màu, "Vốn · Giá trị", "{±x} ({±x,x}%)", "Đã TH {±y}" / "Đã TH —"), mở / thu nhóm (mặc định thu, `rememberSaveable`), dòng tài sản (dòng phụ bình quân / vốn / "Có chuyển nội bộ, kiểm lại giá vốn" màu `warning`), dòng "Tài sản đã ngừng theo dõi · Đã TH {±z}" mở danh sách, trạng thái trống. Chạm tài sản → S7.
- `ReportsViewModel` / `ReportsSection` thay `CostValueReport` bằng `HoldingsReport` ở vị trí 5.
- Gỡ `CostValueReport`, `ObserveCostValueReportUseCase`, `CostValueCard`, `CostValueRows` và test; chuyển phần dùng lại được.

**Acceptance criteria:**
- [ ] Bộ A: đúng dòng phụ, hai tổng, ba nhóm và số như Success Criteria; không có dòng "đã ngừng".
- [ ] Thẻ "Giá vốn và giá trị hiện tại" không còn; `grep -rn "CostValue" app/src` rỗng.
- [ ] Ẩn số tiền: "+11,8%" vẫn hiện, số tiền "•••". DS4 của thẻ trạng thái ghi "Ảnh hưởng: Lãi / lỗ theo tài sản."

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.history.*" --tests "com.aha.wealth.domain.*"`; cổng đầy đủ.

**Blocked by:** T2.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/history/report/HoldingsProfitLossCard.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/HoldingsProfitLossRows.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/history/report/ReportsViewModel.kt`, `ReportsSection.kt`
- Gỡ: `domain/report/CostValueReport.kt`, `ObserveCostValueReportUseCase.kt`, `presentation/history/report/CostValueCard.kt`, `CostValueRows.kt` và test
- `app/src/main/res/values/strings.xml`

**Estimated scope:** L (vì phần gỡ). Phần thêm mới là M.

### Checkpoint: Màn hình
- [ ] Cổng xanh; không còn `CostValue`.

### Phase 3: Nghiệm thu

#### Task 5: Luồng nghiệm thu và kiểm trên máy

**Description:**
- `HoldingsAcceptanceFlowTest` (Hilt + `MainActivity`), bộ A cộng ví dụ XYZ:
  1. S-209 chạm Cổ phiếu ABC → S7 có phần "Lãi / lỗ".
  2. S7 của Vàng miếng → "Thêm giá vốn" → S6 → lưu giá vốn → S-208 hiện số.
  3. Ghi chuyển nội bộ vào Sổ D → dải hiện; huỷ → dải biến mất.
- Kiểm trên máy thật, sáng và tối: S-208 (ba trạng thái, tài sản đã ngừng), S-209 (mở / thu, dòng "đã ngừng"). Bật `stay awake` khi test, tắt khi xong; sao lưu DB trước, khôi phục sau.

**Acceptance criteria:**
- [ ] Luồng xanh; không thêm `Log.`.
- [ ] Mọi Success Criteria có test hoặc đã kiểm trên máy.

**Verification:** cổng đầy đủ; kiểm tay trên máy.

**Blocked by:** T1–T4.

**Files likely touched:**
- `app/src/test/java/com/aha/wealth/presentation/HoldingsAcceptanceFlowTest.kt` (mới)
- `docs/plans/f-106-holding-profit-loss/plan.md`

**Estimated scope:** S.

### Checkpoint: Xong
- [ ] Mọi Success Criteria của spec đã có test hoặc đã kiểm trên máy.
- [ ] Người dùng duyệt trước khi mở PR.

## Đối chiếu Success Criteria của spec

| Tiêu chí | Task |
|---|---|
| S-208 XYZ năm dòng | T1, T3 |
| HP6 trên Sổ D, huỷ thì mất | T1, T3, T5 |
| Huỷ lệnh bán 15/08 → "—", giá vốn về 107.500.000 | T1 |
| Bộ A: ABC, Quỹ C, Sổ A, chưa có giá vốn, ngoài danh mục | T1, T3 |
| S-209: dòng phụ, tổng, ba nhóm, không có "đã ngừng" | T2, T4 |
| Ẩn số tiền vẫn có % | T3, T4 |
| Thẻ F-014 không còn | T4 |
| Cổng xanh, độ phủ, không log | mọi task |
| Kiểm S-208, S-209 trên máy, sáng / tối | T5 |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| "Giá vốn bình quân" hiện hai lần ở S7 (ô thống kê và phần "Lãi / lỗ") | Thấp | Đã chốt: bỏ hai ô cho tài sản trong danh mục; test S7 kiểm cả tài sản trong và ngoài danh mục. |
| Gỡ thẻ F-014 làm vỡ test luồng F-014 (`ReportsAcceptanceFlowTest`) | Trung bình | Sửa các bước kiểm bảng giá vốn của luồng đó sang S-209 trong T4. |
| Tài sản đã ngừng nhưng nhóm đã tắt "Tính vào phần đầu tư" | Thấp | HP1 dùng cờ hiện tại (L2 của F-101); test riêng. |

## Open Questions

**Đã chốt với chủ sản phẩm (2026-12-11):**
1. **Hai ô giá vốn ở khối thống kê của S7:** tài sản trong danh mục bỏ ô "Giá vốn bình quân" và "Giá vốn", vì phần "Lãi / lỗ" đã có; tài sản ngoài danh mục (không có phần "Lãi / lỗ", HP1) giữ hai ô như Phase 1.
