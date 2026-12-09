package com.moamen.pos.ui.screens.returns

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.util.invoiceNumberLtr

@Suppress("LongParameterList", "LongMethod") // خيارات/تبعيات بقيم افتراضية، واجهة أو كتلة واحدة متسلسلة
@Composable
fun ReturnConfirmDialog(
    order: Order,
    orderItems: List<OrderItem>,
    returnedQuantities: MutableMap<Long, Long>,
    selectedReason: String,
    customReason: String,
    refundMethod: String,
    shouldRestockBOM: Boolean,
    viewModel: ReturnsViewModel,
    onDismiss: () -> Unit,
    onReturnProcessed: (String, Long) -> Unit,
) {
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = { onDismiss() },
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = Rose600,
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.returns_return_confirm_dialog_2, invoiceNumberLtr(order.orderNumber).toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.returns_return_confirm_dialog_4),
                    fontSize = 13.sp,
                    color = Slate700,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.returns_return_confirm_dialog_7, refundMethod.toString()),
                    fontSize = 12.sp,
                    color = Color.Gray,
                )
                Text(
                    text =
                        stringResource(
                            R.string.returns_return_confirm_dialog_5,
                            (
                                if (selectedReason ==
                                    stringResource(
                                        R.string.returns_return_confirm_dialog_1,
                                    )
                                ) {
                                    customReason
                                } else {
                                    selectedReason
                                }
                            ).toString(),
                        ),
                    fontSize = 12.sp,
                    color = Color.Gray,
                )
                if (shouldRestockBOM) {
                    Text(
                        text = stringResource(R.string.returns_return_confirm_dialog_6),
                        fontSize = 12.sp,
                        color = PosSuccess,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    overrideGate.run(setOf(ActionPermission.SALE_RETURN), order.id) {
                        onDismiss()
                        val effectiveReason = if (selectedReason == "أخرى" && customReason.isNotBlank()) customReason else selectedReason

                        val itemsToReturn =
                            orderItems.mapNotNull { item ->
                                returnedQuantities[item.id]
                                    ?.takeIf { it > 0L }
                                    ?.let { quantity -> item to quantity }
                            }

                        viewModel.processReturn(
                            order = order,
                            itemsToReturn = itemsToReturn,
                            reason = effectiveReason,
                            refundMethod = refundMethod,
                            shouldRestockBOM = shouldRestockBOM,
                        ) { success, msg, returnTx, returnItems ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            if (success && returnTx != null) {
                                viewModel.reprintReturnReceipt(returnTx) { receiptText ->
                                    onReturnProcessed(receiptText, returnTx.id)
                                }
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Rose600),
            ) {
                Text(
                    stringResource(R.string.returns_return_confirm_dialog_3),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onDismiss() }) {
                Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        },
    )
}
