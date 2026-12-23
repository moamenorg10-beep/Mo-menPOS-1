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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.ArrowBack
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
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.inventory_top_bar_1),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("inventory_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        actions = {
            // الطباعة تفضل ظاهرة، وباقي الإجراءات في قائمة واحدة عشان العنوان يلاقي مساحة
            if (features.isOn(FeatureId.WAREHOUSE_PRINTING, appSettings)) {
                InventoryPrintMenu(inventoryViewModel = inventoryViewModel, currencySymbol = appSettings.currencySymbol)
            }
            InventoryOverflowMenu(
                showStockCount = features.isOn(FeatureId.STOCK_COUNT, appSettings),
                showReorder = features.isOn(FeatureId.REORDER, appSettings),
                actions =
                    InventoryMenuActions(
                        onWasteLog = {
                            val to = System.currentTimeMillis()
                            val from = to - 30L * 24L * 60L * 60L * 1000L
                            inventoryViewModel.loadWasteRows(from, to) { rows ->
                                uiState.wasteRows = rows
                                uiState.showWasteLog = true
                            }
                        },
                        onExport = {
                            dataTransferViewModel.exportInventoryExcel { csv ->
                                val timestamp = AppDateFormatter("yyyyMMdd_HHmm", Locale.US).format(Date())
                                uiState.pendingCsvContent = csv
                                createCsvLauncher.launch("inventory_$timestamp.csv")
                            }
                        },
                        onImport = { uiState.showImportWizard = true },
                        onStockCount = { uiState.showStockCount = true },
                        onReorder = { uiState.showReorder = true },
                        onAudit = {
                            inventoryViewModel.auditProductStockIntegrity { violations ->
                                uiState.integrityViolations = violations
                                uiState.showIntegrityAuditDialog = true
                            }
                        },
                    ),
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}
