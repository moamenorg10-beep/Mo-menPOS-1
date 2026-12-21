package com.moamen.pos.ui.screens.pos

import android.widget.Toast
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.TableDef
import com.moamen.pos.data.model.TableMapRules
import com.moamen.pos.data.model.TableNumberOutcome
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.data.model.TableSlot
import com.moamen.pos.data.model.TableStatus
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.TableMapStore

/**
 * خريطة الطاولات: كل طاولة بشكلها الهندسي (من غير كراسي) ولونها يدل على حالتها: أخضر فاضية، أصفر محجوزة،
 * أحمر مشغولة وعليها إجمالي الطلب المفتوح بدل الكلام. الطلب المفتوح (الفاتورة المعلقة) هو اللي بيحدد «مشغولة».
 *
 * - طاولة خضرا: ضغطة = تتحدد للطلب الحالي (ويتحوّل لصالة). ضغطة مطوّلة = تتحجز.
 * - طاولة صفرا: نافذة فيها فتح الطاولة للطلب أو إلغاء الحجز.
 * - طاولة حمرا: بتسترجع طلبها المفتوح وتفتح السلة (زي «استرجاع ومتابعة» في الفواتير المعلّقة).
 * - «تعديل الخارطة»: إضافة وتعديل وحذف الطاولات (محفوظة على الجهاز في [TableMapStore]).
 */
@Composable
internal fun TableMapDialog(
    viewModel: PosViewModel,
    heldInvoices: List<HeldInvoiceWithDetails>,
    currencySymbol: String,
    onOpenCart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val currentTable by viewModel.tableNumber.collectAsStateWithLifecycle()
    var defs by remember { mutableStateOf(TableMapStore.load(context)) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editorSlot by remember { mutableStateOf<TableSlot?>(null) }
    var reservedSlot by remember { mutableStateOf<TableSlot?>(null) }
    var failure by remember { mutableStateOf<Pair<TableNumberOutcome, String>?>(null) }

    val slots = remember(defs, heldInvoices) { TableMapRules.buildSlots(defs, heldInvoices) }
    val counts = remember(slots) { TableMapRules.counts(slots) }
    val selectedNumber = currentTable?.let(TableNumbers::canonical)

    fun persist(updated: List<TableDef>) {
        defs = TableMapStore.save(context, updated)
    }

    fun setReserved(
        number: String,
        reserved: Boolean,
    ) = persist(defs.map { if (it.number == number) it.copy(reserved = reserved) else it })

    fun selectForOrder(slot: TableSlot) {
        val outcome = viewModel.setTableNumber(slot.number)
        if (outcome == TableNumberOutcome.OK) {
            viewModel.setOrderType(OrderType.DINE_IN)
            if (slot.def.reserved) setReserved(slot.number, reserved = false)
            Toast.makeText(context, context.getString(R.string.table_map_selected_toast, slot.number), Toast.LENGTH_SHORT).show()
            onDismiss()
        } else {
            failure = outcome to slot.number
        }
    }

    fun openOrder(slot: TableSlot) {
        val order = slot.openOrder ?: return
        viewModel.restoreHeldInvoice(order, autoHoldCurrentCartFirst = true) {
            onDismiss()
            onOpenCart()
        }
    }

    fun onTileClick(slot: TableSlot) {
        failure = null
        when {
            editMode -> editorSlot = slot
            slot.status == TableStatus.FREE -> selectForOrder(slot)
            slot.status == TableStatus.RESERVED -> reservedSlot = slot
            else -> openOrder(slot)
        }
    }

    ResponsiveDialog(onDismissRequest = onDismiss, maxWidth = 760.dp) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("table_map_dialog"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(UiSpacing.medium)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.table_map_title),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { editMode = !editMode }, modifier = Modifier.testTag("table_map_edit_toggle")) {
                            Text(stringResource(if (editMode) R.string.table_map_edit_done else R.string.table_map_edit))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.table_map_close))
                        }
                    }
                    TableMapLegend(counts)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(if (editMode) R.string.table_map_edit_hint else R.string.table_map_hint),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    failure?.let { (outcome, table) ->
                        tableOutcomeMessage(outcome, table)?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    }
                    if (editMode && slots.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(onClick = { adding = true }, modifier = Modifier.testTag("table_map_add")) {
                            Text(stringResource(R.string.table_map_add))
                        }
                    }
                    Spacer(modifier = Modifier.height(UiSpacing.small))

                    if (slots.isEmpty()) {
                        TableMapEmptyState(
                            onAdd = {
                                editMode = true
                                adding = true
                            },
                            onGenerate = { persist(TableMapRules.generate(defs)) },
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        ) {
                            items(slots, key = { "table_${it.number}" }) { slot ->
                                val selected = selectedNumber == slot.number
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Box(modifier = Modifier.height(120.dp), contentAlignment = Alignment.Center) {
                                        TableTile(
                                            number = slot.number,
                                            shape = slot.def.shape,
                                            seats = slot.def.seats,
                                            status = slot.status,
                                            amountText = slot.orderTotal?.let { "${Money.format(it)} $currencySymbol" },
                                            selected = selected,
                                            onClick = { onTileClick(slot) },
                                            onLongClick =
                                                if (!editMode && slot.status == TableStatus.FREE) {
                                                    { setReserved(slot.number, reserved = true) }
                                                } else {
                                                    null
                                                },
                                        )
                                    }
                                    if (selected) {
                                        Text(
                                            text = stringResource(R.string.table_map_current),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosPrimary,
                                        )
                                    } else if (slot.onMap) {
                                        Text(
                                            stringResource(R.string.table_map_seats, slot.def.seats),
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reservedSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { reservedSlot = null },
            title = { Text(stringResource(R.string.table_map_reserved_title, slot.number), fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(
                    onClick = {
                        reservedSlot = null
                        selectForOrder(slot)
                    },
                ) { Text(stringResource(R.string.table_map_reserved_open)) }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            setReserved(slot.number, reserved = false)
                            reservedSlot = null
                        },
                    ) { Text(stringResource(R.string.table_map_reserved_cancel)) }
                    TextButton(onClick = { reservedSlot = null }) { Text(stringResource(R.string.table_map_reserved_back)) }
                }
            },
        )
    }

    val editing = editorSlot
    if (adding || editing != null) {
        val replacing = editing?.takeIf { it.onMap }?.number
        TableEditorDialog(
            initial = editing?.def ?: TableDef(number = TableMapRules.nextNumber(defs)),
            replacing = replacing,
            existing = defs,
            locked = editing?.status == TableStatus.OCCUPIED,
            onSave = { saved ->
                persist(TableMapRules.upsert(defs, saved, replacing))
                adding = false
                editorSlot = null
            },
            onDelete = {
                persist(TableMapRules.remove(defs, editing?.number.orEmpty()))
                adding = false
                editorSlot = null
            },
            onDismiss = {
                adding = false
                editorSlot = null
            },
        )
    }
}

