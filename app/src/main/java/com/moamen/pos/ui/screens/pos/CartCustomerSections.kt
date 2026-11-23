package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.ui.icons.ArrowDropDown
import com.moamen.pos.ui.icons.Check
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.CreditCard
import com.moamen.pos.ui.icons.Discount
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.LocationOn
import com.moamen.pos.ui.icons.PersonSearch
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import org.koin.androidx.compose.koinViewModel

/** عنوان قسم العميل وزر اختيار عميل مسجل. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCustomerHeader(
    uiState: PosScreenState,
) {
    // 2. بيانات العميل وربطه بالمبيعات ونقاط الولاء
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.pos_cart_customer_sections_11),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
            onClick = { uiState.showCustomerPickerSheet = true },
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp), tint = PosPrimary)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.pos_cart_customer_sections_4), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PosPrimary)
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
}

/** حقل عنوان التوصيل، ويظهر عند اختيار الدليفري. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartDeliveryAddressField(
    orderType: String,
    uiState: PosScreenState,
    viewModel: PosViewModel,
    selectedCustomer: Customer? = null,
) {
    if (orderType == OrderType.DELIVERY) {
        Spacer(modifier = Modifier.height(8.dp))
        val addressOptions = if (selectedCustomer != null) customerAddressOptions(selectedCustomer, viewModel) else emptyList()
        if (addressOptions.size > 1) {
            CartContactDropdownField(
                label = stringResource(R.string.pos_cart_customer_sections_15),
                icon = Icons.Default.LocationOn,
                options = addressOptions,
                selected = uiState.customerAddressInput,
                onSelect = { address ->
                    uiState.customerAddressInput = address
                    viewModel.setCustomerDetails(uiState.customerPhoneInput, address)
                },
            )
            return
        }
        OutlinedTextField(
            value = uiState.customerAddressInput,
            onValueChange = {
                uiState.customerAddressInput = it
                viewModel.setCustomerDetails(uiState.customerPhoneInput, it)
            },
            label = { Text(stringResource(R.string.pos_cart_customer_sections_15)) },
            leadingIcon = {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = stringResource(R.string.pos_cart_customer_sections_14),
                    modifier = Modifier.size(18.dp),
                )
            },
            singleLine = false,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** بطاقة خصم الفاتورة بالكامل، وتظهر عند تفعيل الخصم اليدوي. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartOrderDiscountCard(
    appSettings: AppSettings,
    uiState: PosScreenState,
    orderDiscountType: String,
    viewModel: PosViewModel,
) {
    val orderDiscountValue by viewModel.orderDiscountValue.collectAsStateWithLifecycle()
    // 3. الخصم على الفاتورة بالكامل
    if (appSettings.enableManualDiscount) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { uiState.showOrderDiscountDialog = true },
            shape = RoundedCornerShape(8.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor = if (orderDiscountType != DiscountType.NONE) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant,
                ),
            border =
                androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (orderDiscountType != DiscountType.NONE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                ),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Discount,
                        contentDescription = null,
                        tint = if (orderDiscountType != DiscountType.NONE) MaterialTheme.colorScheme.error else PosPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text =
                                if (orderDiscountType != DiscountType.NONE) {
                                    stringResource(
                                        R.string.pos_cart_customer_sections_7,
                                    )
                                } else {
                                    stringResource(R.string.pos_cart_customer_sections_1)
                                },
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (orderDiscountType != DiscountType.NONE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text =
                                if (orderDiscountType == DiscountType.PERCENTAGE) {
                                    stringResource(R.string.pos_cart_customer_sections_9, orderDiscountValue.toString())
                                } else if (orderDiscountType == DiscountType.FIXED) {
                                    stringResource(
                                        R.string.pos_cart_customer_sections_8,
                                        orderDiscountValue.toString(),
                                        appSettings.currencySymbol.toString(),
                                    )
                                } else {
                                    stringResource(R.string.pos_cart_customer_sections_10)
                                },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (orderDiscountType != DiscountType.NONE) {
                    IconButton(
                        onClick = { viewModel.clearOrderDiscount() },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.pos_cart_customer_sections_2),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.pos_cart_customer_sections_6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosPrimary,
                    )
                }
            }
        }
    }
}

/** اختيار طريقة الدفع: نقدي وبطاقة وQR. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartPaymentMethodSelector(
    uiState: PosScreenState,
) {
    // اختيار طريقة الدفع
    Text(
        text = stringResource(R.string.pos_cart_customer_sections_13),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple(PaymentMethod.CASH, stringResource(R.string.pos_cart_customer_sections_16), Icons.Default.LocalAtm),
            Triple(PaymentMethod.CARD, stringResource(R.string.pos_cart_customer_sections_5), Icons.Default.CreditCard),
            Triple(PaymentMethod.QR, stringResource(R.string.pos_cart_customer_sections_12), Icons.Default.QrCode),
        ).forEach { (method, label, icon) ->
            val isSelected = uiState.selectedPaymentMethod == method
            Card(
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable { uiState.selectedPaymentMethod = method },
                shape = RoundedCornerShape(8.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = if (isSelected) PosPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                    ),
                border =
                    androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        if (isSelected) PosPrimary else MaterialTheme.colorScheme.outlineVariant,
                    ),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** أرقام العميل: الرئيسي أولاً ثم الإضافية. القيمة الثانية = هل هو الرئيسي. */
