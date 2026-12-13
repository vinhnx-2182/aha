# Implementation Plan: F-101 — Phạm vi danh mục và phân loại dòng tiền

**Trạng thái:** Đã duyệt 2026-12-11; chủ sản phẩm chọn theo đề xuất ở mọi Open Question.

Spec: [`docs/specs/f-101-portfolio-scope/spec.md`](../../specs/f-101-portfolio-scope/spec.md) (rev 1, đã duyệt 2026-12-11) · Spec liên quan: [`f-004`](../../specs/f-004-custom-asset-groups/spec.md) (S8, S9, G4), [`f-010`](../../specs/f-010-wealth-history-chart/spec.md) (W3, W4), [`f-013`](../../specs/f-013-transactions/spec.md) (T5, T6), [`f-014`](../../specs/f-014-reports/spec.md) (P2), [`f-017`](../../specs/f-017-backup-restore/spec.md) (restore schema cũ) · Thứ tự Phase 2.0: [`phase-2-0`](../phase-2-0/plan.md)

## Overview

F-101 là nền của Phase 2.0. Nó không có màn phân tích nào, nhưng mọi chức năng sau đọc phạm vi, giá trị và dòng tiền của danh mục qua `domain/portfolio` mà plan này dựng.

Phần làm:
- Migration v8 → v9: tắt "Tính vào phần đầu tư" của Bất động sản.
- `domain/portfolio`: `PortfolioLedger` đọc một lần mỗi khi dữ liệu đổi, rồi các hàm thuần PS1–PS8.
- `CashFlowClassifier` (T5) chỉ tính nạp / rút của tài sản trong danh mục (PS4).
- F-014: thẻ "Dòng tiền nạp và rút" lấy dòng từ PS8, gồm nạp / rút ngầm.
- F-004: S8 có phần "Nhóm có sẵn"; S9 sửa được công tắc của nhóm có sẵn; hộp thoại S-207 khi đổi công tắc.

Thứ tự làm:
1. Migration, ledger và phân loại PS4, song song được.
2. Giá trị danh mục (PS1–PS3), rồi dòng tiền (PS6–PS8).
3. F-014 đọc PS8.
4. S8 / S9 nhóm có sẵn, rồi hộp thoại S-207. Song song được với bước 2–3.
5. Nghiệm thu và kiểm trên máy.

## Hiện trạng repo (đã kiểm 2026-12-11 trên `upstream/main` 35546cf)

**Database**
- `AHA_DATABASE_VERSION = 8` (`core/database/AhaDatabase.kt`). Migration liệt kê ở `withAhaSetup()` (`AhaDatabaseSetup.kt`), mới tới `Migration7To8`. Schema xuất ở `app/schemas/com.aha.wealth.core.database.AhaDatabase/1.json` … `8.json`.
- `DefaultCategorySeed.insert` ghi `counts_as_investment` = 0 cho `AssetCategory.CASH_ID`, = 1 cho mọi nhóm khác.
- Test migration có mẫu: `app/src/test/java/com/aha/wealth/core/database/Migration7To8Test.kt`.
- Backup ghi `AHA_DATABASE_VERSION` vào header; `InspectBackupUseCase` cho restore file có schema cũ hơn (`upgrades = true`).

**Đọc dữ liệu**
- `AssetRepository.observeAll()` (mọi tài sản kèm mốc hiện tại), `observeValuationTimeline(): Flow<List<AssetTimeline>>` (mỗi tài sản: `status`, `stoppedAt`, các mốc `DatedValue(date, value)`), `observeValuesOn(day)`.
- `AssetTimeline.valueAt(day)` (W3, tìm nhị phân) và `countedAt(day, zone)` (W4) đúng là PS2 / PS3 cho một tài sản. Plan dùng lại hai hàm này, không viết lại.
- `VALUATION_TIMELINE` (`AssetDao.kt:26`) chỉ lấy ngày và giá trị. Chưa có truy vấn đọc mọi mốc kèm `quantity`, `unit_price`, `source` (F-105, F-106 cần).
- `TransactionRepository.observeAll()` có sẵn (mọi giao dịch, kể cả đã huỷ).
- `QuickUpdateRepository` chỉ có `observeLatest()`. Chưa có truy vấn đọc mọi `valuation_date` của `quick_update`.
- `AssetCategoryRepository.observeAll()` có sẵn; `AssetCategory.countsAsInvestment`.

