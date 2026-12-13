package com.aha.wealth.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme

/** F-105, S-201: "**{x}% giá trị** đang là số liệu cũ" under the figures of "Phần đầu tư" (DS2 at the end of the period). */
@Composable
internal fun StaleShareLine(percent: String) {
    val warning = AhaTheme.extendedColors.warning
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(AhaRadius.input)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AhaSpace.md, vertical = AhaSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm),
        ) {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = warning,
                modifier = Modifier.size(AhaSize.iconSm),
            )
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = warning)) {
                        append(stringResource(R.string.investment_stale_value, percent))
                    }
                    append(stringResource(R.string.investment_stale_rest))
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
