package com.moamen.pos.ui.screens.printer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Category
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintJobRecord
import com.moamen.pos.util.PrintJobStatus
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrintRoutingTable
import com.moamen.pos.util.PrintStation
import java.util.Locale

/**
 * أقسام التوجيه والطابور اللي بتتحط تحت محطات تبويب «المحطات» (المرحلة 2): جدول توجيه نوع المستند إلى محطة،
 * وتوجيه بون التحضير حسب التصنيف، وزر الاحتياطي، وطابور الطباعة بإعادة الطباعة.
 * كل تعديل بيتحفظ فوراً عن طريق المستدعي ([onTableChange]).
 */
internal fun LazyListScope.printRoutingItems(
    stations: List<PrintStation>,
    defaultLabel: String,
    followKitchenLabel: String,
    table: PrintRoutingTable,
    categories: List<Category>,
    warehouseEnabled: Boolean,
    onTableChange: (PrintRoutingTable) -> Unit,
) {
    fun labelOf(station: PrintStation) = station.name.ifBlank { defaultLabel }

    fun optionsFor(docType: PrintDocType): List<Pair<String?, String>> = stations.filter { PrintRouter.canUse(docType, it) }.map { it.id to labelOf(it) }

    // بون التحضير حسب التصنيف: محطات حرارية بس (A4 للتقارير)
    val categoryOptions: List<Pair<String?, String>> =
        listOf<Pair<String?, String>>(null to followKitchenLabel) + optionsFor(PrintDocType.KITCHEN_TICKET)

    item {
        Column {
            SectionTitle(stringResource(R.string.printer_routing_header))
            Text(
                text = stringResource(R.string.printer_routing_docs_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    // «مستندات المخزن» بتظهر بس لما زر «طباعة مستندات المخزن» مفعّل (المرحلة 8)
    items(PrintDocType.entries.filter { warehouseEnabled || it != PrintDocType.INVENTORY_DOC }, key = { "doc_" + it.name }) { docType ->
        val selected = stations.firstOrNull { it.id == table.docRoutes[docType] }?.let(::labelOf) ?: defaultLabel
        RoutingRow(
            title = docTypeLabel(docType),
            selectedLabel = selected,
            options = optionsFor(docType),
            tag = "route_doc_" + docType.name,
            onSelect = { id -> onTableChange(table.withDocRoute(docType, id ?: PrintStation.DEFAULT_ID)) },
        )
    }

    item {
        Column {
            SectionTitle(stringResource(R.string.printer_routing_categories_header))
            Text(
                text = stringResource(R.string.printer_routing_categories_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (categories.isEmpty()) {
        item {
            Text(
                text = stringResource(R.string.printer_routing_categories_empty),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(categories, key = { "cat_" + it.id }) { category ->
        val selected =
            table.categoryRoutes[category.id]
                ?.let { id -> stations.firstOrNull { it.id == id } }
                ?.let(::labelOf)
                ?: followKitchenLabel
        RoutingRow(
            title = category.name,
            selectedLabel = selected,
            options = categoryOptions,
            tag = "route_category_" + category.id,
            onSelect = { id -> onTableChange(table.withCategoryRoute(category.id, id)) },
        )
    }

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.printer_routing_fallback_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.printer_routing_fallback_hint),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = table.fallbackToDefault,
                onCheckedChange = { onTableChange(table.copy(fallbackToDefault = it)) },
                modifier = Modifier.testTag("routing_fallback_switch"),
            )
        }
    }
}

/** طابور الطباعة: المستندات الفاشلة (بإعادة طباعة وتجاهل) والتمّت الأخيرة. */
internal fun LazyListScope.printQueueItems(
    jobs: List<PrintJobRecord>,
    defaultLabel: String,
    retryingId: String?,
    onRetry: (PrintJobRecord) -> Unit,
    onDiscard: (PrintJobRecord) -> Unit,
) {
    item { SectionTitle(stringResource(R.string.printer_queue_header)) }
    if (jobs.isEmpty()) {
        item {
            Text(
                text = stringResource(R.string.printer_queue_empty),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("queue_empty_text"),
            )
        }
    }
    items(jobs, key = { "job_" + it.id }) { job ->
        QueueJobCard(
            job = job,
            stationLabel = job.stationName.ifBlank { defaultLabel },
            retrying = retryingId == job.id,
            onRetry = { onRetry(job) },
            onDiscard = { onDiscard(job) },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun docTypeLabel(docType: PrintDocType): String =
    stringResource(
        when (docType) {
            PrintDocType.CUSTOMER_RECEIPT -> R.string.printer_doc_customer_receipt
            PrintDocType.KITCHEN_TICKET -> R.string.printer_doc_kitchen_ticket
            PrintDocType.BARCODE_LABEL -> R.string.printer_doc_barcode_label
            PrintDocType.REPORT -> R.string.printer_doc_report
            PrintDocType.INVENTORY_DOC -> R.string.printer_doc_inventory
        },
    )

@Composable
private fun RoutingRow(
    title: String,
    selectedLabel: String,
    options: List<Pair<String?, String>>,
    tag: String,
    onSelect: (String?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Column {
            TextButton(onClick = { expanded = true }, modifier = Modifier.testTag(tag)) {
                Text(text = "$selectedLabel ▾", fontSize = 13.sp, color = PosPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (id, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            onSelect(id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueJobCard(
    job: PrintJobRecord,
    stationLabel: String,
    retrying: Boolean,
    onRetry: () -> Unit,
    onDiscard: () -> Unit,
) {
    val failed = job.status == PrintJobStatus.FAILED
    val statusText =
        when {
            failed -> stringResource(R.string.printer_queue_status_failed)
            job.viaFallback -> stringResource(R.string.printer_queue_status_fallback)
            else -> stringResource(R.string.printer_queue_status_done)
        }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.printer_queue_job_title, docTypeLabel(job.docType), stationLabel),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = statusText + " • " + AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US).format(job.createdAt),
                fontSize = 12.sp,
                color = if (failed) PosDanger else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (failed && job.error.isNotBlank()) {
                Text(text = job.error, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (failed) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRetry, enabled = !retrying, modifier = Modifier.testTag("queue_retry_" + job.id)) {
                        Text(stringResource(R.string.printer_queue_retry), color = PosPrimary)
                    }
                    TextButton(onClick = onDiscard, enabled = !retrying, modifier = Modifier.testTag("queue_discard_" + job.id)) {
                        Text(stringResource(R.string.printer_queue_discard), color = PosDanger)
                    }
                }
            }
        }
    }
}
