# Implementation Plan: F-103 — Hỏi nạp / rút / mua / bán trong cập nhật nhanh

**Trạng thái:** Đã duyệt 2026-12-11; chủ sản phẩm chọn theo đề xuất ở mọi Open Question.

Spec: [`docs/specs/f-103-quick-update-prompts/spec.md`](../../specs/f-103-quick-update-prompts/spec.md) (rev 1, đã duyệt 2026-12-11) · Spec liên quan: [`f-101`](../../specs/f-101-portfolio-scope/spec.md) (PS1, PS4, PS8, PS9), [`f-005`](../../specs/f-005-quick-update/spec.md) (S8, S9, U4, U10, U11), [`f-013`](../../specs/f-013-transactions/spec.md) (T4, T6, T9; thay T10), [`f-019`](../../specs/f-019-settings/spec.md) (S-S1, `app_setting`), [`f-027`](../../specs/f-027-amount-keypad/spec.md) · Plan trước: [`f-101`](../f-101-portfolio-scope/plan.md) · Thứ tự Phase 2.0: [`phase-2-0`](../phase-2-0/plan.md)

## Overview

Thẻ "Giá trị thay đổi lớn" của F-022 ở S9 được thay bằng thẻ "Có tiền vào hoặc ra không?" (S-205):
- Ngưỡng hạ từ 20% xuống 2%, chỉnh được ở màn mới S-206.
- Hỏi cả tài sản số lượng × giá khi số lượng đổi.
- Trừ trước phần thay đổi đã có giao dịch giải thích.
- Có form "Sửa số" ngay tại dòng; "Hoàn tác" huỷ giao dịch vừa ghi.

Không đổi database. Ngưỡng là một dòng `app_setting` (`cash_flow_prompt_percent`).

Thứ tự làm:
1. Ngưỡng (QP6) và quy tắc câu hỏi (QP1–QP5), song song được.
2. Lưu cập nhật nhanh trả câu hỏi (QP2) và ghi câu trả lời (QP7–QP10, QP12), song song được.
3. ViewModel giữ trạng thái từng dòng (QP11, QP13).
4. S-205: dòng tổng giá trị, rồi dòng số lượng × giá; gỡ `BigSwing*`.
5. S-S1 và S-206.
6. Nghiệm thu và kiểm trên máy.

## Hiện trạng repo (đã kiểm 2026-12-11 trên `upstream/main` 35546cf)

**Cập nhật nhanh**
- `SaveQuickUpdateUseCase` (123 dòng) kiểm draft, ghi lượt và mốc, rồi trả `QuickUpdateSummary(date, editedCount, unchangedCount, totalBefore, totalAfter, swings: List<BigSwing>)`.
  - `swingOf` chỉ xét dòng `Edited`, `TOTAL_VALUE`, nhóm `countsAsInvestment`, `QuickUpdateRules.change(row, entry).isBigJump` (U11, 20%).
  - Mốc trước của mỗi dòng là `row.current` (đọc từ `assets.observeAll().first()` trước khi ghi) — đúng QP2.
- `RecordSwingAsCashFlowUseCase` ghi `DEPOSIT` / `WITHDRAW` với giá vốn T6 tính trên `current.copy(value = swing.before)`, ghi chú `"Từ cập nhật nhanh"`. QP10 dùng cùng cách.
- `BigSwingViewModel` giữ `Map<assetId, SwingStatus>` trong `MutableStateFlow` (không ở `SavedStateHandle`); "Hoàn tác" gọi `CancelTransactionUseCase`.
- `QuickUpdateViewModel` giữ `QuickUpdateSummary` trong `MutableStateFlow` (`saved`, dòng 58), không ở `SavedStateHandle`. Draft S8 thì lưu qua `QuickUpdateDraftCodec`.
- `BigSwing` có ở: `BigSwing.kt`, `SaveQuickUpdateUseCase`, `QuickUpdateResult`, `RecordSwingAsCashFlowUseCase`, `BigSwingCard.kt`, `BigSwingViewModel.kt`, `QuickUpdateSaved.kt`, `QuickUpdateScreen.kt` (`grep -rln "BigSwing" app/src/main` → 8 file) và 5 file test (`BigSwingCardTest`, `BigSwingViewModelTest`, `RecordSwingAsCashFlowUseCaseTest`, `QuickUpdateUseCaseTest`, `QuickUpdateScreenTest`).