**Phân loại dòng tiền**
- `CashFlowClassifier.of(tx, sourceInvests, targetInvests)` có 2 chỗ gọi (`grep -rn "CashFlowClassifier.of" app/src/main` → 2):
  - `domain/transaction/TransactionRowLookup.kt:28` (lịch sử giao dịch, sheet chi tiết, F-014).
  - `domain/csvexport/ExportTables.kt:96` (cột dòng tiền của file CSV giao dịch).
- `CashFlowClassifier.transfer(...)` gọi ở `presentation/transaction/RecordTransactionState.kt:101` (TX-S1). PS4 không đổi `TRANSFER`, nên chỗ này giữ nguyên.

**F-014**
- `CashFlowReport.of(history: TransactionHistory, period, today)` gom theo tháng từ `TransactionRow.cashFlow`. `ObserveCashFlowReportUseCase` đọc `ObserveTransactionsUseCase(TransactionQuery(period = ALL))`.
- Bộ mẫu test ở `app/src/test/.../domain/report/ReportSampleTransactions.kt`.

**F-004**
- `ObserveCategoriesUseCase` bỏ nhóm có sẵn (`filterNot { it.isDefault }`, dòng 32). S8 (`CategoryListScreen.kt`, 184 dòng) chỉ có nhóm tự tạo.
- `CategoryFormViewModel.load` từ chối nhóm có sẵn (`takeUnless { it.isDefault }`). `UpdateCategoryUseCase` trả `CategoryError.NotEditable` cho nhóm có sẵn.
- `CategoryFormState` đã có `countsAsInvestment` và `initialCountsAsInvestment`. `AssetCategoryRepository` có `trackedAssetCount(id)` và `assetCount(id)`.
- `CategoryFormScreen.kt` 187 dòng, `CategoryFormViewModel.kt` 185 dòng: gần giới hạn 200 dòng.

**Test**
- `InMemoryTransactionRepository`, `TransactionTestData.kt`, `fixedAssetClock`, `testToday` có sẵn.
- Kover tính trên `com.aha.wealth.domain` và `com.aha.wealth.data`: ≥ 90% dòng, ≥ 80% nhánh (`app/build.gradle.kts:96–108`).

## Architecture Decisions

- **Một ledger, đọc một lần mỗi khi dữ liệu đổi (PS10).** `ObservePortfolioLedgerUseCase` `combine` năm `Flow`: nhóm, tài sản, mọi mốc, mọi giao dịch, mọi ngày cập nhật nhanh. Kết quả là một `PortfolioLedger` bất biến. Mọi phép tính Phase 2 là hàm thuần trên ledger, chạy trên `@DefaultDispatcher`.
- **Hai truy vấn mới, không đổi schema:**
  - `AssetDao.observeAllValuations()`: mọi mốc, xếp theo `asset_id`, `valuation_date`, `created_at`.
  - `QuickUpdateDao.observeValuationDays()`: `SELECT DISTINCT valuation_date FROM quick_update ORDER BY valuation_date` (PD1 của F-102 dùng lại).
