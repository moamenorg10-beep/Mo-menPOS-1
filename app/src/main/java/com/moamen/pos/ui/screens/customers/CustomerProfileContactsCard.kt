package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.LocationOn
import com.moamen.pos.ui.icons.Phone
import com.moamen.pos.ui.theme.PosPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerProfileContactsCard(
    liveCustomer: Customer,
    extraPhones: List<CustomerPhone>,
    extraAddresses: List<CustomerAddress>,
    uiState: CustomerProfileState,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // الأرقام
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.customers_customer_profile_5),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = PosPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(
                    onClick = { uiState.showAddPhoneDialog = true },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(stringResource(R.string.customers_customer_profile_8), fontSize = 11.sp)
                }
            }

            // الرقم الرئيسي
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = PosPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = liveCustomer.phone.ifBlank { stringResource(R.string.customers_customer_profile_25) },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = PosPrimary.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = stringResource(R.string.customers_customer_profile_19),
                        fontSize = 9.sp,
                        color = PosPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { uiState.showEditPrimaryPhoneDialog = true }, modifier = Modifier.size(24.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.customers_customer_profile_3),
                        modifier = Modifier.size(14.dp),
                        tint = PosPrimary.copy(alpha = 0.8f),
                    )
                }
            }

            // الأرقام الإضافية
            extraPhones.forEach { p ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = p.phone, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row {
                        IconButton(onClick = { uiState.phoneToEdit = p }, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.common_edit),
                                modifier = Modifier.size(14.dp),
                                tint = PosPrimary.copy(alpha = 0.8f),
                            )
                        }
                        IconButton(onClick = { uiState.phoneToDelete = p }, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.common_delete),
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // العناوين
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.customers_customer_profile_12),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = PosPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(
                    onClick = { uiState.showAddAddressDialog = true },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(stringResource(R.string.customers_customer_profile_9), fontSize = 11.sp)
                }
            }

            // العنوان الرئيسي
            if (liveCustomer.address.isNotBlank()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = PosPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = liveCustomer.address,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = PosPrimary.copy(alpha = 0.15f),
                    ) {
                        Text(
                            text = stringResource(R.string.customers_customer_profile_19),
                            fontSize = 9.sp,
                            color = PosPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { uiState.showEditPrimaryAddressDialog = true }, modifier = Modifier.size(24.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.customers_customer_profile_2),
                            modifier = Modifier.size(14.dp),
                            tint = PosPrimary.copy(alpha = 0.8f),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.customers_customer_profile_14),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(onClick = { uiState.showEditPrimaryAddressDialog = true }, modifier = Modifier.size(24.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.customers_customer_profile_7),
                            modifier = Modifier.size(14.dp),
                            tint = PosPrimary.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            // العناوين الإضافية
            extraAddresses.forEach { a ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = a.address, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row {
                        IconButton(onClick = { uiState.addressToEdit = a }, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.common_edit),
                                modifier = Modifier.size(14.dp),
                                tint = PosPrimary.copy(alpha = 0.8f),
                            )
                        }
                        IconButton(onClick = { uiState.addressToDelete = a }, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.common_delete),
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }
    }
}