**Giao dịch (F-013)**
- `TransactionRules.validate(...)`, `amount(input)`, `sellsMoreThanHeld(...)`, `TransactionError` (số lượng, giá, phí, phí > tiền bán, số tiền, ngày tương lai). QP9 dùng lại các lỗi này, thêm một lỗi ngày.
- `TransactionInput.toTransaction(id, assetId, costBasis, before, now, now)` và `costBasisAfter(costBasis)` (T6).
- `CancelTransactionUseCase` (T9) trả lại `cost_delta`.

**Cài đặt**
- `AppSettingsRepository` có `observeHideAmounts`, `observeReminderDays` và hai hàm set; `RoomAppSettingsRepository` lưu chuỗi theo key.
- `SettingsScreen.kt` 326 dòng (đã quá 200 từ Phase 1). Nhóm "Dữ liệu" có 6 dòng `GroupedRow(i, 6)`; "Nhóm tài sản" là dòng cuối (`GroupedRow(5, 6)`).
- `SettingsRoutes` (`core/navigation/SettingsNavigation.kt`) có `settings/stale-thresholds`; màn ngưỡng số liệu cũ (`presentation/settings/stale/`) là mẫu cho S-206 (form một số, "Bỏ thay đổi?").

**Bàn phím số tiền (F-027)** đã có trên `main`: `AmountTextField`, `AmountKeypad*` (`core/designsystem`).

## Architecture Decisions

- **`CashFlowPrompt` thay `BigSwing`** (`domain/quickupdate`): `ValuePrompt(assetId, assetName, before: Valuation, after, explained, explainedBy: List<AssetTransaction>, remaining, percent?)` và `QuantityPrompt(assetId, assetName, unit, isFund, before: Valuation, afterQuantity, price, explainedQuantity, explainedBy, remainingQuantity)`.
- **`CashFlowPromptRules`** (QP1–QP5) là hàm thuần: nhận dòng, entry, mốc trước, giao dịch của tài sản, cờ danh mục, ngưỡng. Phân loại dòng tiền không làm ở đây; QP3 chỉ cộng / trừ theo loại.
- **`SaveQuickUpdateUseCase`** nhận thêm `TransactionRepository` và `AppSettingsRepository`; đọc giao dịch và ngưỡng **trước khi ghi**, trả `QuickUpdateSummary.prompts`. `swings` giữ tạm tới T6 rồi gỡ cùng UI.
- **`RecordPromptAnswerUseCase`** thay `RecordSwingAsCashFlowUseCase`: nhận `quickUpdateDate`, prompt và `PromptAnswer` (`Value(amount, date)` / `Trade(quantity, price, fee, date, externalMoney)`); kiểm QP9; ghi giao dịch và giá vốn trong một transaction (`TransactionRepository.record`, như hiện nay); giá vốn T6 trên ảnh chụp trước lượt (QP10).
- **Trạng thái dòng ở `SavedStateHandle`** (QP13): `CashFlowPromptViewModel` (thay `BigSwingViewModel`) giữ `Map<assetId, PromptState>` (`Asking`, `Editing(form)`, `Recorded(txId, answer)`, `Dismissed`) qua một codec như `QuickUpdateDraftCodec`. Danh sách câu hỏi và ngày lượt cũng phải sống qua process death, nên `QuickUpdateViewModel` lưu `QuickUpdateSummary` vào `SavedStateHandle` (đã chốt, xem Open Questions).
- **Ngưỡng:** `CashFlowPromptPercent` (`domain/settings`) parse / validate (QP6: 0,5–50, ≤ 1 chữ số thập phân, "," là phân cách); `AppSettingsRepository.observeCashFlowPromptPercent()` / `setCashFlowPromptPercent()`; dòng thiếu hay hỏng thì 2.
- **S-205 tách file nhỏ:** `CashFlowPromptCard`, `ValuePromptRow`, `QuantityPromptRow`, `PromptForm`. Mỗi file dưới 200 dòng.
- **`SettingsScreen` đã quá 200 dòng:** chỉ thêm một dòng vào nhóm "Dữ liệu" (`GroupedRow(i, 7)`), không tách lại file (thay đổi hẹp). Ghi nhận ở Risks.

## Dependencies

Phụ thuộc ngoài: F-101 T2 không cần; F-101 PS1 (cờ nhóm) đã có từ Phase 1. Luồng nghiệm thu T9 cần F-102 (S-201) để kiểm "+5.500.000 ₫".

