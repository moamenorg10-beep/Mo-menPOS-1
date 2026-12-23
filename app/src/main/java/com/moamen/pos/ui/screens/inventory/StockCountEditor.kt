package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.domain.imports.ImportNumbers
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.StockCountDocOptions
import com.moamen.pos.ui.screens.reports.StockCountDocuments
import com.moamen.pos.ui.screens.reports.StockCountSheet
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.screens.reports.WarehouseDocuments
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.CountEvent
import com.moamen.pos.ui.viewmodel.StockCountViewModel
import com.moamen.pos.ui.viewmodel.addAllItems
import com.moamen.pos.ui.viewmodel.addItem
import com.moamen.pos.ui.viewmodel.approve
import com.moamen.pos.ui.viewmodel.removeLine
import com.moamen.pos.ui.viewmodel.scan
import com.moamen.pos.ui.viewmodel.search
import com.moamen.pos.ui.viewmodel.setCounted
import com.moamen.pos.util.Qty

private const val QTY_DECIMALS = 3

/** محرر مستند جرد: حقل مسح متكرر، بحث بالاسم، أسطر قابلة للتعديل، طباعة واعتماد. */
@Suppress("LongMethod")
@Composable
internal fun StockCountEditor(
    viewModel: StockCountViewModel,
    count: StockCount,
    currencySymbol: String,
    scanStatus: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lines by viewModel.lines.collectAsStateWithLifecycle()
    val expected by viewModel.expected.collectAsStateWithLifecycle()
    val draft = count.status == StockCountStatus.DRAFT
    val editable = draft && viewModel.canCount()
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var showApprove by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<StockCountLine?>(null) }
    val showCost = viewModel.canViewCost()

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (editable) {
            ScanInput(viewModel = viewModel, onCamera = { showScanner = true })
            scanStatus?.let {
                Text(
                    text = it,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("stock_count_status"),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (editable) {
                OutlinedButton(onClick = { viewModel.addAllItems() }, modifier = Modifier.testTag("stock_count_add_all")) {
                    Text(stringResource(R.string.sc_add_all), fontSize = 12.sp)
                }
            }
            IconButton(
                onClick = {
                    val text = WarehouseDocText.of(context)
                    val table =
                        StockCountDocuments.stockCount(
                            StockCountSheet(count, lines, expected),
                            text,
                            StockCountDocOptions(currencySymbol, showCost),
                        )
                    val period = text.t(R.string.sc_period_date, WarehouseDocuments.defaultDate(count.countDate))
                    ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table, period))
                },
                modifier = Modifier.testTag("stock_count_print"),
            ) {
                Icon(Icons.Default.Print, contentDescription = stringResource(R.string.sc_print), tint = PosPrimary)
            }
        }
        if (lines.isEmpty()) {
            Text(stringResource(R.string.sc_no_lines), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(lines, key = { it.id }) { line ->
                CountLineRow(line = line, expected = expected[line.itemId] ?: line.expectedQty, onClick = { if (editable) editing = line })
            }
        }
        if (draft && viewModel.canApprove()) {
            Button(
                onClick = { showApprove = true },
                colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("stock_count_approve"),
            ) { Text(stringResource(R.string.sc_approve), color = Color.White) }
        }
    }

    if (showScanner) {
        // الماسح يبقى مفتوحاً بين الأصناف؛ كل مسحة تُعدّ وتظهر نتيجتها فوق الكاميرا
        BarcodeScannerModal(
            onDismiss = { showScanner = false },
            onBarcodeScanned = { code, onResult ->
                viewModel.scan(code) { event ->
                    onResult(event is CountEvent.Scanned, stockCountMessage(context, event).orEmpty())
                }
            },
        )
    }
    editing?.let { line ->
        EditCountedDialog(
            line = line,
            onDismiss = { editing = null },
            onSave = { qty ->
                viewModel.setCounted(line.itemId, qty)
                editing = null
            },
            onRemove = {
                viewModel.removeLine(line.itemId)
                editing = null
            },
        )
    }
    if (showApprove) {
        val counted = lines.count { it.actualQty != null }
        AlertDialog(
            onDismissRequest = { showApprove = false },
            title = { Text(stringResource(R.string.sc_approve_title)) },
            text = { Text(stringResource(R.string.sc_approve_body, counted, lines.size - counted)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showApprove = false
                        viewModel.approve()
                    },
                    modifier = Modifier.testTag("stock_count_approve_confirm"),
                ) { Text(stringResource(R.string.sc_confirm)) }
            },
            dismissButton = { TextButton(onClick = { showApprove = false }) { Text(stringResource(R.string.sc_cancel)) } },
        )
    }
}

/** حقل واحد: Enter يعدّ الباركود، وما يُكتب يبحث بالاسم فتظهر أصناف للإضافة بلمسة. */
@Composable
private fun ScanInput(
    viewModel: StockCountViewModel,
    onCamera: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<StockItem>>(emptyList()) }
    LaunchedEffect(text) { results = viewModel.search(text) }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(stringResource(R.string.sc_scan_field)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions =
            KeyboardActions(
                onDone = {
                    if (text.isNotBlank()) viewModel.scan(text.trim())
                    text = ""
                },
            ),
        trailingIcon = {
            IconButton(onClick = onCamera, modifier = Modifier.testTag("stock_count_camera")) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.sc_scan_camera), tint = PosPrimary)
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("stock_count_scan_input"),
    )
    results.forEach { item ->
        Text(
            text = item.name,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        viewModel.addItem(item.id)
                        text = ""
                    }.padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("stock_count_search_result"),
        )
    }
}

@Composable
private fun CountLineRow(
    line: StockCountLine,
    expected: Long,
    onClick: () -> Unit,
) {
    val actual = line.actualQty
    val diff = actual?.let { it - expected }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("stock_count_line"),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(line.itemName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    stringResource(R.string.sc_line_expected, Qty.format(expected, line.unit)),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text =
                        actual?.let { stringResource(R.string.sc_line_counted, Qty.format(it, line.unit)) }
                            ?: stringResource(R.string.sc_line_not_counted),
                    fontSize = 13.sp,
                )
                if (diff != null && diff != 0L) {
                    val sign = if (diff > 0L) "+" else ""
                    Text(
                        stringResource(R.string.sc_line_diff, sign + Qty.format(diff)),
                        fontSize = 12.sp,
                        color = if (diff > 0L) PosSuccess else PosDanger,
                    )
                }
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun EditCountedDialog(
    line: StockCountLine,
    onDismiss: () -> Unit,
    onSave: (Long?) -> Unit,
    onRemove: () -> Unit,
) {
    var text by remember { mutableStateOf(line.actualQty?.let { Qty.format(it) }.orEmpty()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sc_edit_title, line.itemName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        invalid = false
                    },
                    label = { Text(stringResource(R.string.sc_edit_field, line.unit)) },
                    isError = invalid,
                    supportingText = if (invalid) ({ Text(stringResource(R.string.sc_edit_invalid)) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_count_qty_input"),
                )
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.sc_edit_clear)) }
                TextButton(onClick = onRemove) { Text(stringResource(R.string.sc_edit_remove), color = PosDanger) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val qty = ImportNumbers.scaled(text, QTY_DECIMALS)
                    if (qty == null) invalid = true else onSave(qty)
                },
                modifier = Modifier.testTag("stock_count_qty_save"),
            ) { Text(stringResource(R.string.sc_edit_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.sc_cancel)) } },
    )
}