- **`LedgerAsset` bọc `AssetTimeline`** để PS2 / PS3 dùng đúng `countedAt` / `valueAt` của F-010, kèm thêm tên, nhóm, nền tảng, cách định giá, `costBasis` và các mốc đầy đủ (số lượng, giá, nguồn). Ngày ngừng đổi sang `LocalDate` một lần khi dựng ledger (múi giờ máy, L3).
- **PS4 sửa ngay trong `CashFlowClassifier.of`:** `DEPOSIT`, `WITHDRAW`, `BUY`, `SELL` trả `NONE` khi `sourceInvests = false`. Chữ ký giữ nguyên, nên hai chỗ gọi không phải sửa; CSV export đổi theo (spec chỉ nêu lịch sử, sheet và F-014; chủ sản phẩm đã chốt, xem Open Questions).
- **F-014 P2 đọc PS8**: `CashFlowReport.of(flows: List<PortfolioFlow>, period, today)`. `dataSince` là tháng sớm nhất có dòng PS8. Không còn đọc `TransactionHistory`.
- **Nhóm có sẵn chỉ đổi công tắc:** `UpdateCategoryUseCase` cho nhóm có sẵn chỉ ghi `countsAsInvestment`, bỏ qua tên và cách định giá (G4 giữ cho hai trường này). Form S9 có chế độ `isDefault`: tên và cách định giá chỉ đọc, không có menu lưu trữ / xoá.
- **Hộp thoại S-207 nằm ở ViewModel:** "Lưu" khi công tắc khác giá trị đã lưu và nhóm có ≥ 1 tài sản (`assetCount`) thì mở hộp thoại thay vì lưu. Tổng giá trị đang theo dõi lấy từ `AssetRepository.observeAll()` lọc theo nhóm.
- **`PortfolioFixtureA`** dựng bộ dữ liệu mẫu A dưới dạng `PortfolioLedger` (test, thuần) và một hàm nạp vào repository giả cho test ViewModel / luồng. F-102, F-103, F-105, F-106, F-107, F-108, F-109, F-110 dùng lại.
- **Mỗi file code dưới 200 dòng.** Không thêm thư viện.

## Dependencies

| Wave | Task | Blocked by | Parallel with |
|------|------|------------|---------------|
| 0 | T1 Migration v8 → v9 | - | T2, T3, T7 |
| 0 | T2 Ledger và `PortfolioFixtureA` | - | T1, T3, T7 |
| 0 | T3 `CashFlowClassifier` PS4 | - | T1, T2, T7 |
| 0 | T7 S8 "Nhóm có sẵn" và S9 nhóm có sẵn | - | T1, T2, T3 |
| 1 | T4 Phạm vi và giá trị (PS1–PS3) | T2 | T8 |
| 1 | T8 Hộp thoại S-207 | T7 | T4 |
| 2 | T5 Dòng tiền (PS6–PS8) | T3, T4 | - |
| 3 | T6 F-014 đọc PS8 | T5 | - |
| 4 | T9 Nghiệm thu và kiểm trên máy | all | - |

Critical path: T2 → T4 → T5 → T6 → T9

## Task List

### Phase 1: Nền

#### Task 1: Migration v8 → v9

**Description:**
- `core/database/Migration8To9.kt` (mới): một lệnh `UPDATE asset_category SET counts_as_investment = 0 WHERE id = 'real_estate'`.
- `AHA_DATABASE_VERSION = 9`; thêm `Migration8To9` vào `withAhaSetup()`.
- `DefaultCategorySeed.insert`: `real_estate` = 0 (cùng `cash`).
- Build sinh `9.json`; kiểm nó chỉ khác `8.json` ở số version.

**Acceptance criteria:**
- [x] Test migration trên `8.json` thật: `real_estate` = 0, `cash` = 0, bảy nhóm khác = 1; số bản ghi mọi bảng không đổi.
- [x] Database tạo mới có `real_estate` = 0.
- [x] Test restore backup schema cũ của F-017 vẫn xanh, kết quả ở v9.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.core.database.*"`; `diff` `8.json` / `9.json`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/core/database/Migration8To9.kt` (mới)
- `app/src/main/java/com/aha/wealth/core/database/AhaDatabase.kt`
- `app/src/main/java/com/aha/wealth/core/database/AhaDatabaseSetup.kt`
- `app/src/main/java/com/aha/wealth/core/database/DefaultCategorySeed.kt`
- `app/schemas/com.aha.wealth.core.database.AhaDatabase/9.json` (mới, sinh tự động)
- `app/src/test/java/com/aha/wealth/core/database/Migration8To9Test.kt` (mới)