| Wave | Task | Blocked by | Parallel with |
|------|------|------------|---------------|
| 0 | T1 Ngưỡng `cash_flow_prompt_percent` | - | T2 |
| 0 | T2 Quy tắc câu hỏi (QP1–QP5) | - | T1 |
| 1 | T3 Lưu cập nhật nhanh trả câu hỏi | T1, T2 | T4, T8 |
| 1 | T4 Ghi câu trả lời (QP7–QP10, QP12) | T2 | T3, T8 |
| 1 | T8 S-S1 và S-206 | T1 | T3, T4 |
| 2 | T5 ViewModel S-205 | T3, T4 | - |
| 3 | T6 S-205 dòng tổng giá trị; gỡ `BigSwing*` | T5 | - |
| 4 | T7 S-205 dòng số lượng × giá | T6 | - |
| 5 | T9 Nghiệm thu và kiểm trên máy | all | - |

Critical path: T2 → T3 → T5 → T6 → T7 → T9

## Task List

### Phase 1: Domain

#### Task 1: Ngưỡng `cash_flow_prompt_percent`

**Description:**
- `domain/settings/CashFlowPromptPercent.kt` (mới): `DEFAULT = 2`, `parse(text): BigDecimal?` (QP6), `format(value)` ("2", "2,5").
- `AppSettingsRepository` + `RoomAppSettingsRepository`: `observeCashFlowPromptPercent(): Flow<BigDecimal>` (thiếu / hỏng → 2), `setCashFlowPromptPercent(value)`.

**Acceptance criteria:**
- [x] Biên QP6: 0,5 / 50 hợp lệ; 0,4 / 50,1 / "2,55" / chữ không hợp lệ; dòng không có → 2.
- [x] Lưu "2.5" rồi đọc lại ra 2,5; giá trị nằm trong backup như mọi `app_setting` (không cần sửa backup).

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.settings.*" --tests "com.aha.wealth.data.settings.*"`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/settings/CashFlowPromptPercent.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/settings/AppSettingsRepository.kt`
- `app/src/main/java/com/aha/wealth/data/settings/RoomAppSettingsRepository.kt`
- Test: `CashFlowPromptPercentTest.kt` (mới), `RoomAppSettingsRepositoryTest.kt`, repository giả của `AppSettingsRepository`

**Estimated scope:** S.

#### Task 2: Quy tắc câu hỏi (QP1–QP5)

**Description:**
- `domain/quickupdate/CashFlowPrompt.kt` (mới): `ValuePrompt`, `QuantityPrompt`.
- `domain/quickupdate/CashFlowPromptRules.kt` (mới):
  - QP1: chỉ dòng `Edited`, tài sản `TRACKED`, nhóm tính đầu tư.
  - QP3: giao dịch `ACTIVE` của tài sản, ngày trong (ngày mốc trước, ngày lượt]; `TOTAL_VALUE` cộng / trừ `amount` theo `DEPOSIT`, `WITHDRAW`, `TRANSFER` hai chiều; `QUANTITY_PRICE` cộng / trừ `quantity` theo `BUY`, `SELL`.
  - QP4, QP5: Δ hoặc Δq; ngưỡng so bằng `BigDecimal` chưa làm tròn; giá trị trước 0 thì hỏi khi Δ ≠ 0 và không có %.

