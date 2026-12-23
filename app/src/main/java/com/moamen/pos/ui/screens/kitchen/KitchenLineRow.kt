@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.kitchen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.domain.kitchen.KitchenLine
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTimer
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Slate500
import com.moamen.pos.util.formatQty

/** سطر واحد في كارت الطلب: الكمية والاسم، الإضافات والملاحظة، تلميح البدء، وأزرار الحالة. */
@Composable
fun KitchenLineRow(
    ticket: KitchenTicket,
    line: KitchenLine,
    onLineStatus: (KitchenTicket, KitchenLine, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        KitchenLineTitle(line)
        val separator = stringResource(R.string.kitchen_display_list_separator)
        val details = listOfNotNull(line.addons.joinToString(separator).ifEmpty { null }, line.note.ifEmpty { null })
        if (details.isNotEmpty()) Text(details.joinToString(" - "), fontSize = 14.sp, color = Slate500)
        if (line.cancelled) return@Column
        KitchenStartHint(ticket, line)
        KitchenLineButtons(ticket, line, onLineStatus)
    }
}

@Composable
private fun KitchenLineTitle(line: KitchenLine) {
    val name = if (line.variantName.isBlank()) line.productName else "${line.productName} (${line.variantName})"
    val color = if (line.isReady) PosSuccess else MaterialTheme.colorScheme.onSurface
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "${line.quantity.formatQty()} × $name",
            modifier = Modifier.weight(1f),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            textDecoration = if (line.cancelled) TextDecoration.LineThrough else null,
        )
        if (line.cancelled) {
            Text(stringResource(R.string.kitchen_display_cancelled), color = PosDanger, fontSize = 13.sp)
        } else if (line.isAddition) {
            Text(stringResource(R.string.kitchen_display_addition), color = PosDanger, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** «ابدأ دلوقتي» للأطول و«ابدأ بعد ...» للأقصر، لما يكون في الطلب أكتر من صنف بوقت. */
@Composable
private fun KitchenStartHint(
    ticket: KitchenTicket,
    line: KitchenLine,
) {
    val delay = KitchenTimer.startDelaySeconds(ticket, line)
    val timedLines = ticket.lines.count { !it.cancelled && !it.isReady && it.prepSeconds != null }
    if (line.status != KitchenItemStatus.NEW || delay == null || timedLines < 2) return
    val text =
        if (delay == 0) {
            stringResource(R.string.kitchen_display_start_now)
        } else {
            stringResource(R.string.kitchen_display_start_after, KitchenTimer.formatClock(delay.toLong()))
        }
    Text(text, fontSize = 13.sp, color = Slate500)
}

@Composable
private fun KitchenLineButtons(
    ticket: KitchenTicket,
    line: KitchenLine,
    onLineStatus: (KitchenTicket, KitchenLine, String) -> Unit,
) {
    val tag = "${ticket.key.source}_${ticket.key.id}_${line.productId}_${line.batch}"
    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (line.status) {
            KitchenItemStatus.NEW -> {
                OutlinedButton(
                    onClick = { onLineStatus(ticket, line, KitchenItemStatus.PREPARING) },
                    modifier = Modifier.testTag("kitchen_start_$tag"),
                ) { Text(stringResource(R.string.kitchen_display_action_start)) }
            }

            KitchenItemStatus.READY -> {
                OutlinedButton(
                    onClick = { onLineStatus(ticket, line, KitchenItemStatus.PREPARING) },
                    modifier = Modifier.testTag("kitchen_undo_$tag"),
                ) { Text(stringResource(R.string.kitchen_display_action_undo)) }
            }
        }
        if (!line.isReady) {
            Button(
                onClick = { onLineStatus(ticket, line, KitchenItemStatus.READY) },
                modifier = Modifier.testTag("kitchen_ready_$tag"),
            ) { Text(stringResource(R.string.kitchen_display_action_ready)) }
        }
    }
}
