package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Expense
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val expenses by shiftsViewModel.expenses.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }
    var isSavingExpense by rememberSaveable { mutableStateOf(false) }
    var isDeletingExpense by rememberSaveable { mutableStateOf(false) }

    var titleInput by rememberSaveable { mutableStateOf("") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var categoryInput by rememberSaveable { mutableStateOf("مستلزمات وتعبئة") }
    var notesInput by rememberSaveable { mutableStateOf("") }

    val sdf = remember { AppDateFormatter("yyyy/MM/dd", Locale.forLanguageTag("ar")) }
    val totalExpense = expenses.sumOf { it.amount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.expenses_screen_7),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("expenses_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = PosDanger,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_expense_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.expenses_screen_8))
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.expenses_screen_6),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${Money.format(totalExpense)} ${appSettings.currencySymbol}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = PosDanger,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PosDanger.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = stringResource(R.string.expenses_screen_4, expenses.size),
                            color = PosDanger,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.expenses_screen_14),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (expenses.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.expenses_screen_15), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(expenses, key = { LazyKeys.expense(it.id) }) { exp ->
                        ArabicExpenseRow(
                            expense = exp,
                            dateStr = sdf.format(Date(exp.date)),
                            currencySymbol = appSettings.currencySymbol,
                            onDelete = {
                                isDeletingExpense = false
                                expenseToDelete = exp
                            },
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }

    expenseToDelete?.let { exp ->
        AlertDialog(
            onDismissRequest = { expenseToDelete = null },
            title = { Text(stringResource(R.string.expenses_screen_10), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(
                        R.string.expenses_delete_confirm_message,
                        exp.title,
                        Money.format(exp.amount),
                        appSettings.currencySymbol,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isDeletingExpense) return@Button
                        isDeletingExpense = true
                        shiftsViewModel.deleteExpense(exp.id) { success ->
                            val msgRes = if (success) R.string.expenses_deleted_success else R.string.expenses_delete_failed
                            Toast.makeText(context, resources.getString(msgRes), Toast.LENGTH_SHORT).show()
                            isDeletingExpense = false
                            if (success) expenseToDelete = null
                        }
                    },
                    enabled = !isDeletingExpense,
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                ) { Text(stringResource(if (isDeletingExpense) R.string.expenses_deleting else R.string.expenses_screen_13), color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { expenseToDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showAddDialog) {
        FullScreenWindow(
            onDismissRequest = { showAddDialog = false },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(16.dp)
                            .imePadding(),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = stringResource(R.string.expenses_screen_11),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = PosPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text(stringResource(R.string.expenses_screen_9), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            maxLines = 1,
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

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it },
                                label = { Text(stringResource(R.string.cash_drawer_screen_1, appSettings.currencySymbol), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                maxLines = 1,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PosPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                            )

                            OutlinedTextField(
                                value = categoryInput,
                                onValueChange = { categoryInput = it },
                                label = { Text(stringResource(R.string.common_8), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                maxLines = 1,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PosPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text(stringResource(R.string.expenses_screen_2), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            maxLines = 1,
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
                            TextButton(onClick = { showAddDialog = false }) {
                                Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (isSavingExpense) return@Button
                                    if (amountInput.isInvalidNumber()) {
                                        Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                                        return@Button
                                    }
                                    val amt = amountInput.toInputDouble() ?: 0.0
                                    if (appSettings.requireExpenseNotes && notesInput.isBlank()) {
                                        Toast.makeText(context, resources.getString(R.string.expenses_notes_required), Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (titleInput.isNotBlank() && amt.isFinite() && amt > 0) {
                                        isSavingExpense = true
                                        shiftsViewModel.addExpense(
                                            title = titleInput.trim(),
                                            amount = amt,
                                            category = categoryInput.trim().ifBlank { "مصروفات عامة" },
                                            notes = notesInput.trim(),
                                        ) { success, message ->
                                            isSavingExpense = false
                                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                            if (success) {
                                                showAddDialog = false
                                                titleInput = ""
                                                amountInput = ""
                                                notesInput = ""
                                            }
                                        }
                                    }
                                },
                                enabled = !isSavingExpense,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                            ) {
                                Text(stringResource(if (isSavingExpense) R.string.expenses_saving else R.string.common_save), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArabicExpenseRow(
    expense: Expense,
    dateStr: String,
    currencySymbol: String = "ج.م",
    onDelete: () -> Unit = {},
) {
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
                    .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${expense.category} • ${dateStr.asLtr()} ${if (expense.notes.isNotBlank()) "• ${expense.notes}" else ""}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "-${Money.format(expense.amount)} $currencySymbol",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PosDanger,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.expenses_screen_13),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
