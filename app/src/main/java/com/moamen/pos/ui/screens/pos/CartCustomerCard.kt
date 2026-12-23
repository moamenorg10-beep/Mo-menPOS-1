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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.PersonAdd
import com.moamen.pos.ui.icons.Phone
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings

/** بطاقة العميل المختار مع نقاطه واستبدالها، أو حقول العميل النقدي عند تفعيلها. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartCustomerCard(
    selectedCustomer: Customer?,
    appSettings: AppSettings,
    redeemedPoints: Int,
    uiState: PosScreenState,
    viewModel: PosViewModel,
) {
    val customerForCard = selectedCustomer
    val loyaltyOn = viewModel.features.isOn(FeatureId.LOYALTY_POINTS, appSettings)
    if (customerForCard != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, PosPrimary.copy(alpha = 0.5f)),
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
                    Surface(
                        shape = CircleShape,
                        color = PosPrimary,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = customerForCard.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (loyaltyOn) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Amber100,
                                ) {
                                    Text(
                                        text = stringResource(R.string.common_34, customerForCard.points.toString()),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Amber700,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (loyaltyOn && customerForCard.points >= 10 && redeemedPoints == 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PosPrimary.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.4f)),
                                    modifier =
                                        Modifier.clickable {
                                            uiState.pointsToRedeemInput = (customerForCard.points / 10 * 10).toString()
                                            uiState.showRedeemPointsDialog = true
                                        },
                                ) {
                                    Text(
                                        text = stringResource(R.string.pos_cart_customer_card_3),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (redeemedPoints > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PosSuccess.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.4f)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.pos_cart_customer_card_5,
                                                    redeemedPoints.toString(),
                                                    (redeemedPoints / 10).toString(),
                                                    appSettings.currencySymbol.toString(),
                                                ),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosSuccess,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringResource(R.string.pos_cart_customer_card_2),
                                            tint = PosDanger,
                                            modifier = Modifier.size(14.dp).clickable { viewModel.clearOrderDiscount() },
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text =
                                stringResource(
                                    R.string.pos_cart_customer_card_8,
                                    (customerForCard.phone.ifBlank { stringResource(R.string.common_35) }).toString(),
                                    customerForCard.totalOrders.toString(),
                                ),
                            fontSize = 11.sp,
                            color = Color.Gray,
                        )
                    }
                }

                TextButton(
                    onClick = {
                        viewModel.selectCustomer(null)
                        uiState.customerNameInput = "عميل نقدي عام"
                        uiState.customerPhoneInput = ""
                        uiState.customerAddressInput = ""
                    },
                ) {
                    Text(stringResource(R.string.common_cancel), color = Red600, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        CartContactDropdownField(
            label = stringResource(R.string.pos_cart_customer_card_6),
            icon = Icons.Default.Phone,
            options = customerPhoneOptions(customerForCard),
            selected = uiState.customerPhoneInput,
            onSelect = { phone ->
                uiState.customerPhoneInput = phone
                viewModel.setCustomerDetails(phone, uiState.customerAddressInput)
            },
        )
    } else if (appSettings.enableCustomerTableInput) {
        OutlinedTextField(
            value = uiState.customerNameInput,
            onValueChange = { uiState.customerNameInput = it },
            label = { Text(stringResource(R.string.pos_cart_customer_card_4)) },
            leadingIcon = {
                Icon(Icons.Default.Person, contentDescription = stringResource(R.string.common_7), modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                IconButton(onClick = { uiState.showQuickAddCustomerDialog = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = stringResource(R.string.pos_cart_customer_card_1), tint = PosPrimary)
                }
            },
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input"),
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = uiState.customerPhoneInput,
            onValueChange = {
                uiState.customerPhoneInput = it
                viewModel.setCustomerDetails(it, uiState.customerAddressInput)
            },
            label = { Text(stringResource(R.string.pos_cart_customer_card_6)) },
            leadingIcon = {
                Icon(
                    Icons.Default.Phone,
                    contentDescription = stringResource(R.string.pos_cart_customer_card_7),
                    modifier = Modifier.size(18.dp),
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
