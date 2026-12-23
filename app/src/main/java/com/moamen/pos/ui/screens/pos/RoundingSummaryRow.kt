package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.util.Money
import kotlin.math.abs

/** سطر فرق التقريب في ملخص السلة؛ لا يظهر إن لم يكن هناك فرق. */
@Composable
fun RoundingSummaryRow(
    adjustment: Long,
    currencySymbol: String,
) {
    if (adjustment == 0L) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.rounding_row), fontSize = 12.sp, modifier = Modifier.weight(1f, fill = false))
        val sign = if (adjustment > 0L) "+" else "-"
        Text("$sign${Money.format(abs(adjustment))} $currencySymbol", fontSize = 12.sp)
    }
}