**Estimated scope:** S.

#### Task 2: `PortfolioLedger`, đọc dữ liệu và `PortfolioFixtureA`

**Description:**
- `domain/portfolio/PortfolioLedger.kt` (mới):
  - `LedgerValuation(date, value, quantity, unitPrice, source)`.
  - `LedgerAsset(id, name, categoryId, platformId, method, unit, status, stoppedOn: LocalDate?, costBasis, valuations, timeline: AssetTimeline)` với `countsOn(day)` = `timeline.countedAt`, `valueOn(day)` = `timeline.valueAt`, `startedOn` = ngày mốc sớm nhất.
  - `PortfolioLedger(categories, assets, transactions, updateDays: List<LocalDate>)` với `firstUpdateDay`.
- `AssetDao.observeAllValuations()` và `AssetRepository.observeAllValuations(): Flow<List<Valuation>>`.
- `QuickUpdateDao.observeValuationDays()` và `QuickUpdateRepository.observeValuationDays(): Flow<List<LocalDate>>`.
- `domain/portfolio/ObservePortfolioLedgerUseCase.kt` (mới): `combine` năm `Flow`, dựng ledger, `flowOn(@DefaultDispatcher)`.
- Test: `domain/portfolio/PortfolioFixtureA.kt` dựng đủ bộ A của spec (9 tài sản, 3 lượt, 4 giao dịch, nhóm sau v9) dưới dạng ledger, và `seed(...)` nạp cùng bộ đó vào repository giả.

**Acceptance criteria:**
- [x] Ledger giữ đúng thứ tự mốc theo ngày rồi `created_at`; tài sản ngừng có `stoppedOn` đúng ngày theo múi giờ máy.
- [x] Thêm mốc, ghi giao dịch hoặc lưu cập nhật nhanh trong repository → `Flow` phát ledger mới (Turbine).
- [x] DAO: `observeValuationDays()` trả ngày không trùng, tăng dần, khi hai lượt cùng ngày.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.portfolio.*" --tests "com.aha.wealth.data.*"`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/portfolio/PortfolioLedger.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/portfolio/ObservePortfolioLedgerUseCase.kt` (mới)
- `app/src/main/java/com/aha/wealth/data/asset/AssetDao.kt`, `RoomAssetRepository.kt`, `domain/asset/AssetRepository.kt`
- `app/src/main/java/com/aha/wealth/data/quickupdate/QuickUpdateDao.kt`, `RoomQuickUpdateRepository.kt`, `domain/quickupdate/QuickUpdateRepository.kt`
- Test: `PortfolioFixtureA.kt`, `ObservePortfolioLedgerUseCaseTest.kt` (mới); repository giả hiện có thêm hai hàm

**Estimated scope:** M (sửa interface repository làm đổi các repository giả trong test; đếm khi làm bằng `grep -rln ": AssetRepository\|: QuickUpdateRepository" app/src/test`).

#### Task 3: `CashFlowClassifier` theo PS4

**Description:**
- `CashFlowClassifier.of`: `DEPOSIT` → `IN`, `WITHDRAW` → `OUT`, `BUY` có `externalMoney` → `IN`, `SELL` có `externalMoney` → `OUT`, **chỉ khi `sourceInvests`**; ngược lại `NONE`. `TRANSFER` và `CANCELED` giữ nguyên. Sửa KDoc.
- Sửa test hiện có của hai chỗ gọi nếu chúng dùng tài sản ngoài danh mục.

