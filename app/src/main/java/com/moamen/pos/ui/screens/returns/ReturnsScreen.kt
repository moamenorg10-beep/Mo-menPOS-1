package com.moamen.pos.ui.screens.returns

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.AssignmentReturn
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.KeyboardReturn
import com.moamen.pos.ui.screens.ReceiptDialog
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import org.koin.androidx.compose.koinViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReturnsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ordersViewModel: OrdersViewModel = koinViewModel()
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    var selectedTab by remember { mutableIntStateOf(0) }
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val orders by ordersViewModel.orders.collectAsStateWithLifecycle()
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()

    var receiptToView by remember { mutableStateOf<String?>(null) }
    var returnIdToView by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.AssignmentReturn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.returns_screen_1),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.returns_screen_2),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("returns_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Rose600, // Rose-600 Vibrant Return Color
                    ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            // Tab Row Navigation
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Rose600,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = Rose600,
                        height = 3.dp,
                    )
                },
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardReturn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.returns_screen_3),
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    modifier = Modifier.testTag("tab_create_return"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.inventory_history_dialog_3),
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    modifier = Modifier.testTag("tab_create_purchase_return"),
                )
            }

            // Tab Content
            when (selectedTab) {
                0 -> {
                    CreateReturnTab(
                        viewModel = viewModel,
                        orders = orders,
                        currency = appSettings.currencySymbol,
                        onReturnProcessed = { receiptText, returnId ->
                            // يُعرض إشعار المرتجع فوراً؛ وتبقى الإشعارات السابقة متاحة من الاستعلامات والتقارير
                            returnIdToView = returnId
                            receiptToView = receiptText
                        },
                    )
                }

                else -> {
                    CreatePurchaseReturnTab(
                        viewModel = viewModel,
                        purchaseInvoices = purchaseInvoices,
                        currency = appSettings.currencySymbol,
                    )
                }
            }
        }
    }

    // Receipt View / Thermal Print Dialog
    receiptToView?.let { receipt ->
        val returnId = returnIdToView
        ReceiptDialog(
            receiptText = receipt,
            onPrintReceipt =
                returnId?.let { id ->
                    { viewModel.printReturnVoucher(id) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
                },
            onDismiss = {
                receiptToView = null
                returnIdToView = null
            },
        )
    }
}

// كمية الإرجاع بثلاث منازل عشرية كحد أقصى بدون الأصفار الزائدة. يبقى في هذا الملف لأن حارس NoRawMilliFormatTest يعرف القيمة المزدوجة بالاسم ReturnsScreen.kt
internal fun formatReturnQuantity(selectedQty: Double): String = String.format(Locale.US, "%.3f", selectedQty).trimEnd('0').trimEnd('.')
