package com.moamen.pos.ui.screens.pos

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Shift
import com.moamen.pos.ui.icons.ShoppingCart
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Yellow600
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr

/** الشريط السفلي لشاشة نقطة البيع: ملخص السلة والمبلغ المستحق، وزرا الكاش الفوري وإتمام الدفع. */
@Composable
fun PosOrderSummaryBar(
    viewModel: PosViewModel,
    cart: List<CartItem>,
    cartCount: Int,
    appSettings: AppSettings,
    orderType: String,
    deliveryFee: Long,
    orderDiscountType: String,
    orderDiscountValue: Double,
    activeShift: Shift?,
    checkoutInProgress: Boolean,
    customerNameInput: String,
    customerPhoneInput: String,
    customerAddressInput: String,
    currentOrderTotal: () -> Long,
    onOpenCart: () -> Unit,
    onShowNoShift: () -> Unit,
) {
    val context = LocalContext.current

    if (cartCount > 0) {
        Surface(
            color = PosPrimary,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                val itemsSubtotal = cart.sumOf { it.subtotal }
                val orderDiscountAmt: Long =
                    when (orderDiscountType) {
                        DiscountType.PERCENTAGE -> Money.percentageDiscount(itemsSubtotal, orderDiscountValue)
                        DiscountType.FIXED -> Money.fromPounds(orderDiscountValue).coerceAtMost(itemsSubtotal)
                        else -> 0L
                    }
                val taxable = (itemsSubtotal - orderDiscountAmt).coerceAtLeast(0L)
                val effectiveTax = if (appSettings.enableVatTax) Money.calculateTax(taxable, appSettings.vatRatePercent) else 0L
                val effectiveDelivery = if (orderType == OrderType.DELIVERY) deliveryFee else 0L
                val estimatedTotal = taxable + effectiveTax + effectiveDelivery

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Yellow600,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "$cartCount", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Black)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.pos_order_summary_bar_2),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text =
                            stringResource(
                                R.string.pos_order_summary_bar_1,
                                Money.format(estimatedTotal).toString(),
                                appSettings.currencySymbol.toString(),
                            ),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (appSettings.enableQuickCashCheckout) {
                        Button(
                            onClick = {
                                if (activeShift == null) {
                                    onShowNoShift()
                                } else {
                                    // المستودع يرفض الفاتورة إن لم يساوِ مجموع المدفوعات الإجمالي،
                                    // لذلك يجب تمرير كامل المبلغ كنقدي صراحةً
                                    viewModel.checkout(
                                        paymentMethod = PaymentMethod.CASH,
                                        cashPaid = currentOrderTotal(),
                                        customerName = customerNameInput,
                                        customerPhone = customerPhoneInput,
                                        customerAddress = customerAddressInput,
                                        onFailure = { message ->
                                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                        },
                                    ) { order, _ ->
                                        Toast.makeText(context, "تم إتمام البيع النقدي السريع ${invoiceNumberLtr(order.orderNumber)} بنجاح!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !checkoutInProgress,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White,
                                ),
                            shape = RoundedCornerShape(10.dp),
                            modifier =
                                Modifier
                                    .weight(0.42f)
                                    .height(48.dp),
                        ) {
                            Text(
                                stringResource(R.string.pos_order_summary_bar_4),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Button(
                        onClick = { onOpenCart() },
                        colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                            Modifier
                                .weight(if (appSettings.enableQuickCashCheckout) 0.58f else 1f)
                                .height(48.dp)
                                .testTag("checkout_bar_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.pos_order_summary_bar_3),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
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