**Acceptance criteria:**
- [x] Bảng test loại × trong / ngoài danh mục × `external_money` × đã huỷ, và `TRANSFER` bốn tổ hợp (PS4 của spec).
- [x] Lịch sử giao dịch: nạp vào Tiền mặt không còn là "nạp" trong tổng tháng.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.transaction.*" --tests "com.aha.wealth.domain.csvexport.*"`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/transaction/CashFlowClassifier.kt`
- `app/src/test/java/com/aha/wealth/domain/transaction/CashFlowClassifierTest.kt`
- Test của `ObserveTransactionsUseCase` / `ExportTables` nếu đỏ

**Estimated scope:** S.

### Checkpoint: Nền
- [x] Cổng xanh; database v9; ledger phát lại khi dữ liệu đổi.

### Phase 2: Giá trị và dòng tiền

#### Task 4: Phạm vi và giá trị danh mục (PS1–PS3)

**Description:**
- `domain/portfolio/PortfolioScope.kt`: `inPortfolio(asset)` (PS1, cờ hiện tại của nhóm, kể cả nhóm đã lưu trữ); `countedOn(day)` (PS2).
- `domain/portfolio/PortfolioValue.kt`: `PortfolioValue.on(ledger, day)` trả `PortfolioValueOn(day, total, assets: List<AssetValueOn(asset, valuation)>)` (PS3). Danh sách tài sản kèm mốc dùng là để F-102 S-203 và F-105 DS2 đọc.

**Acceptance criteria:**
- [x] Bộ A: 10/10 = 385.600.000; 10/11 = 389.000.000; 10/12 = 407.500.000. Vietcombank và Căn hộ không có trong cả ba số; Sổ B có ở 10/11, không có ở 10/12.
- [x] Biên: mốc đúng ngày d; ngừng đúng ngày d và d + 1; tài sản đã mở lại (L1); mốc sau ngày d bị bỏ; nhóm đã lưu trữ có cờ bật vẫn tính.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.portfolio.*"`; cổng đầy đủ.

**Blocked by:** T2.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/portfolio/PortfolioScope.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/portfolio/PortfolioValue.kt` (mới)
- Test: `PortfolioScopeTest.kt`, `PortfolioValueTest.kt` (mới)

**Estimated scope:** S.

#### Task 5: Dòng tiền của khoảng (PS4, PS6–PS8)

**Description:**
- `domain/portfolio/PortfolioFlow.kt`: `PortfolioFlow(date, amount, direction: CashFlow, assetId, source: FlowSource)`; `FlowSource` là `Transaction(id, type)`, `NewAsset(firstValue, explained)`, `StoppedAsset(value, explained)`.
- `domain/portfolio/PortfolioFlows.kt`:
  - `transactionFlows`: mỗi giao dịch `ACTIVE` qua `CashFlowClassifier.of` với cờ nhóm hiện tại.
  - `newAssetDeposit` (PS6), `stoppedAssetWithdrawal` (PS7), chỉ sau `ledger.firstUpdateDay`.
  - `PortfolioFlows.between(ledger, start, end)` (PS8, khoảng (s, e]) với `deposits`, `withdrawals`, `flows` xếp theo ngày.
- Giữ `explained` trong nguồn để S-203 viết "giá trị ban đầu {v}, trừ {a} đã ghi".

**Acceptance criteria:**
- [x] Bộ A, (10/11, 10/12]: nạp Quỹ C 15/11 5.000.000 (giao dịch), Sổ D 01/12 50.000.000 (tài sản mới), Sổ A 10/12 8.000.000 (giao dịch); rút Sổ B 01/12 50.000.000 (ngừng). Tổng nạp 63.000.000, rút 50.000.000.
- [x] (10/10, 10/11]: không có dòng; khoản nạp vào Căn hộ không tính.
- [x] Thêm "Nạp 50.000.000 vào Sổ D ngày 01/12" → nạp ngầm của D về 0, tổng nạp vẫn 63.000.000.
- [x] Biến thể bán 100 ABC 05/12 rồi ngừng 08/12 → rút ngầm = 0.
- [x] Biên PS6 / PS7 / PS8 như bảng Testing Strategy của spec (giao dịch ngày s thuộc kỳ trước, ngày e thuộc kỳ này; tài sản tạo và ngừng cùng ngày; chặn 0).
- [x] Độ phủ `domain/portfolio` ≥ 90% dòng, ≥ 80% nhánh.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.portfolio.*"`; `./gradlew koverXmlReportDebug koverVerifyDebug`; cổng đầy đủ.

