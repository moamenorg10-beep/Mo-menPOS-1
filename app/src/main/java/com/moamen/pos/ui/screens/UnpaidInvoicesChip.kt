package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R

@Composable
internal fun UnpaidInvoicesChip(
    selected: Boolean,
    onChange: (Boolean) -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = { onChange(!selected) },
        label = { Text(stringResource(R.string.invoices_unpaid_only)) },
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}
