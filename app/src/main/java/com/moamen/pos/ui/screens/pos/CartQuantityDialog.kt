package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.util.parseQuantityInput

/** كتابة كمية سطر السلة مباشرة. الكسور بيتحقق منها منطق السلة (حسب فئة الصنف). */
@Composable
fun CartQuantityDialog(
    item: CartItem,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    // الحقل بيبدأ فاضي علشان الرقم الجديد يتكتب على طول من غير مسح
    var input by rememberSaveable { mutableStateOf("") }
    val quantity = parseQuantityInput(input)
    val focus = remember { FocusRequester() }
    val confirm = { if (quantity != null) onConfirm(quantity) }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.cart_quantity_title, listOfNotNull(item.product.name, item.variant?.name).joinToString(" / ")))
        },
        text = {
            // جوه محتوى الحوار: الحقل لازم يكون اترسم في نافذة الحوار قبل طلب التركيز
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(stringResource(R.string.cart_quantity_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = confirm, enabled = quantity != null) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
