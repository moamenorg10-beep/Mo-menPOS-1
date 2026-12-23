package com.moamen.pos.ui.screens.kitchen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.kitchen.KitchenQueue
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTicketKey
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.KitchenDisplayViewModel
import org.koin.androidx.compose.koinViewModel

private const val LARGE_FONT_SCALE = 1.25f
private const val QUEUE_TAB = 0
private const val READY_TAB = 1

/**
 * شاشة التحضير للمطبخ (خطة الطاولات، المرحلة 6): الطلبات المبعوتة بعدّاد وقت متوقع وتلوين، وترتيب بدء، وتعديل وقت الطلب،
 * وتبويب للجاهز. الشاشة بتفضل منوّرة، وبخط كبير افتراضياً (ممكن يتقفل علشان يتّسع أكتر).
 */
@Composable
fun KitchenDisplayScreen(
    onBack: () -> Unit,
    viewModel: KitchenDisplayViewModel = koinViewModel(),
) {
    val loaded by viewModel.tickets.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    var largeText by rememberSaveable { mutableStateOf(true) }
    var editingKey by remember { mutableStateOf<KitchenTicketKey?>(null) }
    val tickets = loaded.orEmpty()

    KeepScreenOn()
    KitchenNewOrderAlert(loaded) { viewModel.isSoundEnabled() }

    val actions =
        KitchenTicketActions(
            onLineStatus = { ticket, line, status -> viewModel.setLineStatus(ticket, line, status) },
            onAllReady = { viewModel.markAllReady(it) },
            onEditTime = { editingKey = it.key },
        )
    val density = LocalDensity.current
    val scale = if (largeText) LARGE_FONT_SCALE else 1f
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
        Scaffold(topBar = { KitchenTopBar(onBack, largeText) { largeText = it } }) { padding ->
            KitchenDisplayBody(tickets, now, actions, Modifier.padding(padding))
        }
    }
    tickets.firstOrNull { it.key == editingKey }?.let { ticket ->
        KitchenOverrideDialog(
            ticket = ticket,
            onSave = {
                viewModel.setPrepOverride(ticket, it)
                editingKey = null
            },
            onDismiss = { editingKey = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KitchenTopBar(
    onBack: () -> Unit,
    largeText: Boolean,
    onLargeText: (Boolean) -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                stringResource(R.string.kitchen_display_title),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("kitchen_back_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.kitchen_display_back),
                    tint = Color.White,
                )
            }
        },
        actions = {
            Text(stringResource(R.string.kitchen_display_larger_text), color = Color.White, fontSize = 14.sp)
            Switch(checked = largeText, onCheckedChange = onLargeText, modifier = Modifier.testTag("kitchen_large_text_switch"))
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}

@Composable
private fun KitchenDisplayBody(
    tickets: List<KitchenTicket>,
    now: Long,
    actions: KitchenTicketActions,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableIntStateOf(QUEUE_TAB) }
    val queue = KitchenQueue.queue(tickets)
    val ready = KitchenQueue.recentlyReady(tickets, now)
    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == QUEUE_TAB,
                onClick = { tab = QUEUE_TAB },
                modifier = Modifier.testTag("kitchen_tab_queue"),
                text = { Text(stringResource(R.string.kitchen_display_tab_queue, queue.size)) },
            )
            Tab(
                selected = tab == READY_TAB,
                onClick = { tab = READY_TAB },
                modifier = Modifier.testTag("kitchen_tab_ready"),
                text = { Text(stringResource(R.string.kitchen_display_tab_ready, ready.size)) },
            )
        }
        val shown = if (tab == QUEUE_TAB) queue else ready
        if (shown.isEmpty()) {
            KitchenEmptyState(isQueue = tab == QUEUE_TAB)
        } else {
            KitchenTicketGrid(shown, now, actions)
        }
    }
}

@Composable
private fun KitchenTicketGrid(
    tickets: List<KitchenTicket>,
    now: Long,
    actions: KitchenTicketActions,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier.fillMaxSize().testTag("kitchen_ticket_grid"),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(tickets, key = { "${it.key.source}_${it.key.id}" }) { ticket ->
            KitchenTicketCard(ticket, now, actions)
        }
    }
}

@Composable
private fun KitchenEmptyState(isQueue: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).testTag("kitchen_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val title = if (isQueue) R.string.kitchen_display_empty_queue else R.string.kitchen_display_empty_ready
        Text(stringResource(title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (isQueue) Text(stringResource(R.string.kitchen_display_empty_hint), fontSize = 14.sp)
    }
}
