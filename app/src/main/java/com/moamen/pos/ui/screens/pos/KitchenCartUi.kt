package com.moamen.pos.ui.screens.pos

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber800
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Red100
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

// واجهة الإرسال للمطبخ بدفعات (خطة الطاولات، المرحلة 5). كل النصوص من strings.xml.

/** زر «إرسال للمطبخ»: بيظهر بس لو الميزة مفعّلة ومش بنعدّل فاتورة محفوظة، ومفعّل لو فيه أصناف جديدة. */
@Composable
fun KitchenSendControls(
    cart: List<CartItem>,
    appSettings: AppSettings,
    editingOrderId: Long?,
    viewModel: PosViewModel,
) {
    val context = LocalContext.current
    if (!viewModel.features.isOn(FeatureId.KITCHEN_BATCHES, appSettings) || editingOrderId != null) return
    OutlinedButton(
        onClick = {
            viewModel.kitchen.sendToKitchen { _, message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        },
        enabled = KitchenBatches.hasPending(cart),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.cart_kitchen_send), fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(10.dp))
}

/**
 * سطر أصناف السلة: السطر المرسل للمطبخ (مقفول) بيتعرض بشارة الدفعة وزر إلغاء، وغيره بالصف العادي.
 * وقت تعديل فاتورة محفوظة مفيش قفل. من غير الميزة مفيش أسطر مرسلة فالصف العادي هو اللي بيظهر دايماً.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartLine(
    item: CartItem,
    appSettings: AppSettings,
    viewModel: PosViewModel,
    uiState: PosScreenState,
    editingOrderId: Long?,
) {
    val lastAdded by viewModel.lastAddedLineId.collectAsState()
    val highlighted = item.lineId == lastAdded
    val bringIntoView = remember { BringIntoViewRequester() }
    // آخر سطر اتضاف يتمرّر له ويتميّز، علشان الكاشير يعرف نزل فين
    LaunchedEffect(highlighted) {
        if (highlighted) bringIntoView.bringIntoView()
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoView)
                .background(
                    color = if (highlighted) PosPrimary.copy(alpha = 0.06f) else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                ),
    ) {
        KitchenAwareCartItem(item, appSettings, viewModel, uiState, editingOrderId)
    }
}

@Composable
fun KitchenAwareCartItem(
    item: CartItem,
    appSettings: AppSettings,
    viewModel: PosViewModel,
    uiState: PosScreenState,
    editingOrderId: Long?,
) {
    if (item.isSent && editingOrderId == null) {
        var cancelling by rememberSaveable { mutableStateOf(false) }
        // إلغاء صنف بعد إرساله للمطبخ يحتاج صلاحية «إلغاء فاتورة» أو موافقة مدير (الفرض في KitchenOperations)
        val overrideGate = rememberOverrideGate()
        overrideGate.Host()
        KitchenSentItemRow(item, appSettings.currencySymbol) { cancelling = true }
        if (cancelling) {
            val context = LocalContext.current
            KitchenCancelDialog(
                item = item,
                onDismiss = { cancelling = false },
                onConfirm = { reason ->
                    cancelling = false
                    overrideGate.run(setOf(ActionPermission.INVOICE_CANCEL)) {
                        viewModel.kitchen.cancelSentItem(item.lineId, reason) { _, message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
            )
        }
    } else {
        var editingQuantity by rememberSaveable { mutableStateOf(false) }
        if (editingQuantity) {
            CartQuantityDialog(
                item = item,
                onDismiss = { editingQuantity = false },
                onConfirm = { quantity ->
                    editingQuantity = false
                    viewModel.updateCartQuantity(item.lineId, quantity)
                },
            )
        }
        ArabicCartItemRow(
            item = item,
            currencySymbol = appSettings.currencySymbol,
            onIncrement = { viewModel.incrementLine(item.lineId) },
            onDecrement = { viewModel.decrementLine(item.lineId) },
            onRemove = { viewModel.removeFromCart(item.lineId) },
            onQuantityClick = { editingQuantity = true },
            onDiscountClick = { uiState.selectedItemForDiscount = item },
            onNoteClick = { uiState.selectedItemForNote = item },
            onPriceClick =
                if (item.product.priceChangeAllowed) {
                    { uiState.selectedItemForPrice = item }
                } else {
                    null
                },
        )
    }
}

/**
 * إجراء زر «تفريغ السلة»: لو فيه أصناف اتبعتت للمطبخ (والمطبخ شغّال عليها) بيتمنع وبينبّه، لأن التفريغ
 * ده إلغاء من غير أثر. الأصناف بتتلغي صنف صنف (بصلاحية وسبب وتدقيق) أو الطلب يتعلّق.
 */
@Composable
fun rememberClearCartAction(
    cart: List<CartItem>,
    editingOrderId: Long?,
    uiState: PosScreenState,
): () -> Unit {
    val context = LocalContext.current
    val blocked = editingOrderId == null && KitchenBatches.hasActiveSent(cart)
    val message = stringResource(R.string.cart_kitchen_clear_blocked)
    return {
        if (blocked) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        } else {
            uiState.showClearCartConfirmation = true
        }
    }
}

@Composable
private fun KitchenSentItemRow(
    item: CartItem,
    currencySymbol: String,
    onCancelClick: () -> Unit,
) {
    val cancelled = item.isCancelled
    val textColor = if (cancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listOfNotNull(item.product.name, item.variant?.name).joinToString(" / "),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = textColor,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else null,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KitchenBatchBadge(item)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "× ${item.quantity.formatQty()}", fontSize = 12.sp, color = textColor)
                }
            }
            if (!cancelled) {
                Text(
                    text = "${Money.format(item.subtotal)} $currencySymbol",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = PosPrimary,
                )
                IconButton(onClick = onCancelClick) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.cart_kitchen_cancel_action),
                        tint = Red600,
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
    }
}

/** شارة الدفعة: «دفعة N»، أو «إضافة (دفعة N)» من التانية، أو «ملغي». */
@Composable
private fun KitchenBatchBadge(item: CartItem) {
    val label =
        when {
            item.isCancelled -> stringResource(R.string.cart_kitchen_cancelled_badge)
            KitchenBatches.isAddition(item.kitchenBatch) -> stringResource(R.string.cart_kitchen_addition_badge, item.kitchenBatch)
            else -> stringResource(R.string.cart_kitchen_batch_badge, item.kitchenBatch)
        }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (item.isCancelled) Red100 else Amber100,
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (item.isCancelled) Red600 else Amber800,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** تأكيد إلغاء صنف اتبعت للمطبخ: سبب إجباري، والإلغاء بيتسجّل ويتطبع للمطبخ. */
@Composable
private fun KitchenCancelDialog(
    item: CartItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf("") }
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cart_kitchen_cancel_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(
                        R.string.cart_kitchen_cancel_text,
                        item.product.name,
                        item.quantity.formatQty(),
                        item.kitchenBatch,
                    ),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.cart_kitchen_cancel_reason)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = reason.isNotBlank()) {
                Text(stringResource(R.string.cart_kitchen_cancel_confirm), color = Red600)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cart_kitchen_cancel_dismiss)) }
        },
    )
}
