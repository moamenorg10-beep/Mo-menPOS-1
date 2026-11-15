package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.rememberOrdersWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.icons.Verified
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber200
import com.moamen.pos.ui.theme.Amber50
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.Amber800
import com.moamen.pos.ui.theme.Blue600
import com.moamen.pos.ui.theme.Emerald100
import com.moamen.pos.ui.theme.Emerald200
import com.moamen.pos.ui.theme.Emerald50
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.Emerald700
import com.moamen.pos.ui.theme.Emerald800
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Slate500
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.ui.theme.WhatsAppGreen
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.LicenseManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

/**
 * Edit Invoice Dialog: Select active invoice to edit in POS cart or Purchases
 */
@Composable
fun EditInvoiceDialog(
    viewModel: PosViewModel,
    onNavigateToPos: () -> Unit,
    onNavigateToPurchases: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val invoicePreview = rememberInvoicePreviewState()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Purchases
    var searchQuery by remember { mutableStateOf("") }
    val orders by rememberOrdersWindow("edit_invoice", if (searchQuery.isBlank()) null else 0L)
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    val activeOrders =
        orders.filter {
            it.status == OrderStatus.COMPLETED && (
                DocumentNumbers.matches(it.orderNumber, searchQuery.trim()) ||
                    it.customerName.contains(searchQuery.trim(), ignoreCase = true)
            )
        }

    val activePurchases =
        purchaseInvoices.filter {
            it.paymentStatus != PurchasePaymentStatus.CANCELLED && (
                DocumentNumbers.matches(it.invoiceNumber, searchQuery.trim()) ||
                    it.supplierName.contains(searchQuery.trim(), ignoreCase = true) ||
                    it.notes.contains(searchQuery.trim(), ignoreCase = true)
            )
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .fillMaxHeight(0.88f)
                        .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (selectedTab == 0) "تعديل فاتورة مبيعات" else "تعديل فاتورة مشتريات",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = Color.White,
                                )
                                Text(
                                    text =
                                        if (selectedTab ==
                                            0
                                        ) {
                                            "استرجاع الفاتورة للبيع وإعادة احتساب البنود"
                                        } else {
                                            "تعديل بنود وتوريد فاتورة المشتريات والمخزون"
                                        },
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                searchQuery = ""
                            },
                            text = {
                                Text(
                                    text = "فواتير المبيعات (${orders.count { it.status == OrderStatus.COMPLETED }})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                searchQuery = ""
                            },
                            text = {
                                Text(
                                    text = "فواتير المشتريات (${purchaseInvoices.count {
                                        it.paymentStatus != PurchasePaymentStatus.CANCELLED
                                    }})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            },
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                if (selectedTab == 0) {
                                    "بحث برقم الفاتورة أو العميل..."
                                } else {
                                    "بحث برقم الفاتورة أو المورد..."
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح")
                                }
                            }
                        },
                        singleLine = true,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                    )

                    if (selectedTab == 0) {
                        if (activeOrders.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                                Text("لا توجد فواتير مبيعات نشطة متاحة للتعديل", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(activeOrders, key = { LazyKeys.order(it.id) }) { order ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().clickable { invoicePreview.showOrder(viewModel, order) },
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
                                                    "فاتورة ${invoiceNumberLtr(order.orderNumber)}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    "${order.customerName} • ${sdf.format(Date(order.createdAt)).asLtr()}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    "${Money.format(order.totalAmount)} ${appSettings.currencySymbol}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    viewModel.loadOrderForEdit(order) {
                                                        onDismiss()
                                                        onNavigateToPos()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Text(
                                                    "تعديل",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (activePurchases.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                                Text("لا توجد فواتير مشتريات نشطة متاحة للتعديل", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(activePurchases, key = { LazyKeys.purchase(it.id) }) { inv ->
                                    val payTypeLabel =
                                        when (inv.paymentType) {
                                            PurchasePaymentType.CREDIT -> "آجل"
                                            PurchasePaymentType.BANK -> "تحويل بنكي"
                                            else -> "نقدي"
                                        }
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().clickable { invoicePreview.showPurchase(viewModel, inv) },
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
                                                    "فاتورة توريد ${invoiceNumberLtr(inv.invoiceNumber)}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    "المورد: ${inv.supplierName} • ${sdf.format(Date(inv.createdAt)).asLtr()}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    "نوع الدفع: $payTypeLabel • الإجمالي: ${Money.format(
                                                        inv.totalAmount,
                                                    )} ${appSettings.currencySymbol}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                )
                                                Text(
                                                    "${Money.format(inv.totalAmount)} ${appSettings.currencySymbol}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    viewModel.loadPurchaseInvoiceForEdit(inv) {
                                                        onDismiss()
                                                        onNavigateToPurchases()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Text(
                                                    "تعديل",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}

/**
 * Tax Settings Quick Dialog for "الضرائب"
 */
@Composable
fun TaxSettingsDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    var enableTax by remember { mutableStateOf(appSettings.enableVatTax) }
    var taxRate by remember { mutableStateOf(appSettings.vatRatePercent.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Blue600.copy(alpha = 0.15f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TAX", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Blue600)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text("إعدادات الضرائب", fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "تفعيل ضريبة القيمة المضافة",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Switch(
                        checked = enableTax,
                        onCheckedChange = { enableTax = it },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = taxRate,
                    onValueChange = { taxRate = it },
                    label = { Text("نسبة الضريبة (%)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    enabled = enableTax,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = taxRate.trim().toDoubleOrNull()
                    if (enableTax && (rate == null || !rate.isFinite() || rate < 0.0 || rate > 100.0)) {
                        // نسبة فارغة أو غير صالحة: لا نحفظ ولا نفترض 14%
                        Toast.makeText(context, "أدخل نسبة ضريبة صحيحة بين 0 و100", Toast.LENGTH_SHORT).show()
                    } else {
                        val saved =
                            viewModel.updateAppSettings(
                                appSettings.copy(
                                    enableVatTax = enableTax,
                                    vatRatePercent = rate ?: appSettings.vatRatePercent,
                                ),
                            )
                        if (saved) {
                            Toast.makeText(context, "تم حفظ إعدادات الضرائب بنجاح", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } else {
                            Toast.makeText(context, "ليست لديك صلاحية تعديل الإعدادات", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(44.dp)) {
                Text("إلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

/**
 * Software License & Activation Dialog for "تفعيل البرنامج"
 * أثناء التجربة: رسالة الوقت المتبقي + كود الجهاز + زرار واتساب + خانة المفتاح (مختصرة).
 */
@Composable
fun LicenseActivationDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state = remember { LicenseManager.check(context) }
    val isTrial = state.result == LicenseManager.Result.TRIAL
    val deviceCode = remember { LicenseManager.deviceCode(context) }
    var key by remember { mutableStateOf("") }
    var keyError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            val iconTint = if (isTrial) Amber600 else Emerald500
            val iconBg = if (isTrial) Amber100 else Emerald100
            Surface(shape = CircleShape, color = iconBg, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isTrial) Icons.Default.Info else Icons.Default.Verified,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        },
        title = {
            Text(
                if (isTrial) "الفترة التجريبية للنظام" else "حالة ترخيص البرنامج",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
            ) {
                if (isTrial) {
                    // 1) رسالة الوقت المتبقي بالأعلى
                    val hoursLeft = ((state.msLeft ?: 0L) + 3_599_999L) / 3_600_000L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Amber50,
                        border = BorderStroke(1.dp, Amber200),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("النسخة التجريبية نشطة ⏳", fontWeight = FontWeight.Bold, color = Amber700, fontSize = 15.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (hoursLeft < 24) "متبقي: $hoursLeft ساعة للاستمتاع بكافة الميزات" else "متبقي: ${state.daysLeft} يوم",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Amber800,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    // 2) كود الجهاز
                    Text("كود الجهاز: $deviceCode", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate600)
                    Spacer(modifier = Modifier.height(10.dp))

                    // 3) زرار واتساب
                    Button(
                        onClick = { openActivationWhatsApp(context, deviceCode) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(
                            "إرسال الكود عبر واتساب للتفعيل",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // 4) خانة إدخال المفتاح
                    OutlinedTextField(
                        value = key,
                        onValueChange = {
                            key = it
                            keyError = null
                        },
                        label = { Text("الصق مفتاح التفعيل هنا") },
                        isError = keyError != null,
                        supportingText = { keyError?.let { Text(it, fontSize = 11.sp) } },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Emerald50,
                        border = BorderStroke(1.dp, Emerald200),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("النسخة مفعلة بالكامل ✓", fontWeight = FontWeight.Bold, color = Emerald700, fontSize = 15.sp)
                            val planDesc =
                                if (state.plan !=
                                    null
                                ) {
                                    "ترخيص احترافي: ${state.plan}"
                                } else {
                                    "ترخيص احترافي غير محدود للأعمال (Enterprise)"
                                }
                            Text(planDesc, fontSize = 11.sp, color = Emerald800)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("كود الجهاز: $deviceCode", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate600)
                    val expText = if (state.expiry != null) "صالح حتى: ${state.expiry}" else "الترخيص: دائم ومستمر بدون انتهاء"
                    Text(expText, fontSize = 11.sp, color = Slate500)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "جميع ميزات نقاط البيع، المخزون، الطابعات، وإدارة النوبات مفعلة.",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            val hasKey = isTrial && key.isNotBlank()
            Button(
                onClick = {
                    if (!hasKey) {
                        onDismiss()
                    } else {
                        val result = LicenseManager.activate(context, key)
                        if (result.result == LicenseManager.Result.VALID) {
                            Toast.makeText(context, "تم تفعيل البرنامج بنجاح! مرحباً بك.", Toast.LENGTH_LONG).show()
                            onDismiss()
                        } else {
                            keyError =
                                when (result.result) {
                                    LicenseManager.Result.WRONG_DEVICE -> "هذا المفتاح مخصص لجهاز آخر وليس لهذا الجهاز"
                                    LicenseManager.Result.EXPIRED -> "مفتاح التفعيل منتهي الصلاحية"
                                    LicenseManager.Result.CLOCK_TAMPERED -> "تاريخ الجهاز غير صحيح، يرجى ضبط الوقت"
                                    else -> "مفتاح غير صالح، تأكد من نسخه كاملاً بدون مسافات زائدة"
                                }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isTrial) Amber600 else PosSuccess),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text(if (hasKey) "تفعيل" else "حسناً", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

/**
 * Help & Support Dialog for "المساعدة"
 */