**Acceptance criteria:**
- [x] Bộ A ở Q3: Sổ A Δ +10.000.000; Quỹ C đã trừ 5.000.000, Δ +3.000.000; ABC Δq +50; Tiền chờ đầu tư Δ −4.750.000; Vietcombank không hỏi.
- [x] Biên: 200.000.000 → 204.000.000 (đúng 2,0%) không hỏi, → 204.000.001 hỏi; giao dịch đúng ngày mốc trước (không tính), đúng ngày lượt (tính), đã huỷ (không tính); `INTEREST` không tính; giải thích hết / một phần / quá tay (đổi dấu); `QUANTITY_PRICE` chỉ đổi giá không hỏi; dòng khoá, dòng không đổi, tài sản ngoài danh mục không hỏi.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** None.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/quickupdate/CashFlowPrompt.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/quickupdate/CashFlowPromptRules.kt` (mới)
- `app/src/test/java/com/aha/wealth/domain/quickupdate/CashFlowPromptRulesTest.kt` (mới)

**Estimated scope:** M.

#### Task 4: Ghi câu trả lời (QP7–QP10, QP12)

**Description:**
- `domain/quickupdate/RecordPromptAnswerUseCase.kt` (mới):
  - `ValuePrompt` + `Value(amount, date)` → `DEPOSIT` / `WITHDRAW`.
  - `QuantityPrompt` + `Trade(quantity, price, fee, date, externalMoney)` → `BUY` / `SELL`, `amount` theo T4.
  - QP9: lỗi của `TransactionRules` cộng lỗi ngày `DateOutsideUpdate(previousDate)` khi ngày ≤ ngày mốc trước hoặc > ngày lượt. Bán nhiều hơn số lượng mốc trước chỉ cảnh báo.
  - QP10: giá vốn T6 trên giá vốn hiện tại và mốc trước (giá trị, số lượng); không hỏi T7. Ghi chú "Từ cập nhật nhanh".
- Hoàn tác dùng `CancelTransactionUseCase` có sẵn (QP12), không cần use case mới.

**Acceptance criteria:**
- [x] Sổ A ghi nạp 8.000.000 ngày 10/12 → giá vốn 200.000.000 → 208.000.000.
- [x] ABC mua 50 × 95.000, phí 0, tiền có sẵn → `BUY` `amount` 4.750.000, `external_money = false`; giá vốn 8.000.000 → 12.750.000.
- [x] `WITHDRAW` trừ giá vốn theo tỉ lệ trên giá trị trước; `SELL` trừ theo bình quân trên số lượng trước; tài sản chưa có giá vốn vẫn ghi được.
- [x] Ngày 10/11/2026 cho Sổ A → lỗi ngày, không ghi. Huỷ lệnh mua → giá vốn về 8.000.000.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** T2 (kiểu `CashFlowPrompt`).

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/quickupdate/RecordPromptAnswerUseCase.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/quickupdate/PromptAnswer.kt` (mới)
- `app/src/main/java/com/aha/wealth/domain/transaction/TransactionInput.kt` (thêm lỗi ngày, nếu đặt ở đây)
- `app/src/test/java/com/aha/wealth/domain/quickupdate/RecordPromptAnswerUseCaseTest.kt` (mới)

**Estimated scope:** M.

#### Task 3: Lưu cập nhật nhanh trả câu hỏi (QP2)

**Description:**
- `SaveQuickUpdateUseCase` nhận `TransactionRepository` và `AppSettingsRepository`; trước khi ghi, đọc giao dịch và ngưỡng, tính `prompts` bằng `CashFlowPromptRules` với `row.current` là mốc trước.
- `QuickUpdateSummary.prompts: List<CashFlowPrompt>`; thứ tự như S8 (QP13: nền tảng, rồi giá trị). `swings` giữ tới T6.

**Acceptance criteria:**
- [x] Bộ A ở Q3: đúng bốn câu hỏi của spec, đúng thứ tự S8.
- [x] Mốc trước cùng ngày với lượt và bị thay (U10): câu hỏi vẫn tính từ mốc bị thay.
- [x] Ngưỡng 5%: Sổ A (5,0%) không hỏi, Quỹ C (6,0%) vẫn hỏi.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** T1, T2.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/domain/quickupdate/SaveQuickUpdateUseCase.kt`
- `app/src/main/java/com/aha/wealth/domain/quickupdate/QuickUpdateResult.kt`
- Test: `QuickUpdateUseCaseTest.kt`

**Estimated scope:** S.

### Checkpoint: Domain
- [x] Cổng xanh; độ phủ `domain/quickupdate` ≥ 90% / 80%.

### Phase 2: S-205

#### Task 5: ViewModel của S-205 (QP11–QP13)

**Description:**
- `CashFlowPromptViewModel` (mới, thay `BigSwingViewModel`): `PromptState` theo dòng; `openForm`, `onFormChange` (tính "Phần còn lại" và "Thành tiền"), `record`, `dismiss`, `undo` (về `Asking` với số điền sẵn ban đầu); trạng thái trong `SavedStateHandle` qua `PromptStateCodec`.
- `QuickUpdateViewModel` lưu `QuickUpdateSummary` (kèm `prompts`) vào `SavedStateHandle` (đã chốt).

**Acceptance criteria:**
- [x] Chuyển trạng thái: hỏi → form → đã ghi → hoàn tác → hỏi; hỏi → bỏ qua; số điền sẵn đúng (Sổ A 10.000.000, ngày 10/12/2026; ABC 50 · 95.000 · 0, "Tiền mới từ ngoài vào").
- [x] Gõ 8.000.000 → "Phần còn lại +2.000.000"; đổi sang "Tiền có sẵn trong danh mục" → dòng tính đổi.
- [x] Tạo lại ViewModel với cùng `SavedStateHandle` → câu hỏi và trạng thái giữ nguyên.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** T3, T4.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/CashFlowPromptViewModel.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/PromptStateCodec.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/QuickUpdateViewModel.kt`
- Test: `CashFlowPromptViewModelTest.kt` (mới), `QuickUpdateViewModelTest.kt`

