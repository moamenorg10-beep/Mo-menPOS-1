package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.repository.ReorderGroup
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.StockCountDocuments
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.ReorderViewModel
import com.moamen.pos.util.Qty

/** تقرير إعادة الطلب (المرحلة 5ب): الأصناف دون كميتها المفضّلة مجمّعة حسب المورد، وطباعة طلب لكل مورد. */
@Composable
fun ReorderDialog(
    viewModel: ReorderViewModel,
    onDismiss: () -> Unit,
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.load() }

    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("reorder_dialog"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.ro_title), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (groups.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ro_empty),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(groups, key = { it.supplier?.id ?: 0L }) { group -> ReorderGroupCard(group) }
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.ro_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderGroupCard(group: ReorderGroup) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxWidth().testTag("reorder_group")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    stringResource(
                        R.string.ro_group_title,
                        group.supplier?.name ?: stringResource(R.string.ro_no_supplier),
                        group.entries.size,
                    ),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val text = WarehouseDocText.of(context)
                    val table = StockCountDocuments.reorder(group, text)
                    ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table))
                },
                modifier = Modifier.testTag("reorder_print"),
            ) {
                Icon(Icons.Default.Print, contentDescription = stringResource(R.string.ro_print_supplier), tint = PosPrimary)
            }
        }
        group.entries.forEach { entry ->
            Text(
                text =
                    stringResource(
                        R.string.ro_line,
                        entry.item.name,
                        Qty.format(entry.item.stockQuantity, entry.item.unit),
                        Qty.format(entry.required, entry.item.unit),
                    ),
                fontSize = 13.sp,
            )
        }
    }
}
