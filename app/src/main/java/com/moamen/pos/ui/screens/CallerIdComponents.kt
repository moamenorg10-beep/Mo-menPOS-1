package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.activityPartiesViewModel
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.icons.Home
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.PersonAdd
import com.moamen.pos.ui.icons.Phone
import com.moamen.pos.ui.icons.PhoneInTalk
import com.moamen.pos.ui.icons.Star
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.Money

@Composable
fun CallerIdOverlay(
    viewModel: PosViewModel,
    onOpenPosDelivery: () -> Unit = {},
) {
    val partiesViewModel = activityPartiesViewModel()
    val context = LocalContext.current
    val callState by partiesViewModel.incomingCallState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // إزاحة النافذة لأسفل الهيدر تماماً (ارتفاع شريط الحالة + ارتفاع الهيدر 64dp + مسافة 12dp)
    val safeTopPadding = statusBarTop + 76.dp

    var showRegisterDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                    border =
                        BorderStroke(
                            1.5.dp,
                            if (isRegistered) PosSuccess.copy(alpha = 0.8f) else Amber500.copy(alpha = 0.8f),
                        ),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(16.dp),
                    ) {
                        // Top Bar: Call Icon, Phone Number, Customer Badge & Prominent Dismiss Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isRegistered) PosSuccess else Amber500,
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PhoneInTalk,
                                            contentDescription = stringResource(R.string.caller_id_components_20),
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(R.string.caller_id_components_21, state.phoneNumber.toString()),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isRegistered) PosSuccess.copy(alpha = 0.15f) else Amber500.copy(alpha = 0.15f),
                                            border = BorderStroke(1.dp, if (isRegistered) PosSuccess else Amber500),
                                        ) {
                                            Text(
                                                text = if (isRegistered) "⭐ عميل مسجل" else "🆕 رقم جديد",
                                                color = if (isRegistered) PosSuccess else Amber600,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Text(
                                        text = if (isRegistered) customer?.name ?: "" else stringResource(R.string.caller_id_components_6),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (isRegistered) PosPrimary else Amber600,
                                    )
                                }
                            }

                            // Prominent Close Button on Top Corner
                            Surface(
                                shape = CircleShape,
                                color = PosDanger.copy(alpha = 0.1f),
                                modifier =
                                    Modifier
                                        .size(36.dp)
                                        .clickable {
                                            showRegisterDialog = false
                                            showEditDialog = false
                                            partiesViewModel.dismissIncomingCall()
                                        }.testTag("close_caller_id_top_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.caller_id_components_5),
                                        tint = PosDanger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Customer Details & Delivery Address Panel
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "العنوان: ${if (isRegistered && !customer?.address.isNullOrBlank()) customer?.address else "غير مسجل (سيتم حفظه في الفاتورة)"}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            if (isRegistered && !customer?.notes.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = Amber500, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.common_16, customer?.notes.toString()),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.caller_id_components_8, state.pastOrdersCount.toString()),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(
                                    text = "إجمالي المشتريات: ${Money.format(state.totalSpent)} ${appSettings.currencySymbol}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PosPrimary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.setOrderType(OrderType.DELIVERY)
                                    if (customer != null) {
                                        viewModel.selectCustomer(customer)
                                    } else {
                                        viewModel.setCustomerDetails(state.phoneNumber, "")
                                    }
                                    partiesViewModel.dismissIncomingCall()
                                    onOpenPosDelivery()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                                shape = RoundedCornerShape(10.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("caller_id_open_delivery_btn"),
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فتح فاتورة دليفري", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            if (isRegistered) {
                                Button(
                                    onClick = { showEditDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("caller_id_edit_customer_btn"),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تعديل البيانات", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    onClick = { showRegisterDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Amber500),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("caller_id_register_customer_btn"),
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تسجيل عميل جديد", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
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

        AlertDialog(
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        placeholder = { Text("مثال: محمد عبد الله", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        placeholder = { Text("الشارع، رقم العمارة، رقم الشقة", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        placeholder = { Text("مثال: يفضل عدم الاتصال بعد 10", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        val nameToSave = newCustomerName.trim().ifBlank { "عميل ${newCustomerPhone.takeLast(4)}" }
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
                            Toast.makeText(context, "تم تسجيل العميل (${savedCustomer.name}) وربطه بالفاتورة بنجاح!", Toast.LENGTH_LONG).show()
                            onOpenPosDelivery()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("حفظ وفتح دليفري", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    Text("إلغاء", color = PosDanger, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }

    // -------------------------------------------------------------
    // نافذة تعديل بيانات عميل مسجل
    // -------------------------------------------------------------
    if (showEditDialog) {
        val currState = callState
        var editName by remember(currState) { mutableStateOf(currState?.customer?.name ?: "عميل دليفري") }
        var editPhone by remember(currState) { mutableStateOf(currState?.phoneNumber ?: "") }
        var editAddress by remember(currState) { mutableStateOf(currState?.customer?.address ?: "") }
        var editNotes by remember(currState) { mutableStateOf(currState?.customer?.notes ?: "") }

        AlertDialog(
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Toast.makeText(context, "تم تحديث بيانات العميل بنجاح!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("حفظ التحديثات", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }, modifier = Modifier.height(44.dp)) {
                    Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }
}