**Blocked by:** T3, T4.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/portfolio/PortfolioFlow.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/portfolio/PortfolioFlows.kt` (mới)
- Test: `PortfolioFlowsTest.kt`, `ImplicitFlowsTest.kt` (mới)

**Estimated scope:** M.

#### Task 6: F-014 đọc dòng PS8

**Description:**
- `CashFlowReport.of(flows: List<PortfolioFlow>, period, today)`: dòng của tháng m là các dòng PS8 có ngày trong m; `dataSince` = tháng sớm nhất có dòng.
- `ObserveCashFlowReportUseCase` đọc `ObservePortfolioLedgerUseCase`, lấy `PortfolioFlows.between(ledger, MIN, today)` một lần rồi gom theo tháng.
- `CashFlowCard`: thêm dòng phụ dưới nút chọn kỳ: "Chỉ tính tài sản trong danh mục. Tài sản mới thêm tính là nạp, tài sản ngừng theo dõi tính là rút."
- Sửa `ReportSampleTransactions` và test của F-014 theo P2 mới.

**Acceptance criteria:**
- [x] Bộ A, "6 tháng" xem 10/12/2026: 10/2026 "Không có nạp / rút"; 11/2026 nạp +5.000.000; 12/2026 nạp +58.000.000, rút −50.000.000.
- [x] Huỷ một giao dịch nạp → `Flow` phát lại, tháng đổi theo (P5 giữ nguyên).
- [x] Thẻ có dòng phụ mới; test F-014 cũ đã sửa đều xanh.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.report.*" --tests "com.aha.wealth.presentation.history.report.*"`; cổng đầy đủ.

