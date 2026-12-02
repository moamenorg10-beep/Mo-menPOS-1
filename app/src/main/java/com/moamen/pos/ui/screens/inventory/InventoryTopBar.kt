package com.moamen.pos.ui.screens.inventory

import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.FileDownload
import com.moamen.pos.ui.icons.FileUpload
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryTopBar(
    inventoryViewModel: InventoryViewModel,
    uiState: InventoryScreenState,
    appSettings: AppSettings,
    features: FeatureGate,
    onBack: () -> Unit,
    createCsvLauncher: ManagedActivityResultLauncher<String, Uri?>,
    importCsvLauncher: ManagedActivityResultLauncher<Array<String>, Uri?>,
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.inventory_top_bar_1),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("inventory_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        actions = {
            IconButton(
                onClick = {
                    val to = System.currentTimeMillis()
                    val from = to - 30L * 24L * 60L * 60L * 1000L
                    inventoryViewModel.loadWasteRows(from, to) { rows ->
                        uiState.wasteRows = rows
                        uiState.showWasteLog = true
                    }
                },
            ) {
                Icon(Icons.Default.History, contentDescription = stringResource(R.string.inventory_top_bar_2), tint = Color.White)
            }
            // كشف الأرصدة والنواقص (المرحلة 8): بيظهر لما زر «طباعة مستندات المخزن» مفعّل
            if (features.isOn(FeatureId.WAREHOUSE_PRINTING, appSettings)) {
                InventoryPrintMenu(inventoryViewModel = inventoryViewModel, currencySymbol = appSettings.currencySymbol)
            }
            IconButton(
                onClick = {
                    dataTransferViewModel.exportInventoryExcel { csv ->
                        val timestamp = AppDateFormatter("yyyyMMdd_HHmm", Locale.US).format(Date())
                        uiState.pendingCsvContent = csv
                        createCsvLauncher.launch("inventory_$timestamp.csv")
                    }
                },
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.common_26), tint = Color.White)
            }
            IconButton(
                onClick = {
                    importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                },
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.common_19), tint = Color.White)
            }
            IconButton(
                onClick = {
                    inventoryViewModel.auditProductStockIntegrity { violations ->
                        uiState.integrityViolations = violations
                        uiState.showIntegrityAuditDialog = true
                    }
                },
                modifier = Modifier.testTag("inventory_audit_button"),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.inventory_top_bar_3), tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}
