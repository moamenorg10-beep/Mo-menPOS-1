package com.moamen.pos.ui.screens.pos

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.stock.OutOfStockPolicy
import com.moamen.pos.domain.stock.OutOfStockRule
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.util.AppSettings

/**
 * زر «موافقة مدير للبيع بلا رصيد»: يظهر فقط عند تفعيل صلاحيات العمليات لمن لا يملك صلاحية بيع الرصيد غير الكافي وبسلة غير فارغة.
 * الموافقة تمنح إذناً واحداً يستهلكه الدفع التالي (في `CheckoutOperations`)، فلا يبقى بيع بلا رصيد مفتوحاً بعدها.
 */
@Composable
internal fun SellOutOverrideControl(
    cartIsEmpty: Boolean,
    appSettings: AppSettings,
) {
    val overrideGate = rememberOverrideGate()
    val enforced by overrideGate.viewModel.enforced.collectAsStateWithLifecycle()
    val allowed by overrideGate.viewModel.allowed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    overrideGate.Host()
    val overrideAllowed =
        OutOfStockRule.effective(
            appSettings.outOfStockPolicy,
            enforced,
            appSettings.allowNegativeStock,
        ) == OutOfStockPolicy.MANAGER_OVERRIDE
    val overridePermissionGranted = ActionPermission.SELL_OUT_OF_STOCK in allowed
    val cannotOverride = !enforced || !overrideAllowed
    val unavailableForCart = cartIsEmpty || overridePermissionGranted
    if (cannotOverride || unavailableForCart) return
    val doneMessage = stringResource(R.string.sell_out_override_done)
    OutlinedButton(
        onClick = {
            overrideGate.run(setOf(ActionPermission.SELL_OUT_OF_STOCK)) {
                Toast.makeText(context, doneMessage, Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.sell_out_override_button)) }
}
