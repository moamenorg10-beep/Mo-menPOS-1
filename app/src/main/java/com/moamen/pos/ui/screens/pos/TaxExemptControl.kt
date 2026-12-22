package com.moamen.pos.ui.screens.pos

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.TaxExemptOutcome

/**
 * زر إعفاء الفاتورة من الضريبة (يظهر فقط عند تفعيل `enableTaxExemption` وبسلة غير فارغة). التفعيل يحتاج سبباً مكتوباً
 * وصلاحية «إعفاء من الضريبة» أو موافقة مدير (يتحقق منهما `TaxCartOperations`)، والسبب يُحفظ في سجل التدقيق مع الفاتورة.
 */
@Suppress("CyclomaticComplexMethod") // تفرعات حالة زر الإعفاء (مفعّل/معطّل/سبب/موافقة) في مكوّن واحد
@Composable
internal fun TaxExemptControl(viewModel: PosViewModel) {
    val taxContext by viewModel.tax.context.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    var reason by rememberSaveable { mutableStateOf("") }
    if (!settings.enableTaxExemption || !settings.enableVatTax || cart.isEmpty()) return

    OutlinedButton(
        onClick = { if (taxContext.exempt) viewModel.tax.clearExempt() else showDialog = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(if (taxContext.exempt) R.string.tax_exempt_cancel_button else R.string.tax_exempt_button))
    }
    if (showDialog) {
        FullScreenAlert(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.tax_exempt_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.tax_exempt_reason_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    // بلا سبب تُعرض رسالة السبب أولاً (لا نطلب موافقة مدير على طلب سيُرفض)؛ ومن ينقصه الإعفاء يطلب موافقة مدير
                    overrideGate.run(if (reason.isBlank()) emptySet() else setOf(ActionPermission.TAX_EXEMPT)) {
                        val messageRes =
                            when (viewModel.tax.setExempt(reason)) {
                                TaxExemptOutcome.OK -> null
                                TaxExemptOutcome.DISABLED -> R.string.tax_exempt_disabled_at_checkout
                                TaxExemptOutcome.NOT_ALLOWED -> R.string.tax_exempt_admin_only
                                TaxExemptOutcome.REASON_REQUIRED -> R.string.tax_exempt_reason_required
                                TaxExemptOutcome.EMPTY_CART -> R.string.tax_exempt_empty_cart
                            }
                        if (messageRes == null) {
                            showDialog = false
                            reason = ""
                        } else {
                            Toast.makeText(context, resources.getString(messageRes), Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.tax_exempt_confirm)) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(stringResource(R.string.tax_dialog_cancel)) } },
        )
    }
}
