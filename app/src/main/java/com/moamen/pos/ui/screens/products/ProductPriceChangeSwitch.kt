package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.ProductTaxChoice

@Composable
fun ProductPriceChangeSwitch(
    choice: ProductTaxChoice,
    onChange: (ProductTaxChoice) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.product_price_change_allowed), Modifier.weight(1f))
        Switch(checked = choice.priceChangeAllowed, onCheckedChange = { onChange(choice.copy(priceChangeAllowed = it)) })
    }
}