/** مفتاح الألوان مع عدد الطاولات في كل حالة (اللون هو الأساس، والكلام هنا للمفتاح بس). */
@Composable
private fun TableMapLegend(counts: Map<TableStatus, Int>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(TableStatus.FREE, stringResource(R.string.table_map_legend_free, counts[TableStatus.FREE] ?: 0))
        LegendItem(TableStatus.RESERVED, stringResource(R.string.table_map_legend_reserved, counts[TableStatus.RESERVED] ?: 0))
        LegendItem(TableStatus.OCCUPIED, stringResource(R.string.table_map_legend_occupied, counts[TableStatus.OCCUPIED] ?: 0))
    }
}

@Composable
private fun LegendItem(
    status: TableStatus,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(12.dp).background(tableFillColor(status), CircleShape))
        Spacer(modifier = Modifier.size(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** أول مرة: مفيش طاولات على الخريطة ولا طلبات مفتوحة، فبنعرض بداية سريعة. */
@Composable
private fun TableMapEmptyState(
    onAdd: () -> Unit,
    onGenerate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = UiSpacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.table_map_empty_title), fontWeight = FontWeight.Bold)
        Text(
            text = stringResource(R.string.table_map_empty_desc),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onGenerate, modifier = Modifier.testTag("table_map_generate")) {
            Text(stringResource(R.string.table_map_generate, TableMapRules.QUICK_GENERATE_COUNT))
        }
        OutlinedButton(onClick = onAdd) { Text(stringResource(R.string.table_map_add)) }
    }
}
