package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.pricing.CartPricing
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Red50
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Red800
import com.moamen.pos.ui.theme.Red900
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    onNavigateToShifts: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customersViewModel: CustomersViewModel = koinViewModel()
    val productsViewModel: ProductsViewModel = koinViewModel()
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val products by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val productVariantSelection by viewModel.productVariantSelection.collectAsStateWithLifecycle()
    val cartTotal by viewModel.cartTotal.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartItemCount.collectAsStateWithLifecycle()
    val checkoutInProgress by viewModel.checkoutInProgress.collectAsStateWithLifecycle()
    val activeShift by shiftsViewModel.activeShift.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val orderType by viewModel.orderType.collectAsStateWithLifecycle()
    val deliveryFee by viewModel.deliveryFee.collectAsStateWithLifecycle()
    val orderDiscountType by viewModel.orderDiscountType.collectAsStateWithLifecycle()
    val orderDiscountValue by viewModel.orderDiscountValue.collectAsStateWithLifecycle()
    val customerPhone by viewModel.customerPhone.collectAsStateWithLifecycle()
    val customerAddress by viewModel.customerAddress.collectAsStateWithLifecycle()
    val allCustomers by customersViewModel.customers.collectAsStateWithLifecycle()
    val editingOrderId by viewModel.editingOrderId.collectAsStateWithLifecycle()
    val selectedCustomer by viewModel.selectedCustomer.collectAsStateWithLifecycle()
    val heldInvoices by viewModel.heldInvoicesWithDetails.collectAsStateWithLifecycle()
    val allAddons by productsViewModel.productAddons.collectAsStateWithLifecycle()
    val redeemedPoints by viewModel.redeemedPoints.collectAsStateWithLifecycle()
    val uiState = remember { PosScreenState(customerPhone, customerAddress, deliveryFee) }

    // إذا عُطِّل نوع الطلب المختار من الإعدادات يرجع النوع إلى «صالة»
    androidx.compose.runtime.LaunchedEffect(orderType, appSettings.enableTakeawayOrder, appSettings.enableDeliveryOrder) {
        if ((orderType == OrderType.TAKEAWAY && !appSettings.enableTakeawayOrder) ||
            (orderType == OrderType.DELIVERY && !appSettings.enableDeliveryOrder)
        ) {
            viewModel.setOrderType(OrderType.DINE_IN)
        }
    }

    // الخصم اليدوي معطّل من الإعدادات: يُمسح أي خصم متبقٍّ (خصم استبدال نقاط الولاء لا يُمسح)
    androidx.compose.runtime.LaunchedEffect(appSettings.enableManualDiscount, orderDiscountType, redeemedPoints) {
        if (!appSettings.enableManualDiscount && orderDiscountType != DiscountType.NONE && redeemedPoints == 0) {
            viewModel.clearOrderDiscount()
        }
    }

    // إجمالي الفاتورة الحالي: نفس CartPricing الذي يحسب به المستودع (خصم -> ضريبة لكل بند -> توصيل)
    fun currentOrderTotal(): Long {
        val deliveryFeeVal = if (orderType == OrderType.DELIVERY) deliveryFee.coerceAtLeast(0L) else 0L
        return CartPricing.price(cart, orderDiscountType, orderDiscountValue, deliveryFeeVal, viewModel.tax.context.value).total
    }

    // Sync input fields when selectedCustomer changes
    androidx.compose.runtime.LaunchedEffect(selectedCustomer) {
        val customer = selectedCustomer
        if (customer != null) {
            uiState.customerNameInput = customer.name
            uiState.customerPhoneInput = customer.phone
            uiState.customerAddressInput = customer.address
        } else {
            if (uiState.customerNameInput == (customer?.name ?: "")) {
                uiState.customerNameInput = context.getString(R.string.pos_screen_2)
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allCategories by viewModel.allCategoryNames.collectAsStateWithLifecycle()
    val categories =
        remember(allCategories) {
            listOf("الكل") + allCategories.filter { it != "الكل" }
        }

    val windowWidth =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val wideLayout = appSettings.enableTabletPosLayout && windowWidth >= TABLET_MIN_WIDTH
    // يُكتب قبل أول قراءة في CartPanel؛ SideEffect كان يتأخر إطاراً فتظهر السلة كشيت لحظة على التابلت.
    uiState.inlineCart = wideLayout
    val cartPanel: @Composable () -> Unit = {
        CartPanel(
            uiState = uiState,
            sheetState = sheetState,
            cart = cart,
            editingOrderId = editingOrderId,
            viewModel = viewModel,
            appSettings = appSettings,
            orderType = orderType,
            selectedCustomer = selectedCustomer,
            redeemedPoints = redeemedPoints,
            orderDiscountType = orderDiscountType,
            orderDiscountValue = orderDiscountValue,
            deliveryFee = deliveryFee,
            activeShift = activeShift,
            currentOrderTotal = ::currentOrderTotal,
            context = context,
            scope = scope,
            checkoutInProgress = checkoutInProgress,
        )
    }

    Scaffold(
        topBar = {
            PosTopBar(
                onBack = onBack,
                heldCount = heldInvoices.size,
                cartCount = cartCount,
                onOpenHeldInvoices = { uiState.showHeldInvoicesSheet = true },
                onOpenCart = { uiState.showCartSheet = true },
                showTableMap = viewModel.features.isOn(FeatureId.TABLE_MAP, appSettings),
                onOpenTableMap = { uiState.showTableMap = true },
            )
        },
        bottomBar = {
            if (!wideLayout) {
                PosOrderSummaryBar(
                    viewModel = viewModel,
                    cart = cart,
                    cartCount = cartCount,
                    appSettings = appSettings,
                    orderType = orderType,
                    deliveryFee = deliveryFee,
                    orderDiscountType = orderDiscountType,
                    orderDiscountValue = orderDiscountValue,
                    activeShift = activeShift,
                    checkoutInProgress = checkoutInProgress,
                    customerNameInput = uiState.customerNameInput,
                    customerPhoneInput = uiState.customerPhoneInput,
                    customerAddressInput = uiState.customerAddressInput,
                    currentOrderTotal = ::currentOrderTotal,
                    onOpenCart = { uiState.showCartSheet = true },
                    onShowNoShift = { uiState.showNoShiftDialog = true },
                )
            }
        },
    ) { innerPadding ->
        PosContentLayout(
            wide = wideLayout,
            categoryRail = { PosCategoryRail(categories, selectedCategory, viewModel::setSelectedCategory) },
            cartColumn = cartPanel,
            modifier = Modifier.padding(innerPadding),
        ) {
            // شريط تنبيه إذا لم تكن هناك وردية مفتوحة
            if (activeShift == null) {
                Surface(
                    color = Red50,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Red300),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .then(
                                if (onNavigateToShifts != null) {
                                    Modifier.clickable { onNavigateToShifts.invoke() }
                                } else {
                                    Modifier
                                },
                            ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Red600, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(stringResource(R.string.pos_screen_1), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Red800)
                            Text(stringResource(R.string.pos_screen_3), fontSize = 11.sp, color = Red900)
                        }
                    }
                }
            }
            PosProductGrid(
                viewModel = viewModel,
                appSettings = appSettings,
                searchQuery = searchQuery,
                selectedCategory = selectedCategory,
                categories = if (wideLayout) emptyList() else categories,
                products = products,
                cart = cart,
                onBarcodeClick = { uiState.showBarcodeDialog = true },
                onItemForNote = { uiState.selectedItemForNote = it },
            )
        }
    }

    PosDialogsHost(
        selectedCustomer = selectedCustomer,
        uiState = uiState,
        viewModel = viewModel,
        context = context,
        productVariantSelection = productVariantSelection,
        appSettings = appSettings,
        allAddons = allAddons,
        cart = cart,
        orderDiscountType = orderDiscountType,
        orderDiscountValue = orderDiscountValue,
    )
    // شيت السلة على الشاشات الضيقة
    if (uiState.showCartSheet && !wideLayout) cartPanel()

    PosPaymentDialogsHost(
        uiState = uiState,
        currentOrderTotal = ::currentOrderTotal,
        appSettings = appSettings,
        selectedCustomer = selectedCustomer,
        viewModel = viewModel,
        context = context,
        scope = scope,
        sheetState = sheetState,
        onNavigateToShifts = onNavigateToShifts,
        allCustomers = allCustomers,
        cart = cart,
        cartCount = cartCount,
        heldInvoices = heldInvoices,
    )
}
