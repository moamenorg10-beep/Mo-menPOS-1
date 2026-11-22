package com.moamen.pos.ui.screens.customers

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.BackupHelper
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    val context = LocalContext.current
    val customersViewModel: CustomersViewModel = koinViewModel()
    val customers by customersViewModel.customers.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // حالة الشاشة: البحث والحوارات وحقول الإدخال
    val uiState = remember { CustomersScreenState() }

    val filteredCustomers =
        remember(customers, uiState.searchQuery) {
            if (uiState.searchQuery.isBlank()) {
                customers
            } else {
                customers.filter {
                    it.name.contains(uiState.searchQuery, ignoreCase = true) ||
                        it.phone.contains(uiState.searchQuery, ignoreCase = true) ||
                        it.address.contains(uiState.searchQuery, ignoreCase = true) ||
                        it.notes.contains(uiState.searchQuery, ignoreCase = true)
                }
            }
        }

    val createCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri: Uri? ->
            val csvContent = uiState.pendingCsvContent
            if (uri != null && csvContent != null) {
                val success = BackupHelper.writeTextToUri(context, uri, csvContent)
                if (success) {
                    Toast.makeText(context, context.getString(R.string.customers_screen_2), Toast.LENGTH_SHORT).show()
                }
            }
            uiState.pendingCsvContent = null
        }

    val importCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                val content = BackupHelper.readTextFromUri(context, uri)
                if (!content.isNullOrBlank()) {
                    dataTransferViewModel.importCustomersExcel(content) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

    Scaffold(
        topBar = {
            CustomersTopBar(
                onBack = onBack,
                viewModel = viewModel,
                uiState = uiState,
                createCsvLauncher = createCsvLauncher,
                importCsvLauncher = importCsvLauncher,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { uiState.showAddDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_customer_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.customers_screen_1))
            }
        },
    ) { innerPadding ->
        CustomersListBody(
            innerPadding = innerPadding,
            customers = customers,
            filteredCustomers = filteredCustomers,
            uiState = uiState,
        )
    }

    CustomersDialogsHost(
        viewModel = viewModel,
        customersViewModel = customersViewModel,
        uiState = uiState,
        appSettings = appSettings,
        context = context,
    )
}
