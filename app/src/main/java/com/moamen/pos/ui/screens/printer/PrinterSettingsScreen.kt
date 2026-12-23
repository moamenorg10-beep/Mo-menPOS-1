package com.moamen.pos.ui.screens.printer

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Preview
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.ImageStorage
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrinterConfigManager
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterSettingsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current
    val sessionViewModel: SessionViewModel = koinViewModel()
    val currentSavedSettings by viewModel.printerSettings.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: الاتصال والربط, 1: تخصيص الفاتورة, 2: المعاينة الحية

    // Editable State: الحقول القابلة للتعديل داخل PrinterSettingsScreenState، وتُعاد إنشاؤها عند تغيّر الإعدادات المحفوظة
    val uiState = remember(currentSavedSettings) { PrinterSettingsScreenState(currentSavedSettings) }
    var logoUri by uiState.logoUri
    var showLogo by uiState.showLogo

    val logoPickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            if (uri != null) {
                val localPath = ImageStorage.saveImageToInternalStorage(context, uri, "invoice_logo_${System.currentTimeMillis()}")
                if (localPath != null) {
                    logoUri = localPath
                    showLogo = true
                    Toast.makeText(context, context.getString(R.string.printer_settings_screen_8), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.appsettings_app_settings_2), Toast.LENGTH_SHORT).show()
                }
            }
        }

    var isScanningBluetooth by rememberSaveable { mutableStateOf(false) }
    val isTestingState = rememberSaveable { mutableStateOf(false) }

    // Real paired Bluetooth printers from BluetoothAdapter
    val bluetoothPrintersState =
        remember {
            mutableStateOf(PrinterConfigManager.getPairedBluetoothPrinters(context))
        }
    var bluetoothPrintersList by bluetoothPrintersState

    val btPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { isGranted ->
            isScanningBluetooth = false
            if (isGranted) {
                bluetoothPrintersList = PrinterConfigManager.getPairedBluetoothPrinters(context)
                if (bluetoothPrintersList.isEmpty()) {
                    Toast.makeText(context, context.getString(R.string.printer_settings_screen_9), Toast.LENGTH_LONG).show()
                } else {
                    Toast
                        .makeText(
                            context,
                            context.getString(R.string.printer_settings_screen_7, bluetoothPrintersList.size),
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            } else {
                Toast.makeText(context, context.getString(R.string.printer_settings_screen_10), Toast.LENGTH_LONG).show()
            }
        }

    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // Construct live settings object for real-time preview & saving
    val activeSettings =
        uiState.toPrinterSettings(
            saved = currentSavedSettings,
            enableVatTax = appSettings.enableVatTax,
            enableManualDiscount = appSettings.enableManualDiscount,
        )

    // Sample order for live preview
    val previewOrder =
        remember {
            Order(
                id = 1001,
                orderNumber = "ORD-48291",
                totalAmount = 8222L,
                taxAmount = 822L,
                discountAmount = 500L,
                totalFoodCost = 2450L,
                status = OrderStatus.COMPLETED,
                paymentMethod = PaymentMethod.CASH,
                customerName = "طاولة 3 (صالة)",
                createdAt = System.currentTimeMillis(),
            )
        }
    val previewItems =
        remember {
            listOf(
                OrderItem(id = 1, orderId = 1001, productId = 1, productName = "كافيه لاتيه", quantity = 2000L, unitPrice = 1600L, addonsText = "شوت إضافي", variantName = "كبير"),
                OrderItem(id = 2, orderId = 1001, productId = 2, productName = "برجر كلاسيك بالجبن", quantity = 1000L, unitPrice = 3200L, itemNote = "بدون بصل", addonsText = "جبن زيادة|صلصة"),
                OrderItem(id = 3, orderId = 1001, productId = 3, productName = "كرواسون زبدة فرنسي", quantity = 1000L, unitPrice = 1500L),
            )
        }

    val currentUserForPreview by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val previewCashier =
        currentUserForPreview?.let { it.displayName.ifBlank { it.username } } ?: stringResource(
            R.string.printer_settings_screen_3,
        )
    val livePreviewText = PrinterConfigManager.generatePreviewText(previewOrder, previewItems, activeSettings, appSettings.currencySymbol, previewCashier)
    // نفس صورة الفاتورة اللي بتتطبع (جدول أو نص، الاتنين صورة) تظهر في المعاينة الحية.
    val livePreviewBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        activeSettings,
        appSettings.currencySymbol,
        previewCashier,
    ) {
        value =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching {
                    PrinterConfigManager.renderReceipt(
                        previewOrder,
                        previewItems,
                        activeSettings,
                        appSettings.currencySymbol,
                        previewCashier,
                    )
                }.getOrNull()
            }
    }
    val kitchenPreviewBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        activeSettings,
    ) {
        value =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { PrinterConfigManager.renderKitchenTicket(previewOrder, previewItems, activeSettings) }.getOrNull()
            }
    }
    val kitchenPreviewText = PrinterConfigManager.generateKitchenTicketText(previewOrder, previewItems, activeSettings)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.printer_settings_screen_1),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("printer_settings_back")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    // زر حفظ الإعدادات
                    IconButton(
                        onClick = {
                            settingsViewModel.updatePrinterSettings(activeSettings)
                            Toast.makeText(context, "تم حفظ إعدادات الطابعة بنجاح!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("save_printer_settings_btn"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = stringResource(R.string.printer_receipt_tab_1), tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            // شريط التبويب
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = PosPrimary,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            stringResource(R.string.printer_settings_screen_2),
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    icon = { Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            stringResource(R.string.printer_settings_screen_6),
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            stringResource(R.string.printer_settings_screen_5),
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    icon = { Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = {
                        Text(
                            stringResource(R.string.printer_settings_screen_4),
                            fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    icon = { Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                // تبويب المحطات بيظهر بس لما زر «محطات الطباعة المتعددة» مفعّل
                if (viewModel.features.isVisible(FeatureId.PRINT_STATIONS, appSettings)) {
                    Tab(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        text = {
                            Text(
                                stringResource(R.string.printer_tab_stations),
                                fontWeight = if (selectedTab == 4) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        icon = { Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("printer_stations_tab"),
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    PrinterConnectionTab(
                        uiState = uiState,
                        activeSettings = activeSettings,
                        btPermissionLauncher = btPermissionLauncher,
                        bluetoothPrintersState = bluetoothPrintersState,
                        isTestingState = isTestingState,
                    )
                }

                1 -> {
                    PrinterReceiptTab(
                        uiState = uiState,
                        activeSettings = activeSettings,
                        logoPickerLauncher = logoPickerLauncher,
                    )
                }

                2 -> {
                    PrinterLivePreviewTab(
                        uiState = uiState,
                        activeSettings = activeSettings,
                        livePreviewText = livePreviewText,
                        livePreviewBitmap = livePreviewBitmap,
                    )
                }

                3 -> {
                    PrinterKitchenTab(
                        uiState = uiState,
                        activeSettings = activeSettings,
                        kitchenPreviewText = kitchenPreviewText,
                        kitchenPreviewBitmap = kitchenPreviewBitmap,
                    )
                }

                4 -> {
                    if (viewModel.features.isVisible(FeatureId.PRINT_STATIONS, appSettings)) {
                        PrinterStationsTab(
                            defaultStation = PrintStation.fromSettings(currentSavedSettings),
                            printerSettings = currentSavedSettings,
                            categories = allCategories,
                            a4Enabled = viewModel.features.isOn(FeatureId.A4_PRINTING, appSettings),
                            warehouseEnabled = viewModel.features.isOn(FeatureId.WAREHOUSE_PRINTING, appSettings),
                            discoveryEnabled = viewModel.features.isOn(FeatureId.AUTO_DISCOVERY, appSettings),
                            btPermissionLauncher = btPermissionLauncher,
                            bluetoothPrintersState = bluetoothPrintersState,
                        )
                    }
                }
            }
        }
    }
}
