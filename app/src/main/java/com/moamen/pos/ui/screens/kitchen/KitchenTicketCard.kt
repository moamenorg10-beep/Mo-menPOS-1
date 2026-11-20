package com.moamen.pos.ui.screens.kitchen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.kitchen.KitchenDisplayRules
import com.moamen.pos.domain.kitchen.KitchenLine
import com.moamen.pos.domain.kitchen.KitchenQueue
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTimer
import com.moamen.pos.domain.kitchen.KitchenTimerLevel
import com.moamen.pos.ui.theme.PosSuccess

/** الإجراءات اللي كارت الطلب بيطلبها من الشاشة. */
data class KitchenTicketActions(
    val onLineStatus: (KitchenTicket, KitchenLine, String) -> Unit,
    val onAllReady: (KitchenTicket) -> Unit,
    val onEditTime: (KitchenTicket) -> Unit,
)

/** كارت طلب واحد: رأس بالعنوان والعدّاد، وأسطر الطلب بترتيب البدء، وأزرار الإجراءات. */
@Composable
fun KitchenTicketCard(
    ticket: KitchenTicket,
    now: Long,
    actions: KitchenTicketActions,
    modifier: Modifier = Modifier,
) {
    val level = KitchenTimer.level(ticket, now)
    val accent = kitchenTimerColor(level)
    Card(
        modifier = modifier.testTag("kitchen_ticket_${ticket.key.source}_${ticket.key.id}"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (level == KitchenTimerLevel.NONE) 1.dp else 3.dp, accent),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column {
            KitchenTicketHeader(ticket, now, level)
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KitchenQueue.displayOrder(ticket).forEachIndexed { index, line ->
                    if (index > 0) HorizontalDivider()
                    KitchenLineRow(ticket, line, actions.onLineStatus)
                }
                KitchenTicketFooter(ticket, actions)
            }
        }
    }
}

@Composable
private fun KitchenTicketHeader(
    ticket: KitchenTicket,
    now: Long,
    level: KitchenTimerLevel,
) {
    val accent = kitchenTimerColor(level)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(kitchenOrderTypeColor(ticket.orderType))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(kitchenTicketTitle(ticket), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${kitchenOrderTypeLabel(ticket.orderType)} · ${kitchenSourceLabel(ticket.key.source)}",
                color = Color.White,
                fontSize = 13.sp,
            )
        }
        if (KitchenDisplayRules.isInQueue(ticket)) KitchenTimerBadge(ticket, now, accent)
    }
}

@Composable
private fun KitchenTimerBadge(
    ticket: KitchenTicket,
    now: Long,
    color: Color,
) {
    val remaining = KitchenTimer.remainingSeconds(ticket, now)
    val seconds = remaining ?: KitchenTimer.elapsedSeconds(ticket, now) ?: 0L
    val expected = KitchenTimer.expectedSeconds(ticket)
    Column(
        modifier =
            Modifier
                .background(Color.White, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("kitchen_timer_${ticket.key.source}_${ticket.key.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(KitchenTimer.formatClock(seconds), color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        val caption =
            when {
                expected == null -> stringResource(R.string.kitchen_display_no_expected)
                seconds < 0L -> stringResource(R.string.kitchen_display_late, KitchenTimer.formatClock(-seconds))
                else -> stringResource(R.string.kitchen_display_expected, KitchenTimer.formatClock(expected.toLong()))
            }
        Text(caption, color = color, fontSize = 12.sp)
    }
}

@Composable
private fun KitchenTicketFooter(
    ticket: KitchenTicket,
    actions: KitchenTicketActions,
) {
    if (!KitchenDisplayRules.isInQueue(ticket)) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { actions.onAllReady(ticket) },
            modifier = Modifier.weight(1f).testTag("kitchen_all_ready_${ticket.key.source}_${ticket.key.id}"),
            colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
        ) {
            Text(stringResource(R.string.kitchen_display_action_all_ready))
        }
        OutlinedButton(
            onClick = { actions.onEditTime(ticket) },
            modifier = Modifier.testTag("kitchen_edit_time_${ticket.key.source}_${ticket.key.id}"),
        ) {
            Text(stringResource(R.string.kitchen_display_action_edit_time))
        }
    }
}