**Blocked by:** T5.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/report/CashFlowReport.kt`
- `app/src/main/java/com/aha/wealth/domain/report/ObserveCashFlowReportUseCase.kt`
- `app/src/main/java/com/aha/wealth/presentation/history/report/CashFlowCard.kt`
- `app/src/main/res/values/strings.xml`
- Test: `CashFlowReportTest.kt`, `ObserveCashFlowReportUseCaseTest.kt`, `ReportSampleTransactions.kt`, `CashFlowCardTest.kt`

**Estimated scope:** M.

### Checkpoint: Giá trị và dòng tiền
- [x] Cổng xanh; số của bộ A khớp spec ở cả `domain/portfolio` lẫn F-014.

### Phase 3: Nhóm có sẵn

#### Task 7: S8 "Nhóm có sẵn" và S9 nhóm có sẵn

**Description:**
- `ObserveCategoriesUseCase` trả thêm `defaults: List<CategoryListItem>` theo `sortOrder`; `CategoryListItem` có `countsAsInvestment`.
- S8: phần "Nhóm có sẵn" phía trên nhóm tự tạo. Dòng: chấm màu, tên, "{N} tài sản · Tính vào phần đầu tư" / "· Không tính vào phần đầu tư". Dòng nhóm tự tạo thêm cùng vế. Chạm → `CategoryRoutes.edit(id)`.
- `UpdateCategoryUseCase`: nhóm có sẵn chỉ ghi `countsAsInvestment`.
- `CategoryFormViewModel` / `CategoryFormScreen`: chế độ nhóm có sẵn (tên và cách định giá chỉ đọc, không menu lưu trữ / xoá, nút "Lưu"). Tách phần thân form ra file mới nếu vượt 200 dòng.

**Acceptance criteria:**
- [x] S8 có 9 nhóm có sẵn theo `sortOrder` với dòng phụ đúng (Bất động sản "Không tính…" sau v9).
- [x] S9 nhóm có sẵn: tên chỉ đọc, đổi được công tắc, lưu được; gọi `UpdateCategoryUseCase` với tên khác vẫn không đổi tên (G4).
- [x] Nhóm tự tạo không đổi hành vi (test F-004 cũ xanh).

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.asset.*" --tests "com.aha.wealth.presentation.asset.category.*"`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/asset/ObserveCategoriesUseCase.kt`
- `app/src/main/java/com/aha/wealth/domain/asset/UpdateCategoryUseCase.kt`
- `app/src/main/java/com/aha/wealth/presentation/asset/category/manage/CategoryListScreen.kt`
- `app/src/main/java/com/aha/wealth/presentation/asset/category/form/CategoryFormViewModel.kt`, `CategoryFormScreen.kt`, `CategoryFormState.kt`
- `app/src/main/res/values/strings.xml`

**Estimated scope:** M.

#### Task 8: Hộp thoại S-207 "Tính lại số liệu đầu tư?"

**Description:**
- `CategoryFormViewModel.save()`: công tắc khác `initialCountsAsInvestment` và `assetCount(id) > 0` → `dialog = ConfirmRecalculate(name, trackedCount, trackedTotal, turningOn)`; "Huỷ" đóng hộp thoại, giữ công tắc như đang gạt; nút xác nhận lưu.
- `CategoryFormDialogs.kt`: `AlertDialog` với tiêu đề, câu đầu (chỉ khi có tài sản đang theo dõi), câu bật / tắt với "**mọi kỳ, kể cả quá khứ**", nút "Bật và tính lại" / "Tắt và tính lại". Tổng qua `MoneyText`.
- Áp cho cả nhóm có sẵn và nhóm tự tạo.

**Acceptance criteria:**
- [x] ViewModel: công tắc đổi + nhóm có tài sản → hộp thoại; công tắc không đổi hoặc nhóm chưa có tài sản → lưu ngay; "Huỷ" không lưu.
- [x] UI: đủ câu cho chiều bật, chiều tắt, nhóm chỉ còn tài sản đã ngừng (không có câu đầu); ẩn số tiền thì tổng là "•••" (`assertNoAmountShown()`).
- [x] Bộ A: bật lại Bất động sản → "Nhóm "Bất động sản" có 1 tài sản đang theo dõi (2.500.000.000 ₫)…", nút "Bật và tính lại".

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.asset.category.*"`; cổng đầy đủ.

