package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.PauseCircle
import com.moamen.pos.ui.icons.PlayArrow
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Slate200
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.formatQty
import java.util.Date
import java.util.Locale

// منقول حرفياً من PosScreen.kt (خطة التقسيم، الخطوة 2.5) بلا أي تغيير في الأجسام أو التواقيع.

@Composable
fun HoldInvoiceNoteDialog(
    cartCount: Int,
    cartTotal: Long,
    currencySymbol: String,
    onConfirmHold: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var noteInput by rememberSaveable { mutableStateOf("") }

    ResponsiveDialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(UiSpacing.medium)
                        .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PauseCircle, contentDescription = null, tint = PosPrimary)
                    Spacer(modifier = Modifier.width(UiSpacing.small))
                    Text("تعليق الفاتورة الحالية ⏸️", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(UiSpacing.small))
                Text(
                    text = "سيتم حفظ $cartCount صنف بقيمة ${Money.format(cartTotal)} $currencySymbol وتفريغ الشاشة لكتابة فاتورة جديدة.",
                    fontSize = 13.sp,
                    color = Color.DarkGray,
                )
                Spacer(modifier = Modifier.height(UiSpacing.mediumSmall))
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("ملاحظة أو رقم الطاولة / اسم العميل (اختياري)") },
                    placeholder = { Text("مثال: طاولة 4، عميل التلفون، طلب محلي...") },
                    singleLine = true,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("hold_note_input"),
                )
                Spacer(modifier = Modifier.height(UiSpacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onConfirmHold(noteInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        modifier = Modifier.weight(1f).testTag("confirm_hold_button"),
                    ) {
                        Text("تأكيد تعليق الفاتورة ⏸️")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("إلغاء")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeldInvoicesModalSheet(
    heldInvoices: List<HeldInvoiceWithDetails>,
    currencySymbol: String,
    onRestore: (HeldInvoiceWithDetails) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
    showTableNumbers: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFormat = remember { AppDateFormatter("hh:mm a", Locale.forLanguageTag("ar")) }
    val dateFormat = remember { AppDateFormatter("dd/MM/yyyy", Locale.US) }
    var pendingDeleteInvoiceId by remember { mutableStateOf<Long?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp)
                        .testTag("held_invoices_modal"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PauseCircle, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الفواتير المعلقة (${heldInvoices.size}) 📋",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (heldInvoices.isEmpty()) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PauseCircle, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("لا توجد فواتير معلقة حالياً", color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("يمكنك تعليق أي فاتورة من سلة المشتريات والعودة إليها لاحقاً", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                    ) {
                        items(heldInvoices, key = { LazyKeys.heldInvoice(it.heldInvoice.id) }) { itemDetails ->
                            val held = itemDetails.heldInvoice
                            val formattedTime =
                                try {
                                    timeFormat.format(Date(held.createdAt))
                                } catch (e: java.time.DateTimeException) {
                                    AppLog.w("PosScreen", "Could not format held invoice time", e)
                                    ""
                                }
                            val formattedDate =
                                try {
                                    dateFormat.format(Date(held.createdAt))
                                } catch (e: java.time.DateTimeException) {
                                    AppLog.w("PosScreen", "Could not format held invoice date", e)
                                    ""
                                }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = PosPrimary.copy(alpha = 0.15f),
                                            ) {
                                                Text(
                                                    text = held.referenceNote.ifBlank { "فاتورة معلقة #${held.id}" },
                                                    fontWeight = FontWeight.Bold,
                                                    color = PosPrimary,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            val tableLabel = if (showTableNumbers) held.tableNumber else null
                                            if (tableLabel != null) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Amber100) {
                                                    Text(
                                                        text = stringResource(R.string.cart_table_value, tableLabel),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Amber700,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            val typeLabel =
                                                when (held.orderType) {
                                                    OrderType.DELIVERY -> "دليفري 🛵"
                                                    OrderType.TAKEAWAY -> "سفري 🥡"
                                                    else -> "صالة 🍽️"
                                                }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Amber100,
                                            ) {
                                                Text(
                                                    text = typeLabel,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Amber700,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }

                                        Text(
                                            text = "${formattedTime.asLtr()} • ${formattedDate.asLtr()}",
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    if (held.customerName.isNotBlank() && held.customerName != "عميل نقدي عام") {
                                        Text("العميل: ${held.customerName} (${held.customerPhone})", fontSize = 12.sp, color = Slate700)
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }

                                    val itemsSummary = itemDetails.cartItems.joinToString("، ") { "${it.quantity.formatQty()}x ${it.product.name}" }
                                    Text(
                                        text = "الأصناف (${itemDetails.totalItemsCount}): $itemsSummary",
                                        fontSize = 12.sp,
                                        color = Slate600,
                                        maxLines = 2,
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    HorizontalDivider(color = Slate200)
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("المبلغ الإجمالي:", fontSize = 11.sp, color = Color.Gray)
                                            Text(
                                                text = "${Money.format(itemDetails.totalAmount)} $currencySymbol",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = PosSuccess,
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { pendingDeleteInvoiceId = held.id },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Red600),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Red300),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("حذف", fontSize = 12.sp)
                                            }

                                            Button(
                                                onClick = { onRestore(itemDetails) },
                                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "استرجاع", modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("استرجاع ومتابعة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteInvoiceId?.let { heldId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteInvoiceId = null },
            title = { Text("حذف الفاتورة المعلقة؟") },
            text = { Text("لن تظهر هذه الفاتورة ضمن الفواتير المعلقة بعد الحذف، ولا يمكن التراجع عن هذا الإجراء.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(heldId)
                        pendingDeleteInvoiceId = null
                    },
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteInvoiceId = null }) { Text("إلغاء") }
            },
        )
    }
}
