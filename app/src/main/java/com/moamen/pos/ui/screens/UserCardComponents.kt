package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.AdminPanelSettings
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Key
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo700
import com.moamen.pos.ui.theme.Pink600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.ui.theme.Violet600

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserCardItem(
    user: User,
    isCurrentLoggedIn: Boolean,
    onEditPermissions: () -> Unit,
    onChangePassword: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("user_card_${user.username}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border =
            BorderStroke(
                width = if (isCurrentLoggedIn) 1.5.dp else 1.dp,
                color = if (isCurrentLoggedIn) PosPrimary else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color =
                            when (user.role) {
                                ROLE_ADMIN -> PosPrimary.copy(alpha = 0.15f)
                                "SUPERVISOR" -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (user.role == ROLE_ADMIN) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                                contentDescription = null,
                                tint = if (user.role == ROLE_ADMIN) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user.displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isCurrentLoggedIn) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PosSuccess.copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.user_card_components_11),
                                        color = PosSuccess,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        Text(
                            text =
                                stringResource(
                                    R.string.user_card_components_3,
                                    user.username.toString(),
                                    getRoleArabicName(user.role).toString(),
                                ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // مفتاح تفعيل الحساب
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = user.isActive,
                        onCheckedChange = onToggleActive,
                        colors =
                            SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PosSuccess,
                            ),
                        modifier = Modifier.testTag("switch_active_${user.username}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // شارات الصلاحيات المفعلة
            Text(stringResource(R.string.user_card_components_7), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (user.canAccessPos) PermissionBadge(stringResource(R.string.user_card_components_19), PosPrimary)
                if (user.canAccessInventory) PermissionBadge(stringResource(R.string.user_card_components_9), Emerald600)
                if (user.canAccessReports) PermissionBadge(stringResource(R.string.user_card_components_5), Violet600)
                if (user.canAccessPurchases) PermissionBadge(stringResource(R.string.user_card_components_12), Amber600)
                if (user.canAccessCashSafe) PermissionBadge(stringResource(R.string.user_card_components_8), Sky600)
                if (user.canAccessExpenses) PermissionBadge(stringResource(R.string.user_card_components_13), Rose600)
                if (user.canAccessReturns) PermissionBadge(stringResource(R.string.user_card_components_10), Pink600)
                if (user.canAccessRecipes) PermissionBadge(stringResource(R.string.user_card_components_6), Indigo700)
                if (user.canAccessShifts) PermissionBadge(stringResource(R.string.user_card_components_14), Teal600)
                if (user.canAccessSettings) {
                    PermissionBadge(
                        stringResource(R.string.user_card_components_4),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (user.canSellOnCredit) PermissionBadge(stringResource(R.string.user_card_components_15), Rose600)
                if (user.canManageUsers) PermissionBadge(stringResource(R.string.user_card_components_2), Amber700)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // أزرار العمليات
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onChangePassword,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                    colors =
                        androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.common_14),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }

                Button(
                    onClick = onEditPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.user_card_components_1),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }

                if (user.username != "admin") {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = PosDanger.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChangePasswordDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    FullScreenWindow(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.user_card_components_17, user.displayName.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = PosPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            errorText = null
                        },
                        label = {
                            Text(
                                stringResource(R.string.user_card_components_18),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorText = null
                        },
                        label = {
                            Text(
                                stringResource(R.string.user_card_components_16),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = "⚠️ $errorText", color = PosDanger, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newPassword.isBlank()) {
                                    errorText = "يرجى إدخال كلمة المرور الجديدة"
                                } else if (newPassword != confirmPassword) {
                                    errorText = "كلمتا المرور غير متطابقتين!"
                                } else {
                                    onSave(newPassword.trim())
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        ) {
                            Text(stringResource(R.string.common_save), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
