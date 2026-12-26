package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Verified
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber200
import com.moamen.pos.ui.theme.Amber50
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.Amber800
import com.moamen.pos.ui.theme.Emerald100
import com.moamen.pos.ui.theme.Emerald200
import com.moamen.pos.ui.theme.Emerald50
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.Emerald700
import com.moamen.pos.ui.theme.Emerald800
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Slate500
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.ui.theme.WhatsAppGreen
import com.moamen.pos.util.LicenseManager

/**
 * Software License & Activation Dialog for "تفعيل البرنامج"
 * أثناء التجربة: رسالة الوقت المتبقي + كود الجهاز + زرار واتساب + خانة المفتاح (مختصرة).
 */
@Composable
fun LicenseActivationDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val resources = LocalResources.current
    val state = remember { LicenseManager.check(context) }
    val isTrial = state.result == LicenseManager.Result.TRIAL
    val deviceCode = remember { LicenseManager.deviceCode(context) }
    var key by rememberSaveable { mutableStateOf("") }
    var keyError by remember { mutableStateOf<String?>(null) }

    FullScreenAlert(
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
                if (isTrial) {
                    stringResource(
                        R.string.license_activation_dialog_3,
                    )
                } else {
                    stringResource(R.string.license_activation_dialog_10)
                },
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
                            Text(
                                stringResource(R.string.license_activation_dialog_4),
                                fontWeight = FontWeight.Bold,
                                color = Amber700,
                                fontSize = 15.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (hoursLeft < 24) {
                                    stringResource(
                                        R.string.license_activation_dialog_13,
                                        hoursLeft.toString(),
                                    )
                                } else {
                                    stringResource(R.string.license_activation_dialog_14, state.daysLeft.toString())
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Amber800,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    // 2) كود الجهاز
                    Text(
                        stringResource(R.string.license_activation_dialog_12, deviceCode.toString()),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate600,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // 3) زرار واتساب
                    Button(
                        onClick = { openActivationWhatsApp(context, deviceCode) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(
                            stringResource(R.string.license_activation_dialog_1),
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
                        label = { Text(stringResource(R.string.activation_screen_1)) },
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
                            Text(
                                stringResource(R.string.license_activation_dialog_5),
                                fontWeight = FontWeight.Bold,
                                color = Emerald700,
                                fontSize = 15.sp,
                            )
                            val planDesc =
                                if (state.plan !=
                                    null
                                ) {
                                    stringResource(R.string.license_activation_dialog_7, state.plan.toString())
                                } else {
                                    stringResource(R.string.license_activation_dialog_6)
                                }
                            Text(planDesc, fontSize = 11.sp, color = Emerald800)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        stringResource(R.string.license_activation_dialog_12, deviceCode.toString()),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate600,
                    )
                    val expText =
                        if (state.expiry != null) {
                            stringResource(
                                R.string.license_activation_dialog_11,
                                state.expiry.toString(),
                            )
                        } else {
                            stringResource(R.string.license_activation_dialog_2)
                        }
                    Text(expText, fontSize = 11.sp, color = Slate500)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.license_activation_dialog_9),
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
                            Toast.makeText(context, resources.getString(R.string.activation_screen_activated_success), Toast.LENGTH_LONG).show()
                            onDismiss()
                        } else {
                            keyError =
                                when (result.result) {
                                    LicenseManager.Result.WRONG_DEVICE -> resources.getString(R.string.activation_screen_error_wrong_device)
                                    LicenseManager.Result.EXPIRED -> resources.getString(R.string.activation_screen_error_expired)
                                    LicenseManager.Result.CLOCK_TAMPERED -> resources.getString(R.string.activation_screen_error_clock_tampered)
                                    else -> resources.getString(R.string.license_activation_error_invalid_key)
                                }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isTrial) Amber600 else PosSuccess),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text(
                    if (hasKey) stringResource(R.string.license_activation_dialog_8) else stringResource(R.string.common_28),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

/**
 * Help & Support Dialog for "المساعدة"
 */