**Estimated scope:** M.

#### Task 6: S-205 — dòng tổng giá trị; gỡ `BigSwing*`

**Description:**
- `CashFlowPromptCard.kt` (mới): "Có tiền vào hoặc ra không?" và dòng giải thích; không có câu hỏi thì không có thẻ.
- `ValuePromptRow.kt` (mới): dòng chính "{trước} → {sau} ({±x,x}%)", dòng "Đã trừ…" khi có giao dịch QP3 (một giao dịch ghi loại và ngày; nhiều giao dịch "bạn đã ghi"), câu hỏi, nút "Ghi nạp {Δ}" / "Ghi rút {|Δ|}", "Sửa số", "Không phải"; form "Số tiền nạp" / "Số tiền rút" (bàn phím F-027) và "Ngày", dòng "Phần còn lại {±y} sẽ tính là kiếm được.", "Ghi nạp" / "Ghi rút" và "Huỷ"; lỗi dưới ô; "✓ Đã ghi nạp {x}" + "Hoàn tác" (live region lịch sự).
- `QuickUpdateSaved` / `QuickUpdateScreen` dùng thẻ mới.
- Gỡ `BigSwing.kt`, `BigSwingCard.kt`, `BigSwingViewModel.kt`, `RecordSwingAsCashFlowUseCase.kt`, `QuickUpdateSummary.swings`, chuỗi `big_swing_*` và năm file test của chúng (chuyển các ca còn đúng sang test mới).

**Acceptance criteria:**
- [x] UI bộ A: dòng Sổ A, Quỹ C ("Đã trừ 5.000.000 ₫ bạn ghi nạp ngày 15/11. Phần còn lại: +3.000.000 ₫."), Tiền chờ đầu tư ("Có phải bạn rút tiền ra ngoài?"); không có dòng Vietcombank, Sổ D, Vàng, Căn hộ.
- [x] Form Sổ A: gõ 8.000.000 → "Phần còn lại +2.000.000 ₫ sẽ tính là kiếm được."; "Ghi nạp" → "✓ Đã ghi nạp 8.000.000 ₫"; ngày 10/11 → "Chọn ngày sau 10/11/2026 (lần định giá trước) và không sau ngày cập nhật."
- [x] "Không phải" làm dòng biến mất. `grep -rn "BigSwing" app/src` trả rỗng.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.quickupdate.*" --tests "com.aha.wealth.domain.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** T5.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/CashFlowPromptCard.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/ValuePromptRow.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/QuickUpdateSaved.kt`, `QuickUpdateScreen.kt`
- Gỡ: `BigSwing.kt`, `BigSwingCard.kt`, `BigSwingViewModel.kt`, `RecordSwingAsCashFlowUseCase.kt`
- `app/src/main/res/values/strings.xml`
- Test: `CashFlowPromptCardTest.kt` (mới); gỡ / sửa 5 file test `BigSwing*`

**Estimated scope:** L (vì phần gỡ). Phần thêm mới là M.

#### Task 7: S-205 — dòng số lượng × giá

**Description:**
- `QuantityPromptRow.kt` (mới): dòng chính "{q trước} → {q sau} {đơn vị} · giá {giá}", dòng "Đã trừ {q} {đơn vị}…", câu hỏi mua / bán; nhóm lựa chọn "Tiền mua lấy từ đâu" / "Tiền bán đi đâu" (radio group có tên); ô "Số lượng" (bàn phím số), "Giá" (quỹ mở "NAV / CCQ", bàn phím F-027), "Phí (gồm thuế)", "Ngày"; dòng "Thành tiền **{amount}** · …" theo lựa chọn; nút "Ghi lệnh mua" / "Ghi lệnh bán" và "Không phải mua" / "Không phải bán"; dòng gợi ý; "✓ Đã ghi mua {q} {đơn vị}" + "Hoàn tác".
- `PromptForm.kt` (mới) nếu cần tách phần ô nhập dùng chung.

**Acceptance criteria:**
- [x] ABC: form điền sẵn 50 · 95.000 · 0 · 10/12/2026, "Thành tiền 4.750.000 ₫ · tính là nạp"; chọn "Tiền có sẵn trong danh mục" → "… · mua bên trong danh mục, không tính là nạp"; "Ghi lệnh mua" → "✓ Đã ghi mua 50 cp".
- [x] Bán: lựa chọn mặc định "Giữ trong danh mục", câu gợi ý "Không phải bán". Bán quá số lượng trước chỉ cảnh báo.
- [x] "Hoàn tác" → dòng về câu hỏi với số điền sẵn ban đầu.

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.quickupdate.*"`; cổng đầy đủ.

