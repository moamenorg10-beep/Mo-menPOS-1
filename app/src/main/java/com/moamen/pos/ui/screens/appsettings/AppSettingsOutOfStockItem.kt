package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.stock.OutOfStockPolicy
import com.moamen.pos.domain.stock.OutOfStockRule
import com.moamen.pos.util.AppSettings

/**
 * سياسة البيع عند نفاد الرصيد (الخطة 5ب): مسموح / ممنوع / يحتاج إذن مدير. الخيار الثالث لا يظهر إلا مع صلاحيات العمليات.
 * يبقى المفتاح القديم `allowNegativeStock` متسقاً مع الاختيار كي يعمل من يطفئ الصلاحيات لاحقاً بالسلوك نفسه.
 */
@Composable
internal fun OutOfStockPolicyItem(
    settings: AppSettings,
    applyAndSave: (AppSettings) -> Boolean,
) {
    val enforced = settings.enableActionPermissions
    val selected = OutOfStockRule.effective(settings.outOfStockPolicy, enforced, settings.allowNegativeStock)
    val options = OutOfStockPolicy.entries.filter { enforced || it != OutOfStockPolicy.MANAGER_OVERRIDE }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(R.string.out_of_stock_policy_title),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in options) {
                FilterChip(
                    selected = option == selected,
                    onClick = {
                        applyAndSave(
                            settings.copy(
                                outOfStockPolicy = option.key,
                                allowNegativeStock = option == OutOfStockPolicy.ALLOW,
                            ),
                        )
                    },
                    label = { Text(stringResource(labelOf(option))) },
                    modifier = Modifier.testTag("out_of_stock_${option.key}"),
                )
            }
        }
    }
}

private fun labelOf(policy: OutOfStockPolicy): Int =
    when (policy) {
        OutOfStockPolicy.ALLOW -> R.string.out_of_stock_policy_allow
        OutOfStockPolicy.BLOCK -> R.string.out_of_stock_policy_block
        OutOfStockPolicy.MANAGER_OVERRIDE -> R.string.out_of_stock_policy_override
    }
