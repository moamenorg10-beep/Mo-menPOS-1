package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.CountEvent
import com.moamen.pos.ui.viewmodel.StockCountViewModel
import com.moamen.pos.ui.viewmodel.open

/**
 * شاشة الجرد بملء الشاشة (المرحلة 5أ): قائمة المستندات، وفتح مستند يعرض المحرر.
 * رسائل المسح (نجاح/باركود مجهول) تظهر في سطر الحالة داخل المحرر؛ ما عداها كإشعارات قصيرة.
 */
@Suppress("LongMethod")
@Composable
fun StockCountDialog(
    viewModel: StockCountViewModel,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val openCount by viewModel.openCount.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    var scanStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = stockCountMessage(context, event)
            if (event is CountEvent.Scanned || event is CountEvent.NotFound) {
                scanStatus = message
            } else if (message != null) {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }
    DisposableEffect(viewModel) { onDispose { viewModel.open(null) } }

    val goBack = {
        if (openCount != null) {
            scanStatus = null
            viewModel.open(null)
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = goBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(modifier = Modifier.fillMaxSize().testTag("stock_count_dialog"), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(PosPrimary).padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        IconButton(onClick = goBack, modifier = Modifier.testTag("stock_count_back")) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.sc_back),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = openCount?.countNumber ?: stringResource(R.string.sc_title),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    }
                    val current = openCount
                    if (current == null) {
                        StockCountList(viewModel = viewModel, counts = counts)
                    } else {
                        StockCountEditor(viewModel = viewModel, count = current, currencySymbol = currencySymbol, scanStatus = scanStatus)
                    }
                }
            }
        }
    }
}
