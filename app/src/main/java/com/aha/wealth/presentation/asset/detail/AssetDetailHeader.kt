package com.aha.wealth.presentation.asset.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AmountLarge
import com.aha.wealth.core.designsystem.MoneyText
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.categoryColor
import com.aha.wealth.presentation.asset.label
import com.aha.wealth.presentation.asset.labelRes
import java.util.Locale

@Composable
internal fun StoppedBanner(onReopen: () -> Unit) {
    val title = stringResource(R.string.asset_stopped_banner_title)
    val body = stringResource(R.string.asset_stopped_banner_body)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.padding(
                    start = AhaSpace.lg,
                    end = AhaSpace.xs,
                    top = AhaSpace.xs,
                    bottom = AhaSpace.xs,
                ),
        ) {
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(title) }
                        append(" ")
                        append(body)
                    },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = AhaSpace.sm),
            )
            TextButton(onClick = onReopen) { Text(stringResource(R.string.asset_reopen)) }
        }
    }
}

@Composable
internal fun AssetHeader(detail: AssetDetail) {
    val asset = detail.asset
    Column(
        modifier = Modifier.padding(top = AhaSpace.xs, bottom = AhaSpace.sm),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm),
        ) {
            Box(Modifier.size(AhaSize.iconSm / 2).background(categoryColor(asset.categoryId), CircleShape))
            Text(
                text =
                    stringResource(
                        R.string.asset_detail_subtitle,
                        detail.category.label(),
                        detail.platformName,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = asset.name,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        MoneyText(
            amount = detail.current.value,
            style = AmountLarge,
            modifier = Modifier.padding(top = AhaSpace.sm),
        )
        Text(
            text = valuationLine(detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun valuationLine(detail: AssetDetail): String {
    val current = detail.current
    val date = AssetFormat.date(current.valuationDate)
    // "Nhập từ CSV" → "nhập từ CSV": only the first letter, mid-sentence (S-208 of F-106).
    val source =
        stringResource(current.source.labelRes).replaceFirstChar { it.lowercase(Locale.forLanguageTag("vi-VN")) }
    val quantity = current.quantity
    val unitPrice = current.unitPrice
    val unit = detail.asset.unit
    val quantityPrice = detail.asset.valuationMethod == ValuationMethod.QUANTITY_PRICE
    return if (quantityPrice && quantity != null && unitPrice != null && unit != null) {
        // S-208 of F-106: "{q} {đơn vị} × {giá} · định giá dd/MM/yyyy · {nguồn}".
        stringResource(
            R.string.asset_detail_valuation_unit,
            AssetFormat.quantity(quantity),
            stringResource(unit.labelRes),
            rememberMoneyFormatter()(unitPrice),
            date,
            source,
        )
    } else {
        stringResource(R.string.asset_detail_valuation_total, date, source)
    }
}

@StringRes
internal fun updateValueLabel(method: ValuationMethod): Int =
    if (method == ValuationMethod.QUANTITY_PRICE) R.string.valuation_update_price else R.string.valuation_update_value

/** S8 and TX-S1 entry points, side by side under the valuation line of a tracked asset (F-013). */
@Composable
internal fun ValuationActions(
    method: ValuationMethod,
    onUpdateValue: () -> Unit,
    onRecordTransaction: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Button(onClick = onUpdateValue, modifier = Modifier.weight(1f)) {
            Text(stringResource(updateValueLabel(method)))
        }
        OutlinedButton(onClick = onRecordTransaction, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.transaction_new_title))
        }
    }
}