@Composable
internal fun customerPhoneOptions(
    customer: Customer,
    viewModel: PosViewModel,
): List<Pair<String, Boolean>> {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    val extra =
        androidx.compose.runtime
            .remember(customer.id) { partiesViewModel.observeExtraPhones(customer.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
            .value
    return buildList {
        if (customer.phone.isNotBlank() && customer.phone != "غير مسجل") add(customer.phone to true)
        extra.forEach { add(it.phone to false) }
    }
}

/** عناوين العميل: الرئيسي أولاً ثم الإضافية. القيمة الثانية = هل هو الرئيسي. */
@Composable
private fun customerAddressOptions(
    customer: Customer,
    viewModel: PosViewModel,
): List<Pair<String, Boolean>> {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    val extra =
        androidx.compose.runtime
            .remember(customer.id) { partiesViewModel.observeExtraAddresses(customer.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
            .value
    return buildList {
        if (customer.address.isNotBlank()) add(customer.address to true)
        extra.forEach { add(it.address to false) }
    }
}

/**
 * حقل بنفس شكل حقول الفاتورة، يظهر فيه السهم فقط إذا وُجدت خيارات أخرى،
 * وعند الضغط على الحقل تنفتح قائمة منسدلة للاختيار منها.
 */
@Composable
internal fun CartContactDropdownField(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    options: List<Pair<String, Boolean>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val expanded = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val hasMore = options.size > 1

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected.takeIf { it != "غير مسجل" } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
            trailingIcon =
                if (hasMore) {
                    { Icon(Icons.Default.ArrowDropDown, contentDescription = "عرض الخيارات") }
                } else {
                    null
                },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (hasMore) {
            // طبقة شفافة فوق الحقل لالتقاط الضغط (الحقل القابل للقراءة فقط يبتلع النقرات)
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .clickable { expanded.value = true },
            )
            androidx.compose.material3.DropdownMenu(
                expanded = expanded.value,
                onDismissRequest = { expanded.value = false },
            ) {
                options.forEach { (value, isPrimary) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPrimary) stringResource(R.string.pos_cart_customer_sections_3, value.toString()) else value,
                                fontWeight = if (value == selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        leadingIcon = {
                            if (value == selected) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        },
                        onClick = {
                            onSelect(value)
                            expanded.value = false
                        },
                    )
                }
            }
        }
    }
}
