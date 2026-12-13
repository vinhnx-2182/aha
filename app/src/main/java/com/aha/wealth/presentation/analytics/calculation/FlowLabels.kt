package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.presentation.asset.AssetFormat

/** The words of one line of "Nạp vào" / "Rút ra": what kind of flow it is, and the day with what makes it count. */
@Composable
internal fun flowLabel(line: FlowLine): String {
    val other = line.otherName.orEmpty()
    return when (val source = line.flow.source) {
        is FlowSource.NewAsset -> {
            stringResource(R.string.calc_label_new_asset)
        }

        is FlowSource.StoppedAsset -> {
            stringResource(R.string.calc_label_stopped_asset)
        }

        is FlowSource.Transaction -> {
            when {
                source.type == TransactionType.TRANSFER && line.flow.direction == CashFlow.IN -> {
                    stringResource(R.string.calc_label_transfer_in, other)
                }

                source.type == TransactionType.TRANSFER -> {
                    stringResource(R.string.calc_label_transfer_out, other)
                }

                source.type == TransactionType.BUY -> {
                    stringResource(R.string.calc_label_buy)
                }

                source.type == TransactionType.SELL -> {
                    stringResource(R.string.calc_label_sell)
                }

                line.flow.direction == CashFlow.IN -> {
                    stringResource(R.string.calc_label_deposit)
                }

                else -> {
                    stringResource(R.string.calc_label_withdraw)
                }
            }
        }
    }
}

@Composable
internal fun flowSubtitle(line: FlowLine): String {
    val money = rememberMoneyFormatter()
    val day = AssetFormat.date(line.flow.date)
    return when (val source = line.flow.source) {
        is FlowSource.Transaction -> {
            stringResource(R.string.calc_sub_transaction, day)
        }

        is FlowSource.NewAsset -> {
            if (source.explained.signum() == 0) {
                stringResource(R.string.calc_sub_new_asset, day)
            } else {
                stringResource(
                    R.string.calc_sub_new_asset_explained,
                    day,
                    money(source.firstValue),
                    money(source.explained),
                )
            }
        }

        is FlowSource.StoppedAsset -> {
            if (source.explained.signum() == 0) {
                stringResource(R.string.calc_sub_stopped_asset, day)
            } else {
                stringResource(
                    R.string.calc_sub_stopped_asset_explained,
                    day,
                    money(source.value),
                    money(source.explained),
                )
            }
        }
    }
}
