package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.pricing.CartTotals
import com.moamen.pos.domain.pricing.TaxBreakdownRow
import com.moamen.pos.domain.pricing.TaxContext
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.util.Money

/**
 * صفوف ضريبة الملخص: صف لكل نسبة حسب لقطة الحساب (اسم النسبة وقيمتها)، وصف واحد بالنسبة العامة عند عدم وجود أسماء
 * (السلوك القديم)، وصف «معفاة» عند إعفاء الفاتورة. الضريبة المعطّلة لا تُظهر صفاً.
 */
@Composable
internal fun TaxSummaryRows(
    totals: CartTotals,
    taxContext: TaxContext,
    currency: String,
) {
    if (!taxContext.enabled) return
    val rows = totals.invoice.breakdown.filter { it.value > 0L }
    val zero = "${Money.format(0L)} $currency"
    when {
        taxContext.exempt -> {
            TaxRow(stringResource(R.string.tax_exempt_summary_row), zero)
        }

        rows.isEmpty() -> {
            val percent = TaxRateSpec.formatPercent(taxContext.catalog.defaultRate.value)
            TaxRow(stringResource(R.string.pos_cart_totals_and_actions_9, percent), zero)
        }

        else -> {
            rows.forEach { row -> TaxRow(rowLabel(row), "${Money.format(row.taxAmount)} $currency") }
        }
    }
}

@Composable
private fun rowLabel(row: TaxBreakdownRow): String =
    when {
        row.name.isBlank() -> stringResource(R.string.pos_cart_totals_and_actions_9, TaxRateSpec.formatPercent(row.value))
        row.kind == TaxKinds.FIXED -> stringResource(R.string.tax_row_fixed_label, row.name, Money.format(row.value))
        else -> stringResource(R.string.tax_row_percent_label, row.name, TaxRateSpec.formatPercent(row.value))
    }

@Composable
private fun TaxRow(
    label: String,
    amount: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f, fill = false))
        Text(amount, fontSize = 12.sp)
    }
}
