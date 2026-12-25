package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.ArrowDownward
import com.moamen.pos.ui.icons.ArrowUpward
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.Green300
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashDrawerScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val context = LocalContext.current
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val transactions by shiftsViewModel.cashTransactions.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    var showAdjustmentDialog by rememberSaveable { mutableStateOf(false) }
    var adjustmentType by rememberSaveable { mutableStateOf("IN") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var reasonInput by rememberSaveable { mutableStateOf("") }

    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    val currentBalance =
        transactions.fold(0L) { acc, tx ->
            if (tx.type == CashTxType.OUT) acc - tx.amount else acc + tx.amount
        }

    val totalCashSales = transactions.filter { it.type == CashTxType.SALE }.sumOf { it.amount }
    val totalCashOut = transactions.filter { it.type == CashTxType.OUT }.sumOf { it.amount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.cash_drawer_screen_7),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cash_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdjustmentDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("cash_adjust_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cash_drawer_screen_9))
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
        ) {
            // كارت رصيد الصندوق
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PosPrimary),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.cash_drawer_screen_6),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${Money.format(currentBalance)} ${appSettings.currencySymbol}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        color = Color.White,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.cash_drawer_screen_4), color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                            Text(
                                "+${Money.format(totalCashSales)} ${appSettings.currencySymbol}",
                                color = Green300,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.cash_drawer_screen_3), color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                            Text(
                                "-${Money.format(totalCashOut)} ${appSettings.currencySymbol}",
                                color = Red300,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.cash_drawer_screen_10),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(transactions, key = { LazyKeys.cashTx(it.id) }) { tx ->
                    ArabicCashTxRow(
                        tx = tx,
                        formattedTime = sdf.format(Date(tx.timestamp)),
                        currencySymbol = appSettings.currencySymbol,
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }

    if (showAdjustmentDialog) {
        FullScreenWindow(
            onDismissRequest = { showAdjustmentDialog = false },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier =
                        Modifier
                            .fillMaxWidth(0.95f)
                            .widthIn(max = 500.dp)
                            .padding(horizontal = 16.dp, vertical = 24.dp)
                            .imePadding(),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = stringResource(R.string.cash_drawer_screen_8),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = PosPrimary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { adjustmentType = "IN" },
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = if (adjustmentType == "IN") PosSuccess else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    stringResource(R.string.cash_drawer_screen_12),
                                    color = if (adjustmentType == "IN") Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }

                            Button(
                                onClick = { adjustmentType = "OUT" },
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = if (adjustmentType == "OUT") PosDanger else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    stringResource(R.string.cash_drawer_screen_11),
                                    color = if (adjustmentType == "OUT") Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            label = {
                                Text(
                                    stringResource(R.string.cash_drawer_screen_1, appSettings.currencySymbol.toString()),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = reasonInput,
                            onValueChange = { reasonInput = it },
                            label = {
                                Text(
                                    stringResource(R.string.cash_drawer_screen_5),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { showAdjustmentDialog = false }) {
                                Text(
                                    stringResource(R.string.common_cancel),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (amountInput.isInvalidNumber()) {
                                        Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                                        return@Button
                                    }
                                    val amt = amountInput.toInputDouble() ?: 0.0
                                    if (amt.isFinite() && amt > 0 && !isSaving) {
                                        overrideGate.run(setOf(ActionPermission.CASH_MOVEMENT)) {
                                            isSaving = true
                                            shiftsViewModel.addCashAdjustment(
                                                type = adjustmentType,
                                                amount = amt,
                                                reason = reasonInput.ifBlank { if (adjustmentType == "IN") "توريد نقد" else "صرف نقد" },
                                            ) { success, message ->
                                                isSaving = false
                                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                                if (success) {
                                                    showAdjustmentDialog = false
                                                    amountInput = ""
                                                    reasonInput = ""
                                                }
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            ) {
                                Text(
                                    stringResource(R.string.cash_drawer_screen_2),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArabicCashTxRow(
    tx: CashTransaction,
    formattedTime: String,
    currencySymbol: String = "ج.م",
) {
    val isIncoming = tx.type == CashTxType.IN || tx.type == CashTxType.SALE
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isIncoming) PosSuccess.copy(alpha = 0.15f) else PosDanger.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = if (isIncoming) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = tx.type,
                        tint = if (isIncoming) PosSuccess else PosDanger,
                        modifier = Modifier.padding(8.dp),
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = tx.reason,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$formattedTime • ${if (tx.type == CashTxType.SALE) {
                            "مبيعات كاش"
                        } else if (tx.type == CashTxType.IN) {
                            "قبض"
                        } else {
                            "صرف"
                        }}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "${if (isIncoming) "+" else "-"}${Money.format(tx.amount)} $currencySymbol",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isIncoming) PosSuccess else PosDanger,
            )
        }
    }
}
