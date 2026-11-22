package com.moamen.pos.ui.screens.suppliers

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.BackupHelper
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    val context = LocalContext.current
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val suppliers by suppliersViewModel.suppliers.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // حالة الشاشة: البحث والحوارات وحقول الإدخال
    val uiState = remember { SuppliersScreenState() }

    val filteredSuppliers =
        remember(suppliers, uiState.searchQuery) {
            if (uiState.searchQuery.isBlank()) {
                suppliers
            } else {
                suppliers.filter {
                    it.name.contains(uiState.searchQuery, ignoreCase = true) ||
                        it.category.contains(uiState.searchQuery, ignoreCase = true) ||
                        it.phone.contains(uiState.searchQuery, ignoreCase = true)
                }
            }
        }

    val totalSupplierDebt =
        remember(suppliers) {
            suppliers.sumOf { it.balance }
        }

    val createCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri: Uri? ->
            val csvContent = uiState.pendingCsvContent
            if (uri != null && csvContent != null) {
                val success = BackupHelper.writeTextToUri(context, uri, csvContent)
                if (success) {
                    Toast.makeText(context, context.getString(R.string.suppliers_screen_2), Toast.LENGTH_SHORT).show()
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
                    dataTransferViewModel.importSuppliersExcel(content) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

    Scaffold(
        topBar = {
            SuppliersTopBar(
                viewModel = viewModel,
                uiState = uiState,
                createCsvLauncher = createCsvLauncher,
                importCsvLauncher = importCsvLauncher,
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { uiState.showAddDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_supplier_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.suppliers_screen_1))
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
            SuppliersSummaryCard(
                suppliers = suppliers,
                totalSupplierDebt = totalSupplierDebt,
                appSettings = appSettings,
            )

            Spacer(modifier = Modifier.height(12.dp))

            SuppliersSearchBar(uiState = uiState)

            Spacer(modifier = Modifier.height(12.dp))

            SuppliersListBody(
                uiState = uiState,
                filteredSuppliers = filteredSuppliers,
                appSettings = appSettings,
            )
        }
    }

    SuppliersDialogsHost(
        viewModel = viewModel,
        uiState = uiState,
        appSettings = appSettings,
    )
}
