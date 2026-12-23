package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.theme.PosPrimary

// =============================================================================
// نافذة تبديل الكاشير / المستخدم السريع
// =============================================================================
@Composable
fun SwitchCashierDialog(
    currentName: String,
    registeredUsers: List<User> = emptyList(),
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var customName by rememberSaveable { mutableStateOf("") }

    FullScreenWindow(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.shifts_switch_cashier_dialog_5),
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                if (registeredUsers.isNotEmpty()) {
                    Text("اختر من الكاشيرات والمستخدمين المسجلين:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(if (registeredUsers.size > 4) 220.dp else Dp.Unspecified),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(registeredUsers, key = { LazyKeys.user(it.id) }) { user ->
                            val displayNameWithRole =
                                if (user.displayName.isNotBlank()) {
                                    if (user.displayName.contains("(")) user.displayName else "${user.displayName} (${if (user.role == UserRole.ADMIN) "المدير المسؤول" else "كاشير"})"
                                } else {
                                    user.username
                                }

                            val isSelected = user.displayName == currentName || displayNameWithRole == currentName || user.username == currentName

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (isSelected) PosPrimary else MaterialTheme.colorScheme.outlineVariant),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelect(user.displayName.ifBlank { user.username }) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            tint = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = user.displayName.ifBlank { user.username },
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                            )
                                            Text(
                                                text = if (user.role == UserRole.ADMIN) "مدير نظام" else "كاشير/مستخدم",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "الكاشير المحدد", tint = PosPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.shifts_switch_cashier_dialog_7),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("أو أدخل اسماً مخصصاً:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("مثلاً: خالد إبراهيم", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                    )
                    Button(
                        onClick = { if (customName.isNotBlank()) onSelect(customName.trim()) },
                        shape = RoundedCornerShape(10.dp),
                        enabled = customName.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.common_save), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                }
            }
        }
    }
}
