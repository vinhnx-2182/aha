# Spec: F-103 — Hỏi nạp / rút / mua / bán trong cập nhật nhanh

| Revision | Date | Change |
|----------|------|--------|
| 1 | 2026-12-11 | Bản đầu. Nguồn: brief `docs/requirements/aha-portfolio-analytics/brief.md` (rev 1; F-103, D-201, luồng §4.1, §10 về ngưỡng 2% và tiền chờ đầu tư); PRD Phase 2.0 (FR-03, §7.3–§7.6, §7.11); spec F-101 (PS1, PS4, PS9); T6, T9, T10 của F-013; S9, U10, U11 của F-005; bản mẫu S-205, S-206 trên canvas. Chủ sản phẩm đã duyệt 2026-12-11, kèm các điểm tự điền |
| 2 | 2026-12-14 | QP9: khi mốc trước cùng ngày với lượt và bị thay, ngày của lượt được nhận (trước đây không ngày nào hợp lệ). Chủ sản phẩm chốt 2026-12-14 khi review. |

## Objective

**Người dùng:** chủ sở hữu (brief §3).

**Vì sao:** theo D-201, số "kiếm được" (F-102) chỉ đúng khi nạp / rút được ghi. Ghi đủ mọi giao dịch thì nặng tay, trái anti-goal của brief §2. Spec này hỏi đúng lúc chủ sở hữu vừa chép số: sau mỗi lượt cập nhật nhanh, những dòng thay đổi có vẻ do nạp, rút, mua hay bán được hỏi lại. Chủ sở hữu ghi bằng một chạm, hoặc sửa số trước khi ghi.

F-103 thay F-022 (T10 của F-013) ở S9 của F-005. Có bốn thay đổi:
- Ngưỡng hạ từ 20% xuống 2% và chỉnh được.
- Hỏi thêm tài sản số lượng × giá khi số lượng đổi.
- Trừ trước phần thay đổi đã có giao dịch giải thích.
- Có form nhỏ để sửa số ngay tại dòng.

**User stories:**
- Là chủ sở hữu, tôi chép số dư sổ tiết kiệm A từ 200 lên 210 triệu. App hỏi "Có phải bạn nạp tiền?". Tôi chạm "Sửa số", nhập 8 triệu vì 2 triệu còn lại là lãi, rồi chạm "Ghi nạp".
- Là chủ sở hữu, tôi chép số lượng cổ phiếu ABC từ 100 lên 150. App hỏi "Bạn mua thêm 50 cp?". Tôi chọn "Tiền có sẵn trong danh mục", vì tôi mua bằng tiền chờ đầu tư, rồi chạm "Ghi lệnh mua".
- Là chủ sở hữu, tôi đã ghi nạp 5 triệu vào quỹ C hôm 15/11. Lần cập nhật này app chỉ hỏi về 3 triệu còn lại, không hỏi lại 5 triệu đã ghi.

