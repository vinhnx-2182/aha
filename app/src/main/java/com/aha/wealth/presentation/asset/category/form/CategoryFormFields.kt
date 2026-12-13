package com.aha.wealth.presentation.asset.category.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSegmentedSwitch
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.presentation.asset.form.FieldLabel
import com.aha.wealth.presentation.asset.labelRes

@Composable
internal fun DefaultMethodField(
    method: ValuationMethod,
    onMethodChange: (ValuationMethod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
        FieldLabel(stringResource(R.string.category_field_method))
        AhaSegmentedSwitch(
            options = ValuationMethod.entries,
            selected = method,
            onSelect = onMethodChange,
            label = { stringResource(it.labelRes) },
        )
        Text(
            text = stringResource(R.string.category_method_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A value of a default group that cannot change (F-101 G4). */
@Composable
internal fun ReadOnlyField(
    label: String,
    value: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(AhaRadius.input),
        modifier = Modifier.fillMaxWidth(),
    )
}
