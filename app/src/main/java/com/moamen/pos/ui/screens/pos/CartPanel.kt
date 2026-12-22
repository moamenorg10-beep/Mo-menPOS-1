package com.moamen.pos.ui.screens.pos

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.domain.pricing.CartPricing
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope

/** شيت السلة وإنهاء الطلب والدفع، ويجمع أقسامه. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartPanel(
    uiState: PosScreenState,
    sheetState: SheetState,
    cart: List<CartItem>,
    editingOrderId: Long?,
    viewModel: PosViewModel,
    appSettings: AppSettings,
    orderType: String,
    selectedCustomer: Customer?,
    redeemedPoints: Int,
    orderDiscountType: String,
    orderDiscountValue: Double,
    deliveryFee: Long,
    activeShift: Shift?,
    currentOrderTotal: () -> Long,
    context: Context,
    scope: CoroutineScope,
    checkoutInProgress: Boolean,
) {
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("cart_sheet"),
            ) {
                CartSheetHeader(
                    uiState = uiState,
                    cart = cart,
                    editingOrderId = editingOrderId,
                    viewModel = viewModel,
                )

                CartOrderTypeSelector(
                    appSettings = appSettings,
                    orderType = orderType,
                    viewModel = viewModel,
                )

                CartTableNumberCard(
                    appSettings = appSettings,
                    orderType = orderType,
                    editingOrderId = editingOrderId,
                    viewModel = viewModel,
                )

                CartDeliveryFeeCard(
                    orderType = orderType,
                    uiState = uiState,
                    viewModel = viewModel,
                    appSettings = appSettings,
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                CartItemsList(
                    cart = cart,
                    appSettings = appSettings,
                    viewModel = viewModel,
                    uiState = uiState,
                    editingOrderId = editingOrderId,
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                CartCustomerHeader(
                    uiState = uiState,
                )

                CartCustomerCard(
                    selectedCustomer = selectedCustomer,
                    appSettings = appSettings,
                    redeemedPoints = redeemedPoints,
                    uiState = uiState,
                    viewModel = viewModel,
                )

                CartDeliveryAddressField(
                    orderType = orderType,
                    uiState = uiState,
                    viewModel = viewModel,
                    selectedCustomer = selectedCustomer,
                )

                Spacer(modifier = Modifier.height(12.dp))

                CartOrderDiscountCard(
                    appSettings = appSettings,
                    uiState = uiState,
                    orderDiscountType = orderDiscountType,
                    viewModel = viewModel,
                )

                Spacer(modifier = Modifier.height(14.dp))

                CartPaymentMethodSelector(
                    uiState = uiState,
                )

                Spacer(modifier = Modifier.height(16.dp))

                val taxContext by viewModel.tax.context.collectAsStateWithLifecycle()
                val activeDeliveryFee = if (orderType == OrderType.DELIVERY) deliveryFee.coerceAtLeast(0L) else 0L
                CartTotalsSummary(
                    totals = CartPricing.price(cart, orderDiscountType, orderDiscountValue, activeDeliveryFee, taxContext),
                    taxContext = taxContext,
                    appSettings = appSettings,
                )
                TaxExemptControl(viewModel)
                WholesaleControl(viewModel)
                SellOutOverrideControl(cart.isEmpty(), appSettings)

                Spacer(modifier = Modifier.height(16.dp))

                KitchenSendControls(cart, appSettings, editingOrderId, viewModel)

                CartActionButtons(
                    appSettings = appSettings,
                    uiState = uiState,
                    cart = cart,
                    activeShift = activeShift,
                    currentOrderTotal = currentOrderTotal,
                    viewModel = viewModel,
                    context = context,
                    scope = scope,
                    sheetState = sheetState,
                    checkoutInProgress = checkoutInProgress,
                )
            }
        }
    }
    if (uiState.inlineCart) {
        body()
    } else {
        ModalBottomSheet(
            onDismissRequest = { uiState.showCartSheet = false },
            sheetState = sheetState,
        ) { body() }
    }
}