**Màn hình** (canvas: <https://claude.ai/artifact/6ZQA7qLJ3UfUSeh2BEPgC1#page-phase-2>):

| Mã | Màn | Bản mẫu | Từ đâu → đi đâu |
|---|---|---|---|
| S-205 | Kết quả cập nhật nhanh, thẻ "Có tiền vào hoặc ra không?" (thay thẻ "Giá trị thay đổi lớn" ở S9 của F-005) | `S205QuickUpdatePrompts.dc.html` | Lưu ở S8 → S-205 · "Xong" → màn đã mở S8 |
| S-206 | Cài đặt › Hỏi tiền vào, ra | `S206PromptThreshold.dc.html` | Dòng "Hỏi tiền vào, ra" ở S-S1 → S-206 · Lưu → S-S1 |

**Ngoài phạm vi:**

| Phần | Để ở đâu / lý do |
|---|---|
| Phân loại nạp / rút, phạm vi danh mục | F-101 (PS1, PS4) |
| Tính "kiếm được" | F-102 |
| Hỏi lại câu đã bỏ qua ở lần mở app sau | Không làm. Câu hỏi chỉ sống trên S-205 của lượt đó (như T10) |
| Hỏi khi thêm mốc lẻ ở S7 (F-006) | Không làm. Chỉ cập nhật nhanh mới hỏi |
| Đoán tiền mua lấy từ tài sản nào | Brief §8: lệnh mua bằng tiền có sẵn không ghi nguồn |
| Luồng riêng cho chia tách, thưởng cổ phiếu | Brief §8. Dùng "Không phải mua" |

## Dữ liệu

**Không đổi database.** Ngưỡng lưu ở bảng `app_setting` (F-019), key `cash_flow_prompt_percent`, giá trị là chuỗi số thập phân (ví dụ `"2"`, `"2.5"`). Không có dòng nào thì ngưỡng là mặc định 2. Ngưỡng tự đi theo file backup, như mọi `app_setting`.

Giao dịch do F-103 tạo là giao dịch F-013 bình thường (`asset_transaction`), ghi chú "Từ cập nhật nhanh".

## Quy tắc nghiệp vụ

| ID | Quy tắc |
|---|---|
| QP1 | **Dòng được xét:** dòng **đã sửa** (U4 của F-005) của tài sản `TRACKED` thuộc danh mục (PS1). Dòng không đổi, dòng chưa động tới, dòng khoá và tài sản ngoài danh mục đều không hỏi. |
| QP2 | **Mốc trước** là mốc hiện tại của tài sản ngay trước khi lưu, tức chính mốc mà U11 dùng để tính thay đổi. Nếu mốc trước cùng ngày với lượt và bị thay (U10), mốc trước vẫn là mốc bị thay đó. Mọi câu hỏi được tính lúc lưu, từ trạng thái trước khi ghi, rồi trả về cùng kết quả của lượt. |
| QP3 | **Phần đã giải thích:** các giao dịch `ACTIVE` của chính tài sản đó, có ngày **sau** ngày của mốc trước và **≤** ngày của lượt, được tính vào phần đã giải thích. |
| | • Tài sản `TOTAL_VALUE`: `DEPOSIT` cộng `amount`; `WITHDRAW` trừ `amount`; `TRANSFER` mà tài sản là đích cộng `amount`; `TRANSFER` mà tài sản là nguồn trừ `amount`. Loại khác không tính, vì lãi và cổ tức là phần kiếm được. |
| | • Tài sản `QUANTITY_PRICE`: `BUY` cộng `quantity`; `SELL` trừ `quantity`. |
| QP4 | **Phần còn lại.** Với `TOTAL_VALUE`: Δ = giá trị mới − giá trị mốc trước − phần đã giải thích (tiền). Với `QUANTITY_PRICE`: Δq = số lượng mới − số lượng mốc trước − phần đã giải thích (số lượng). Δ = 0 hoặc Δq = 0 thì không hỏi. |
| QP5 | **Ngưỡng (chỉ cho `TOTAL_VALUE`).** Hỏi khi \|Δ\| ÷ giá trị mốc trước **>** ngưỡng ÷ 100, so bằng `BigDecimal` chưa làm tròn. Bằng đúng ngưỡng thì không hỏi. Nếu giá trị mốc trước = 0 thì hỏi khi Δ ≠ 0, và không hiện %. Tài sản `QUANTITY_PRICE` luôn được hỏi khi Δq ≠ 0, không xét ngưỡng; giá đổi mà số lượng giữ nguyên thì không hỏi. |
| QP6 | **Ngưỡng hợp lệ:** số từ 0,5 đến 50, tối đa một chữ số thập phân, dấu "," là phân cách thập phân. Mặc định là 2. |
| QP7 | **Câu hỏi `TOTAL_VALUE`:** Δ > 0 hỏi nạp Δ; Δ < 0 hỏi rút \|Δ\|. "Ghi nạp" / "Ghi rút" tạo `DEPOSIT` / `WITHDRAW` với số tiền \|Δ\|, ngày là ngày của lượt. "Sửa số" mở form tại dòng (QP9). |
| QP8 | **Câu hỏi `QUANTITY_PRICE`:** Δq > 0 hỏi mua Δq; Δq < 0 hỏi bán \|Δq\|. |
| | • Form luôn mở sẵn, điền sẵn: số lượng \|Δq\|, giá là giá của lượt, phí 0, ngày của lượt. |
| | • Lựa chọn nguồn tiền khi mua: "Tiền mới từ ngoài vào" (`external_money = true`, mặc định) hoặc "Tiền có sẵn trong danh mục". |
| | • Lựa chọn khi bán: "Rút tiền ra ngoài" (`external_money = true`) hoặc "Giữ trong danh mục" (mặc định). |
| | • "Ghi lệnh mua" / "Ghi lệnh bán" tạo `BUY` / `SELL` với `amount` tính như T4 (q × p + phí, hoặc q × p − phí). |
| QP9 | **Kiểm form** như T4 của F-013: số lượng > 0, tối đa 6 chữ số thập phân; giá là số nguyên > 0; phí là số nguyên ≥ 0; bán thì q × p − phí ≥ 0; số tiền là số nguyên > 0. Ngày phải **sau** ngày của mốc trước và **không sau** ngày của lượt. Riêng khi mốc trước cùng ngày với lượt và bị thay (QP2), khoảng đó rỗng, nên ngày của lượt được nhận. QP3 giữ nguyên: giao dịch ghi ở lượt trước cùng ngày không được trừ thêm lần nữa. Nhờ vậy giao dịch rơi vào cùng kỳ với phần thay đổi nó giải thích (PS8). Bán nhiều hơn số lượng của mốc trước chỉ cảnh báo, như T4. |
| QP10 | **Giá vốn** theo T6, tính trên **ảnh chụp trước lượt**: giá vốn hiện tại của tài sản, cùng số lượng và giá trị của mốc trước. Cách này giống `RecordSwingAsCashFlowUseCase`. Ghi giao dịch và đổi giá vốn trong một transaction. Không hỏi T7, vì mốc đã có từ lượt. |
| QP11 | **Bỏ qua** ("Không phải" / "Không phải mua" / "Không phải bán") không ghi gì; dòng biến mất khỏi thẻ. |
| QP12 | **Hoàn tác** tại dòng đã ghi: huỷ giao dịch đó theo T9, không hỏi xác nhận, trả lại `cost_delta`. Dòng quay về trạng thái câu hỏi, với số điền sẵn như lúc đầu. Giao dịch đã huỷ vẫn nằm trong lịch sử với nhãn "Đã huỷ" (T9). |
| QP13 | Thứ tự các dòng trong thẻ theo thứ tự ở S8 (nền tảng, rồi giá trị). Không có dòng nào thoả QP1–QP5 thì không hiện thẻ. Câu hỏi và trạng thái từng dòng nằm trong `SavedStateHandle` cho tới khi rời S-205. |
| QP14 | F-103 thay T10 của F-013. U11 (màu cảnh báo khi > 20% ở S8) giữ nguyên, vì đó là cảnh báo khi nhập, không phải câu hỏi. Không log số tiền, số lượng, giá (T11). |

## Màn hình

Câu chữ lấy từ bản mẫu. Màu, chữ, khoảng cách lấy từ theme (`CLAUDE.md`). Thẻ truyền `AhaRadius.card`, ô nhập truyền `AhaRadius.input`. Ô số tiền và ô giá dùng bàn phím tính toán (F-027). Ô số lượng dùng bàn phím số. Số tiền hiện qua `MoneyText`; ô nhập luôn hiện số thật (H6 của F-009).

**S-205 — Kết quả cập nhật nhanh** (S9 của F-005). Tiêu đề, dòng phụ và thẻ "Tổng tài sản" giữ như F-005. Thẻ "Giá trị thay đổi lớn" của F-022 được thay bằng:

- **Thẻ "Có tiền vào hoặc ra không?"**, dòng giải thích: "Những thay đổi dưới đây có thể do bạn nạp, rút, mua hoặc bán. Ghi lại để số "Đầu tư kiếm được" đúng."
- **Dòng `TOTAL_VALUE`:**
  - Dòng chính: tên tài sản, và "{trước} → {sau} ({±x,x}%)". % là thay đổi cả dòng, như U11.
  - Nếu QP3 có giao dịch, thêm dòng phụ: "Đã trừ {a} bạn ghi {nạp|rút|chuyển} ngày dd/MM. Phần còn lại: {±Δ}." Có nhiều giao dịch thì dùng "Đã trừ {a} bạn đã ghi."
  - Câu hỏi: "Có phải bạn nạp tiền?" (Δ > 0) hoặc "Có phải bạn rút tiền ra ngoài?" (Δ < 0).
  - Nút: "Ghi nạp {Δ}" / "Ghi rút {|Δ|}" (nút chính), "Sửa số" (nút viền), "Không phải" (nút chữ).
  - **Form "Sửa số":** ô "Số tiền nạp" / "Số tiền rút" điền sẵn \|Δ\|, ô "Ngày" điền ngày của lượt. Dòng tính lại khi gõ: "Phần còn lại {±y} sẽ tính là kiếm được.", với y = Δ − số nạp (hoặc Δ + số rút). Nút "Ghi nạp" / "Ghi rút" và "Huỷ" (về câu hỏi).
- **Dòng `QUANTITY_PRICE`:**
  - Dòng chính: tên tài sản, và "{q trước} → {q sau} {đơn vị} · giá {giá}".
  - Nếu QP3 có giao dịch, thêm dòng phụ: "Đã trừ {q} {đơn vị} bạn ghi {mua|bán} ngày dd/MM. Phần còn lại: {±Δq} {đơn vị}."
  - Câu hỏi: "Bạn mua thêm {Δq} {đơn vị}?" / "Bạn bán bớt {|Δq|} {đơn vị}?"
  - Nhóm lựa chọn "Tiền mua lấy từ đâu": "Tiền mới từ ngoài vào" / "Tiền có sẵn trong danh mục". Khi bán là "Tiền bán đi đâu": "Rút tiền ra ngoài" / "Giữ trong danh mục".
  - Các ô: "Số lượng", "Giá" (quỹ mở: "NAV / CCQ"), "Phí (gồm thuế)", "Ngày".
  - Dòng tính: "Thành tiền **{amount}** · tính là nạp" khi mua bằng tiền mới. Mua bằng tiền có sẵn thì "· mua bên trong danh mục, không tính là nạp". Khi bán, tương ứng là "· tính là rút" / "· giữ trong danh mục, không tính là rút".
  - Nút: "Ghi lệnh mua" / "Ghi lệnh bán" (nút chính) và "Không phải mua" / "Không phải bán" (nút chữ).
  - Dòng gợi ý (`onSurfaceVariant`). Khi mua: "Chọn "Không phải mua" khi số lượng tăng do chia tách hoặc cổ phiếu thưởng: giá vốn giữ nguyên." Khi bán: "Chọn "Không phải bán" khi số lượng giảm do sửa số nhập sai lần trước: giá vốn giữ nguyên."
- **Lỗi** hiện dưới ô, kiểm khi bấm nút ghi. Câu chữ như TX-S1 của F-013, thêm một câu cho ngày: "Chọn ngày sau dd/MM/yyyy (lần định giá trước) và không sau ngày cập nhật."
- **Sau khi ghi:** dòng thành "✓ Đã ghi nạp {x}" / "✓ Đã ghi rút {x}" / "✓ Đã ghi mua {q} {đơn vị}" / "✓ Đã ghi bán {q} {đơn vị}", kèm nút chữ "Hoàn tác" (QP12).
- Mô tả cho trình đọc màn hình: nhóm lựa chọn nguồn tiền là radio group có tên; dòng "Đã ghi" được thông báo (live region lịch sự).
- Phần "Sao lưu" và nút "Xong" giữ như F-005, F-017.

**S-S1 của F-019 — Cài đặt.** Nhóm **Dữ liệu** có thêm dòng "Hỏi tiền vào, ra", đặt ngay sau "Nhóm tài sản". Bên phải dòng là "{ngưỡng}%" và ›; chạm mở S-206.

**S-206 — Hỏi tiền vào, ra** (màn toàn trang, route `settings/cash-flow-prompt`).
- Thanh trên: nút quay lại, tiêu đề "Hỏi tiền vào, ra".
- Đoạn mở đầu: "Sau mỗi lần cập nhật nhanh, Aha hỏi bạn có nạp, rút, mua hay bán không, để số "Đầu tư kiếm được" không tính nhầm tiền bạn bỏ thêm."
- Ô "Hỏi khi giá trị thay đổi quá", hậu tố "%", điền giá trị đang lưu (ví dụ "2", "2,5").
- Lỗi (QP6, kiểm khi bấm Lưu, sau đó kiểm ngay khi sửa): "Nhập một số từ 0,5 đến 50."
- Dòng phụ:
  - "Áp dụng cho tài sản nhập tổng giá trị trong danh mục (tiền gửi, quỹ, tiền chờ đầu tư). So với lần trước, sau khi trừ các giao dịch đã ghi. Mặc định 2%."
  - "Tài sản nhập số lượng × giá (cổ phiếu, ETF, vàng, trái phiếu) luôn được hỏi khi số lượng đổi."
- Nút "Lưu": lưu, quay về S-S1, snackbar "Đã lưu". Thoát khi đã sửa mà chưa lưu → hỏi "Bỏ thay đổi?" (Bỏ / Tiếp tục sửa), như các form khác.

## Tech Stack

Như F-101. Không thêm thư viện.

## Commands

```
Test một package:  ./gradlew testDebugUnitTest --tests "com.aha.wealth.domain.quickupdate.*"
Cổng trước PR:     ./gradlew spotlessCheck testDebugUnitTest koverXmlReportDebug koverVerifyDebug lintDebug assembleDebug :app:minifyReleaseWithR8
```

## Project Structure

```
app/src/main/java/com/aha/wealth/
  domain/quickupdate/            → CashFlowPrompt (thay BigSwing; hai dạng ValuePrompt / QuantityPrompt), CashFlowPromptRules (QP1–QP5),
                                   SaveQuickUpdateUseCase (trả câu hỏi cùng kết quả, QP2),
                                   RecordPromptAnswerUseCase (thay RecordSwingAsCashFlowUseCase; QP7–QP10)
  domain/settings/               → AppSettingsRepository: observe / set ngưỡng (QP6), CashFlowPromptPercent
  data/settings/                 → RoomAppSettingsRepository: key cash_flow_prompt_percent
  presentation/quickupdate/      → CashFlowPromptCard, ValuePromptRow, QuantityPromptRow, PromptForm, ViewModel
                                   (thay BigSwingCard, BigSwingViewModel)
  presentation/settings/         → dòng "Hỏi tiền vào, ra" trong SettingsScreen; cashflowprompt/ CashFlowPromptScreen (S-206), ViewModel
  core/navigation/               → route settings/cash-flow-prompt
app/src/main/res/values/strings.xml → bỏ big_swing_*, thêm chuỗi của S-205, S-206
```

Mỗi file code dưới 200 dòng. Xoá `BigSwing*` cùng lúc với phần thay thế, không để code chết.

## Code Style

Như F-101 và F-013: quy tắc nằm trong `domain`, tiền là `BigDecimal`.

```kotlin
/** QP3–QP5: the part of a total-value row's change no recorded transaction explains, when it is worth asking. */
fun valuePrompt(before: Valuation, after: BigDecimal, recorded: List<AssetTransaction>, thresholdPercent: BigDecimal): ValuePrompt? {
    val explained = recorded.sumOf { it.valueEffectOn(before.assetId) }
    val remaining = after - before.value - explained
    if (remaining.signum() == 0) return null
    val ask = before.value.signum() == 0 ||
        remaining.abs() * HUNDRED > thresholdPercent * before.value
    return if (ask) ValuePrompt(before, after, explained, remaining) else null
}
```

## Testing Strategy

| Mức | Công cụ | Kiểm cái gì |
|---|---|---|
| Unit (domain) | JUnit4, repository giả, đồng hồ giả | QP1 dòng không đổi, tài sản ngoài danh mục, dòng khoá · QP2 mốc trước cùng ngày bị thay · QP3 giao dịch đúng ngày mốc trước (không tính), đúng ngày lượt (tính), đã huỷ (không tính), `TRANSFER` hai chiều, `INTEREST` không tính · QP4 giải thích hết (không hỏi), một phần, quá tay (Δ đổi dấu) · QP5 2,0% không hỏi, 2,01% hỏi, giá trị trước 0, `QUANTITY_PRICE` chỉ đổi giá · QP6 biên 0,5 / 50 / 0,4 / 50,1 / hai chữ số thập phân / mặc định khi không có dòng · QP7–QP8 loại, `external_money`, `amount` · QP9 ngày ngoài khoảng, mốc trước cùng ngày bị thay nhận ngày của lượt · QP10 giá vốn `DEPOSIT`, `WITHDRAW` tỉ lệ trên giá trị trước, `SELL` bình quân trên số lượng trước, tài sản chưa có giá vốn · QP12 hoàn tác trả lại giá vốn |
| ViewModel | coroutines-test, Turbine | S-205 chuyển trạng thái từng dòng (hỏi → form → đã ghi → hoàn tác → hỏi; hỏi → bỏ qua), số điền sẵn, dòng "Phần còn lại" khi gõ, giữ qua `SavedStateHandle` · S-206 lưu, lỗi, "Bỏ thay đổi?" |
| UI | Compose UI Test trên Robolectric | S-205 dòng `TOTAL_VALUE` tăng / giảm, dòng có "Đã trừ…", dòng `QUANTITY_PRICE` mua / bán, đổi lựa chọn nguồn tiền đổi dòng tính, lỗi ngày, "✓ Đã ghi…" và "Hoàn tác", không có thẻ khi không có câu hỏi · S-S1 có dòng "Hỏi tiền vào, ra · 2%" · S-206 câu chữ, lỗi |
| Luồng (Hilt) | `@HiltAndroidTest` + `createAndroidComposeRule<MainActivity>` | Theo Success Criteria: cập nhật nhanh bộ A ngày 10/12 → trả lời các câu hỏi → "Xong" → S-201 hiện "Đầu tư kiếm được ▲ +5.500.000 ₫" |

- Test viết trước, đỏ vì assertion rồi mới viết code.
- Độ phủ (Kover) cho `domain/quickupdate`: ≥ 90% dòng, ≥ 80% nhánh.

## Boundaries

- **Always:** ghi giao dịch chỉ khi chủ sở hữu chạm nút ghi · giá vốn theo T6 trên ảnh chụp trước lượt · phân loại nạp / rút chỉ qua `CashFlowClassifier` (PS4).
- **Ask first:** hỏi cả dòng không đổi hay mốc lẻ · tự ghi mà không hỏi · đổi khoảng ngưỡng cho phép · thêm loại giao dịch.
- **Never:** tự tạo hay sửa mốc định giá (T1) · hỏi tài sản ngoài danh mục · log số tiền.

## Success Criteria

Dùng bộ dữ liệu mẫu A của F-101, đứng ở lượt Q3 (10/12/2026). Trước Q3 chỉ có hai giao dịch: nạp 100.000.000 ₫ vào Căn hộ (20/10) và nạp 5.000.000 ₫ vào Quỹ mở C (15/11). Ngưỡng là mặc định 2%.

Q3 sửa các dòng sau. Sổ tiết kiệm D, Vàng miếng và Căn hộ không được động tới.

| Dòng | Mốc trước → mới | Đã giải thích (QP3) | Phần còn lại (QP4) | Câu hỏi |
|---|---|---|---|---|
| Tài khoản Vietcombank (Tiền mặt) | 35.000.000 → 40.000.000 | — | — | Không hỏi, vì ngoài danh mục (QP1) |
| Sổ tiết kiệm A | 200.000.000 → 210.000.000 (+5,0%) | 0 | +10.000.000 (5,0% > 2%) | "Có phải bạn nạp tiền?" · "Ghi nạp 10.000.000 ₫" |
| Quỹ mở C | 50.000.000 → 58.000.000 (+16,0%) | +5.000.000 (nạp 15/11) | +3.000.000 (6,0% > 2%) | "Đã trừ 5.000.000 ₫ bạn ghi nạp ngày 15/11. Phần còn lại: +3.000.000 ₫." · "Ghi nạp 3.000.000 ₫" |
| Cổ phiếu ABC | 100 → 150 cp, giá 95.000 | 0 cp | +50 cp | "Bạn mua thêm 50 cp?" |
| Tiền chờ đầu tư – Công ty CK B | 20.000.000 → 15.250.000 (−23,8%) | 0 | −4.750.000 | "Có phải bạn rút tiền ra ngoài?" · "Ghi rút 4.750.000 ₫" |

- [ ] S-205 có thẻ "Có tiền vào hoặc ra không?" với đúng bốn dòng ở bảng trên. Không có dòng Vietcombank, Sổ D, Vàng miếng, Căn hộ.
- [ ] Sổ A: chạm "Sửa số" → ô "Số tiền nạp" điền 10.000.000, ô "Ngày" điền 10/12/2026. Gõ 8.000.000 → "Phần còn lại +2.000.000 ₫ sẽ tính là kiếm được." Chạm "Ghi nạp":
  - Dòng thành "✓ Đã ghi nạp 8.000.000 ₫".
  - Giá vốn Sổ A từ 200.000.000 lên 208.000.000.
- [ ] Cổ phiếu ABC: form điền sẵn 50 · 95.000 · 0 · 10/12/2026, lựa chọn mặc định "Tiền mới từ ngoài vào", dòng tính "Thành tiền 4.750.000 ₫ · tính là nạp". Chọn "Tiền có sẵn trong danh mục" → dòng tính đổi thành "… · mua bên trong danh mục, không tính là nạp". Chạm "Ghi lệnh mua":
  - Ghi `BUY` 50 × 95.000, phí 0, `amount` 4.750.000, `external_money = false`.
  - Giá vốn ABC từ 8.000.000 lên 12.750.000.
  - Không có hộp thoại T7.
- [ ] Tiền chờ đầu tư: chạm "Không phải" → dòng biến mất, không ghi gì.
- [ ] Quỹ mở C: chạm "Không phải" → dòng biến mất, không ghi gì.
- [ ] Sau lượt, bảng giao dịch khớp đúng bảng giao dịch của bộ A ở F-101. Hai giao dịch mới ngày 10/12/2026 mang ghi chú "Từ cập nhật nhanh". S-201 hiện "Đầu tư kiếm được ▲ +5.500.000 ₫" (F-102).
- [ ] Hoàn tác lệnh mua ABC:
  - Giao dịch thành "Đã huỷ" trong lịch sử.
  - Giá vốn về 8.000.000.
  - Dòng quay về câu hỏi với số điền sẵn ban đầu.
- [ ] Biên ngưỡng: biến thể Sổ A 200.000.000 → 204.000.000 (đúng 2,0%) → không hỏi. Lên 204.000.001 → hỏi.
- [ ] Ở form của Sổ A, chọn ngày 10/11/2026 → lỗi "Chọn ngày sau 10/11/2026 (lần định giá trước) và không sau ngày cập nhật.", không ghi.
- [ ] S-206:
  - Ô hiện "2". Nhập "0,4" → lỗi "Nhập một số từ 0,5 đến 50.".
  - Nhập "5", rồi Lưu → S-S1 hiện "Hỏi tiền vào, ra · 5%".
  - Làm lại Q3 với ngưỡng 5%: Sổ A (đúng 5,0%) không còn được hỏi; Quỹ mở C (6,0%) vẫn được hỏi.
- [ ] Cổng xanh. Độ phủ `domain/quickupdate` đạt ngưỡng. Không log số tiền. Không còn `BigSwing` trong code.
- [ ] Đã kiểm S-205, S-206 trên máy thật, chế độ sáng và tối (bản mẫu là HTML).

## Open Questions

**Tự điền, chủ sản phẩm đã duyệt cùng spec 2026-12-11:**
1. **Nút bỏ qua khi giá trị giảm** dùng chữ "Không phải", giống khi tăng. Bản mẫu ghi "Không phải, mua bán bên trong danh mục" cho Tiền chờ đầu tư, nhưng giá trị giảm cũng có thể do giá thị trường xuống (quỹ, tiền gửi bị phạt). Gắn tên lý do vào nút sẽ sai trong trường hợp đó. Cả hai lý do đều không ghi gì, nên kết quả như nhau.
2. **Lựa chọn mặc định** theo bản mẫu: mua là "Tiền mới từ ngoài vào"; bán là "Giữ trong danh mục". Nếu chủ sở hữu thường mua bằng tiền chờ đầu tư, nên đổi mặc định khi mua.
3. **Ngưỡng một chữ số thập phân,** key `cash_flow_prompt_percent`. Dòng "Hỏi tiền vào, ra" nằm trong nhóm "Dữ liệu" của S-S1, ngay sau "Nhóm tài sản".
4. **Giá trị mốc trước = 0** thì hỏi khi có thay đổi, không hiện %.
5. **Ngày ghi chỉ được** trong (mốc trước, ngày lượt] (QP9), để giao dịch nằm cùng kỳ với phần thay đổi nó giải thích.
6. **Câu hỏi bán** và câu gợi ý "Không phải bán" không có trong bản mẫu, nên được viết thêm.
7. **Hoàn tác** đưa dòng về câu hỏi, không về trạng thái biến mất. Giao dịch huỷ vẫn ở lịch sử như T9.

**Phụ thuộc:** F-101 (PS1, PS4, PS8), F-005 (S8, S9, U4, U10, U11), F-013 (T4, T6, T9; thay T10), F-019 (S-S1, `app_setting`), F-027 (bàn phím số tiền).