**Blocked by:** T6.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/QuantityPromptRow.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/PromptForm.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/quickupdate/CashFlowPromptCard.kt`
- `app/src/main/res/values/strings.xml`
- Test: `QuantityPromptRowTest.kt` (mới)

**Estimated scope:** M.

### Checkpoint: S-205
- [x] Cổng xanh; không còn `BigSwing`; S-205 đủ hai loại dòng.

### Phase 3: Cài đặt

#### Task 8: S-S1 và S-206 "Hỏi tiền vào, ra"

**Description:**
- `SettingsScreen`: dòng "Hỏi tiền vào, ra" sau "Nhóm tài sản" trong nhóm "Dữ liệu", bên phải "{ngưỡng}%" và ›. `SettingsViewModel` đọc ngưỡng.
- Route `settings/cash-flow-prompt` (`SettingsRoutes.CASH_FLOW_PROMPT`).
- `presentation/settings/cashflowprompt/CashFlowPromptScreen.kt`, `CashFlowPromptViewModel` → đặt tên `CashFlowPromptSettingsViewModel` để khác ViewModel của S-205: đoạn mở đầu, ô "Hỏi khi giá trị thay đổi quá" hậu tố "%", lỗi "Nhập một số từ 0,5 đến 50." (kiểm khi Lưu, sau đó kiểm ngay khi sửa), hai dòng phụ, "Lưu" → về S-S1, snackbar "Đã lưu"; "Bỏ thay đổi?" khi thoát lúc đã sửa.

**Acceptance criteria:**
- [x] S-S1 hiện "Hỏi tiền vào, ra · 2%"; sau khi lưu "5" hiện "5%".
- [x] S-206: ô hiện "2"; "0,4" → lỗi; "Bỏ thay đổi?" khi thoát; snackbar "Đã lưu".

**Verification:** `./gradlew testDebugUnitTest --tests "com.aha.wealth.presentation.settings.*"`; cổng đầy đủ.

**Blocked by:** T1.

**Files likely touched:**
- `app/src/main/java/com/aha/wealth/presentation/settings/SettingsScreen.kt`, `SettingsViewModel.kt`
- `app/src/main/java/com/aha/wealth/presentation/settings/cashflowprompt/CashFlowPromptScreen.kt` (mới)
- `app/src/main/java/com/aha/wealth/presentation/settings/cashflowprompt/CashFlowPromptSettingsViewModel.kt` (mới)
- `app/src/main/java/com/aha/wealth/core/navigation/SettingsNavigation.kt`
- `app/src/main/res/values/strings.xml`
- Test: `CashFlowPromptScreenTest.kt`, `CashFlowPromptSettingsViewModelTest.kt` (mới), `SettingsScreenTest.kt`

**Estimated scope:** M.

### Phase 4: Nghiệm thu

#### Task 9: Luồng nghiệm thu và kiểm trên máy

**Description:**
- `QuickUpdatePromptsAcceptanceFlowTest` (Hilt + `MainActivity`): bộ A trước Q3 (chỉ hai giao dịch 20/10 và 15/11), làm Q3 với các số của spec:
  1. Sổ A "Sửa số" 8.000.000 → "Ghi nạp".
  2. ABC chọn "Tiền có sẵn trong danh mục" → "Ghi lệnh mua".
  3. Tiền chờ đầu tư và Quỹ C → "Không phải".
  4. Bảng giao dịch khớp bộ A của F-101; hai giao dịch mới có ghi chú "Từ cập nhật nhanh".
  5. "Xong" → S-201 hiện "Đầu tư kiếm được ▲ +5.500.000 ₫" (cần F-102).
  6. Hoàn tác lệnh mua ở một lượt khác → giao dịch "Đã huỷ", giá vốn về 8.000.000.
  7. Đổi ngưỡng 5% ở S-206, làm lại Q3 → Sổ A không còn được hỏi.
- Kiểm trên máy thật, sáng và tối: S-205 (hai loại dòng, form, lỗi, "Hoàn tác"), S-206. Bật `stay awake` khi test, tắt khi xong; sao lưu DB trước, khôi phục sau.

**Acceptance criteria:**
- [x] Luồng xanh; không thêm `Log.`; `grep -rn "BigSwing" app/src` rỗng.
- [ ] Mọi Success Criteria có test hoặc đã kiểm trên máy. Còn thiếu: kiểm S-205, S-206 trên máy thật, sáng và tối.

**Verification:** cổng đầy đủ; kiểm tay trên máy.

**Blocked by:** T1–T8 (và F-102 cho bước 5).

**Files likely touched:**
- `app/src/test/java/com/aha/wealth/presentation/QuickUpdatePromptsAcceptanceFlowTest.kt` (mới)
- `docs/plans/f-103-quick-update-prompts/plan.md`

**Estimated scope:** S.

### Checkpoint: Xong
- [ ] Mọi Success Criteria của spec đã có test hoặc đã kiểm trên máy.
- [ ] Người dùng duyệt trước khi mở PR.

## Đối chiếu Success Criteria của spec

| Tiêu chí | Task |
|---|---|
| S-205 đúng bốn dòng, không có dòng ngoài danh mục / không động tới | T2, T3, T6, T7 |
| Sổ A "Sửa số" 8.000.000 → "✓ Đã ghi nạp", giá vốn 208.000.000 | T4, T5, T6 |
| ABC form điền sẵn, đổi lựa chọn, ghi `BUY`, giá vốn 12.750.000, không T7 | T4, T5, T7 |
| "Không phải" cho Tiền chờ và Quỹ C | T5, T6 |
| Bảng giao dịch khớp bộ A; S-201 +5.500.000 | T9 |
| Hoàn tác lệnh mua | T4, T5, T7, T9 |
| Biên ngưỡng 2,0% / 204.000.001 | T2 |
| Lỗi ngày 10/11/2026 | T4, T6 |
| S-206: "2", "0,4" lỗi, lưu "5", làm lại Q3 | T1, T3, T8, T9 |
| Cổng xanh, độ phủ, không log, không còn `BigSwing` | mọi task, T6 |
| Kiểm S-205, S-206 trên máy, sáng / tối | T9 |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Kết quả lượt (`QuickUpdateSummary`) hiện không sống qua process death; QP13 cần nó | Trung bình | Lưu summary vào `SavedStateHandle` ở T5 (đã chốt). |
| T6 gỡ 4 file main và 5 file test cùng lúc | Trung bình | Chuyển các ca test còn đúng (ghi nạp / rút, hoàn tác) sang test mới trước khi xoá. |
| CR stepped-flows (plan nháp `cr-2026-12-11-stepped-flows` ở checkout chính) đổi luồng ghi giao dịch F-013 và gỡ hộp thoại T7 | Trung bình | F-103 không dùng TX-S1 hay hộp thoại T7; chỉ dùng `TransactionRules`, `toTransaction`, `costBasisAfter`, `CancelTransactionUseCase`. Rebase lên `main` trước khi làm và chạy lại test domain. |
| `SettingsScreen.kt` đã 326 dòng | Thấp | Chỉ thêm một dòng; không tách file trong F-103. |

## Open Questions

**Đã chốt với chủ sản phẩm (2026-12-11):**
1. **Lưu kết quả lượt qua process death:** `QuickUpdateViewModel` lưu `QuickUpdateSummary` (kèm câu hỏi) vào `SavedStateHandle` qua một codec, như draft S8; trạng thái từng dòng cũng ở `SavedStateHandle` (QP13).
2. **Đơn vị ở dòng số lượng × giá (2026-12-13):** `{đơn vị}` dùng nhãn đơn vị sẵn có của tài sản (`asset_unit_*`), nên cổ phiếu hiện "cổ phiếu" chứ không phải "cp" như ví dụ trong spec và bản mẫu ("Bạn mua thêm 50 cổ phiếu?", "✓ Đã ghi mua 50 cổ phiếu").