**Blocked by:** T7.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/asset/category/form/CategoryFormViewModel.kt`
- `app/src/main/java/com/aha/wealth/presentation/asset/category/form/CategoryFormDialogs.kt`
- `app/src/main/java/com/aha/wealth/presentation/asset/category/form/CategoryFormState.kt`
- `app/src/main/res/values/strings.xml`
- Test: `CategoryFormViewModelTest.kt`, `CategoryFormScreenTest.kt`

**Estimated scope:** M.

### Checkpoint: Nhóm có sẵn
- [x] Cổng xanh; đổi công tắc ở S9 làm `Flow` ledger phát lại.

### Phase 4: Nghiệm thu

#### Task 9: Luồng nghiệm thu và kiểm trên máy

**Description:**
- `PortfolioScopeAcceptanceFlowTest` (Hilt + `MainActivity`), dữ liệu từ `PortfolioFixtureA.seed`:
  1. Lịch sử › Báo cáo, "6 tháng": ba tháng đúng như T6.
  2. Cài đặt › Nhóm tài sản › Bất động sản → bật công tắc → "Lưu" → hộp thoại → "Bật và tính lại" → tháng 10/2026 có nạp 100.000.000.
  3. Tắt lại → khoản nạp đó biến mất.
- Kiểm trên máy thật, sáng và tối: S8 phần "Nhóm có sẵn", S9 nhóm có sẵn, hộp thoại S-207, dòng phụ của thẻ dòng tiền. Bật `stay awake` khi test, tắt khi xong; sao lưu DB trước khi nạp mẫu, khôi phục sau.
- Kiểm migration trên bản sao database thật của chủ sở hữu (v1.0.0): chỉ cờ `real_estate` đổi.

**Acceptance criteria:**
- [x] Luồng trên xanh; `git diff upstream/main -- app/src/main` không thêm `Log.` nào.
- [ ] Mọi Success Criteria của spec có test hoặc đã kiểm trên máy (bảng đối chiếu dưới). Phần test đã xong; còn kiểm trên máy: S8, S9, hộp thoại S-207, dòng phụ thẻ dòng tiền (sáng / tối) và migration trên bản sao database thật v1.0.0.

**Verification:** cổng đầy đủ; kiểm tay trên máy.

**Blocked by:** T1–T8.

**Files likely touched:**
- `app/src/test/java/com/aha/wealth/presentation/PortfolioScopeAcceptanceFlowTest.kt` (mới)
- `docs/plans/f-101-portfolio-scope/plan.md`

**Estimated scope:** S.

### Checkpoint: Xong
- [ ] Mọi Success Criteria của spec đã có test hoặc đã kiểm trên máy.
- [ ] Người dùng duyệt trước khi mở PR.

## Đối chiếu Success Criteria của spec

| Tiêu chí | Task |
|---|---|
| Giá trị danh mục 10/10, 10/11, 10/12 | T4 |
| Dòng tiền (10/11, 10/12]: ba khoản nạp, một khoản rút, tổng 63 / 50 triệu | T5 |
| (10/10, 10/11] không có dòng | T5 |
| Ghi thêm nạp 50 triệu vào Sổ D → nạp ngầm về 0 | T5 |
| Biến thể bán ABC rồi ngừng → rút ngầm 0 | T5 |
| F-014 "6 tháng" ba tháng đúng | T6, T9 |
| Migration chỉ đổi `real_estate`, backup v1.0.0 restore được | T1, T9 |
| Bật / tắt Bất động sản: hộp thoại, nạp 100 triệu xuất hiện / biến mất | T8, T9 |
| Cổng xanh, không log số tiền | mọi task, T9 |
| Kiểm S8, S9, hộp thoại trên máy, sáng / tối | T9 |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Đổi interface `AssetRepository` / `QuickUpdateRepository` làm vỡ nhiều repository giả trong test | Trung bình | Thêm hàm có thân mặc định trong repository giả dùng chung; đếm chỗ sửa trước khi làm (T2). |
| `combine` năm `Flow` phát nhiều lần khi một lần lưu đổi nhiều bảng | Thấp | Kết quả giống nhau; các màn dùng `stateIn` nên chỉ vẽ lại. Đo ở GS6 của F-102. |
| PS4 đổi cột dòng tiền của CSV export | Thấp | Đúng ý PS4 ("`CashFlowClassifier` là nơi duy nhất phân loại"); chủ sản phẩm đã chốt 2026-12-11. |
| `CategoryFormScreen` / `ViewModel` vượt 200 dòng | Trung bình | Tách phần thân form và hộp thoại sang file riêng ở T7 / T8. |
| Migration trên dữ liệu thật | Trung bình | Kiểm trên bản sao database của chủ sở hữu ở T9 trước khi phát hành. |

## Open Questions

**Đã chốt với chủ sản phẩm (2026-12-11):**
1. **CSV export đổi theo PS4.** `ExportTables` vẫn gọi `CashFlowClassifier.of`, nên cột dòng tiền của file CSV giao dịch phân loại như lịch sử giao dịch và F-014 (nạp vào tài sản ngoài danh mục ghi "không tính"). Không thêm hàm phân loại thứ hai.
