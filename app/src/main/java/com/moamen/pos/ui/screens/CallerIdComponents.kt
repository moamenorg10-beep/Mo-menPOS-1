package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.activityPartiesViewModel
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Home
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.PersonAdd
import com.moamen.pos.ui.icons.Phone
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel

@Composable
fun CallerIdOverlay(
    viewModel: PosViewModel,
    onOpenPosDelivery: () -> Unit = {},
) {
    val partiesViewModel = activityPartiesViewModel()
    val context = LocalContext.current
    val resources = LocalResources.current
    val callState by partiesViewModel.incomingCallState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // إزاحة النافذة لأسفل الهيدر تماماً (ارتفاع شريط الحالة + ارتفاع الهيدر 64dp + مسافة 12dp)
    val safeTopPadding = statusBarTop + 76.dp

    var showRegisterDialog by rememberSaveable { mutableStateOf(false) }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }

    // Handle closing dialogs when callState is dismissed
    LaunchedEffect(callState) {
        if (callState == null) {
            showRegisterDialog = false
            showEditDialog = false
        }
    }

    AnimatedVisibility(
        visible = callState != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
    ) {
        callState?.let { state ->
            val customer = state.customer
            val isRegistered = customer != null

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = safeTopPadding, bottom = 8.dp)
                        .testTag("caller_id_banner"),
            ) {
                CallerIdBanner(
                    state = state,
                    currencySymbol = appSettings.currencySymbol,
                    onClose = {
                        showRegisterDialog = false
                        showEditDialog = false
                        partiesViewModel.dismissIncomingCall()
                    },
                    onOpenDelivery = {
                        viewModel.setOrderType(OrderType.DELIVERY)
                        if (customer != null) {
                            viewModel.selectCustomer(customer)
                        } else {
                            viewModel.setCustomerDetails(state.phoneNumber, "")
                        }
                        partiesViewModel.dismissIncomingCall()
                        onOpenPosDelivery()
                    },
                    onSecondaryAction = {
                        if (isRegistered) {
                            showEditDialog = true
                        } else {
                            showRegisterDialog = true
                        }
                    },
                )
            }
        }
    }

    // -------------------------------------------------------------
    // نافذة تسجيل عميل جديد تلقائياً عند اتصال رقم غير مسجل
    // -------------------------------------------------------------
    if (showRegisterDialog) {
        val currState = callState
        val incomingPhone = currState?.phoneNumber ?: ""
        var newCustomerName by remember(incomingPhone) { mutableStateOf("") }
        var newCustomerPhone by remember(incomingPhone) { mutableStateOf(incomingPhone) }
        var newCustomerAddress by remember(incomingPhone) { mutableStateOf("") }
        var newCustomerNotes by remember(incomingPhone) { mutableStateOf("") }

        FullScreenAlert(
            onDismissRequest = {
                showRegisterDialog = false
                partiesViewModel.dismissIncomingCall()
            },
            icon = {
                Surface(
                    shape = CircleShape,
                    color = Amber500.copy(alpha = 0.15f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = Amber500,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.caller_id_components_2),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = {
                            showRegisterDialog = false
                            partiesViewModel.dismissIncomingCall()
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = PosDanger)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(R.string.caller_id_components_12),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = newCustomerPhone,
                        onValueChange = { newCustomerPhone = it },
                        label = { Text(stringResource(R.string.common_3), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = PosPrimary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )

                    OutlinedTextField(
                        value = newCustomerName,
                        onValueChange = { newCustomerName = it },
                        label = { Text(stringResource(R.string.caller_id_components_1), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text(stringResource(R.string.caller_id_name_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = PosPrimary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )

                    OutlinedTextField(
                        value = newCustomerAddress,
                        onValueChange = { newCustomerAddress = it },
                        label = { Text(stringResource(R.string.caller_id_components_15), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text(stringResource(R.string.caller_id_address_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(Icons.Default.Home, contentDescription = null, tint = PosPrimary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )

                    OutlinedTextField(
                        value = newCustomerNotes,
                        onValueChange = { newCustomerNotes = it },
                        label = { Text(stringResource(R.string.caller_id_components_3), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text(stringResource(R.string.caller_id_notes_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nameToSave =
                            newCustomerName.trim().ifBlank {
                                resources.getString(R.string.caller_id_default_customer_name, newCustomerPhone.takeLast(4))
                            }
                        partiesViewModel.saveCustomerFromCall(
                            name = nameToSave,
                            phone = newCustomerPhone.trim(),
                            address = newCustomerAddress.trim(),
                            notes = newCustomerNotes.trim(),
                        ) { savedCustomer ->
                            showRegisterDialog = false
                            partiesViewModel.dismissIncomingCall()
                            viewModel.setOrderType(OrderType.DELIVERY)
                            viewModel.selectCustomer(savedCustomer)
                            Toast.makeText(
                                context,
                                resources.getString(R.string.caller_id_customer_registered, savedCustomer.name),
                                Toast.LENGTH_LONG,
                            ).show()
                            onOpenPosDelivery()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(stringResource(R.string.caller_id_save_and_open_delivery), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRegisterDialog = false
                        partiesViewModel.dismissIncomingCall()
                    },
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(stringResource(R.string.common_cancel), color = PosDanger, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }

    // -------------------------------------------------------------
    // نافذة تعديل بيانات عميل مسجل
    // -------------------------------------------------------------
    if (showEditDialog) {
        val currState = callState
        var editName by remember(currState) { mutableStateOf(currState?.customer?.name ?: resources.getString(R.string.caller_id_delivery_customer)) }
        var editPhone by remember(currState) { mutableStateOf(currState?.phoneNumber ?: "") }
        var editAddress by remember(currState) { mutableStateOf(currState?.customer?.address ?: "") }
        var editNotes by remember(currState) { mutableStateOf(currState?.customer?.notes ?: "") }

        FullScreenAlert(
            onDismissRequest = { showEditDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.caller_id_components_10),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = { showEditDialog = false },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = PosDanger)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(stringResource(R.string.common_7), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text(stringResource(R.string.common_3), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editAddress,
                        onValueChange = { editAddress = it },
                        label = { Text(stringResource(R.string.caller_id_components_9), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text(stringResource(R.string.caller_id_components_22), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditDialog = false
                        partiesViewModel.saveCustomerFromCall(editName, editPhone, editAddress, editNotes) {
                            Toast.makeText(context, resources.getString(R.string.caller_id_customer_updated), Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(stringResource(R.string.caller_id_save_updates), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }, modifier = Modifier.height(44.dp)) {
                    Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }
}
