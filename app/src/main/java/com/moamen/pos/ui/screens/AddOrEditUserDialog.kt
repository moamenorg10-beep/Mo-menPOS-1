package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.ui.theme.PosPrimary

@Composable
fun AddOrEditUserDialog(
    user: User?,
    onDismiss: () -> Unit,
    onSave: (User) -> Unit,
) {
    val isEdit = user != null

    var username by remember { mutableStateOf(user?.username ?: "") }
    var displayName by remember { mutableStateOf(user?.displayName ?: "") }
    var password by remember { mutableStateOf(user?.passwordHash ?: "") }
    var role by remember { mutableStateOf(user?.role ?: UserRole.CASHIER) }

    var canAccessPos by remember { mutableStateOf(user?.canAccessPos ?: true) }
    var canAccessInventory by remember { mutableStateOf(user?.canAccessInventory ?: (role == UserRole.ADMIN || role == UserRole.INVENTORY_MANAGER)) }
    var canAccessReports by remember { mutableStateOf(user?.canAccessReports ?: (role == UserRole.ADMIN || role == UserRole.SUPERVISOR)) }
    var canAccessPurchases by remember { mutableStateOf(user?.canAccessPurchases ?: (role == UserRole.ADMIN || role == UserRole.INVENTORY_MANAGER)) }
    var canAccessExpenses by remember { mutableStateOf(user?.canAccessExpenses ?: (role == UserRole.ADMIN || role == UserRole.SUPERVISOR)) }
    var canAccessCashSafe by remember { mutableStateOf(user?.canAccessCashSafe ?: (role == UserRole.ADMIN || role == UserRole.SUPERVISOR)) }
    var canAccessReturns by remember { mutableStateOf(user?.canAccessReturns ?: true) }
    var canAccessRecipes by remember { mutableStateOf(user?.canAccessRecipes ?: (role == UserRole.ADMIN || role == UserRole.INVENTORY_MANAGER)) }
    var canAccessShifts by remember { mutableStateOf(user?.canAccessShifts ?: true) }
    var canAccessSettings by remember { mutableStateOf(user?.canAccessSettings ?: (role == UserRole.ADMIN)) }
    var canManageUsers by remember { mutableStateOf(user?.canManageUsers ?: (role == UserRole.ADMIN)) }
    var canSellOnCredit by remember { mutableStateOf(user?.canSellOnCredit ?: (role == UserRole.ADMIN || role == UserRole.SUPERVISOR)) }

    fun applyPreset(presetRole: String) {
        role = presetRole
        when (presetRole) {
            "ADMIN" -> {
                canAccessPos = true
                canAccessInventory = true
                canAccessReports = true
                canAccessPurchases = true
                canAccessExpenses = true
                canAccessCashSafe = true
                canAccessReturns = true
                canAccessRecipes = true
                canAccessShifts = true
                canAccessSettings = true
                canManageUsers = true
                canSellOnCredit = true
            }

            "CASHIER" -> {
                canAccessPos = true
                canAccessInventory = false
                canAccessReports = false
                canAccessPurchases = false
                canAccessExpenses = false
                canAccessCashSafe = false
                canAccessReturns = true
                canAccessRecipes = false
                canAccessShifts = true
                canAccessSettings = false
                canManageUsers = false
                canSellOnCredit = false
            }

            "SUPERVISOR" -> {
                canAccessPos = true
                canAccessInventory = true
                canAccessReports = true
                canAccessPurchases = true
                canAccessExpenses = true
                canAccessCashSafe = true
                canAccessReturns = true
                canAccessRecipes = true
                canAccessShifts = true
                canAccessSettings = false
                canManageUsers = false
                canSellOnCredit = true
            }

            "INVENTORY_MANAGER" -> {
                canAccessPos = false
                canAccessInventory = true
                canAccessReports = false
                canAccessPurchases = true
                canAccessExpenses = false
                canAccessCashSafe = false
                canAccessReturns = false
                canAccessRecipes = true
                canAccessShifts = false
                canAccessSettings = false
                canManageUsers = false
                canSellOnCredit = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(vertical = 16.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = if (isEdit) "تعديل مستخدم وصلاحياته" else "إضافة مستخدم جديد",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("الاسم الظاهر", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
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
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("اسم المستخدم", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                        singleLine = true,
                        enabled = !isEdit || user.username != "admin",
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

                    if (!isEdit) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("كلمة المرور", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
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
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // قوالب الأدوار السريعة
                    Text("قوالب الصلاحيات الجاهزة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            "ADMIN" to "مدير عام",
                            "CASHIER" to "كاشير",
                            "SUPERVISOR" to "مشرف",
                            "INVENTORY_MANAGER" to "مخازن",
                        ).forEach { (rKey, rLabel) ->
                            FilterChip(
                                selected = role == rKey,
                                onClick = { applyPreset(rKey) },
                                label = { Text(rLabel, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PosPrimary,
                                        selectedLabelColor = Color.White,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("تخصيص الصلاحيات الفردية بالتفصيل:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    Spacer(modifier = Modifier.height(8.dp))

                    PermissionSwitchRow("نقطة البيع والكاشير (POS)", canAccessPos) { canAccessPos = it }
                    PermissionSwitchRow("المخزون والمواد الخام وتنبيهات النقص", canAccessInventory) { canAccessInventory = it }
                    PermissionSwitchRow("الاستعلامات والتقارير المالية والأرباح", canAccessReports) { canAccessReports = it }
                    PermissionSwitchRow("المشتريات وفواتير الموردين", canAccessPurchases) { canAccessPurchases = it }
                    PermissionSwitchRow("الصندوق وحركة الخزينة والدرج", canAccessCashSafe) { canAccessCashSafe = it }
                    PermissionSwitchRow("تسجيل المصروفات النثرية", canAccessExpenses) { canAccessExpenses = it }
                    PermissionSwitchRow("المرتجعات واسترجاع الفواتير", canAccessReturns) { canAccessReturns = it }
                    PermissionSwitchRow("محرك الرسيبي وحساب تكلفة الوجبات BOM", canAccessRecipes) { canAccessRecipes = it }
                    PermissionSwitchRow("إدارة الورديات وتقارير Z و X", canAccessShifts) { canAccessShifts = it }
                    PermissionSwitchRow("الإعدادات العامة والنسخ الاحتياطي", canAccessSettings) { canAccessSettings = it }
                    PermissionSwitchRow("البيع الآجل على حساب العميل", canSellOnCredit) { canSellOnCredit = it }
                    PermissionSwitchRow("إدارة المستخدمين وتعديل الصلاحيات", canManageUsers) { canManageUsers = it }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (displayName.isNotBlank() && username.isNotBlank()) {
                                    val finalUser =
                                        user?.copy(
                                            displayName = displayName,
                                            username = username,
                                            role = role,
                                            canAccessPos = canAccessPos,
                                            canAccessInventory = canAccessInventory,
                                            canAccessReports = canAccessReports,
                                            canAccessPurchases = canAccessPurchases,
                                            canAccessExpenses = canAccessExpenses,
                                            canAccessCashSafe = canAccessCashSafe,
                                            canAccessReturns = canAccessReturns,
                                            canAccessRecipes = canAccessRecipes,
                                            canAccessShifts = canAccessShifts,
                                            canAccessSettings = canAccessSettings,
                                            canManageUsers = canManageUsers,
                                            canSellOnCredit = canSellOnCredit,
                                        ) ?: User(
                                            displayName = displayName,
                                            username = username,
                                            passwordHash = password,
                                            role = role,
                                            canAccessPos = canAccessPos,
                                            canAccessInventory = canAccessInventory,
                                            canAccessReports = canAccessReports,
                                            canAccessPurchases = canAccessPurchases,
                                            canAccessExpenses = canAccessExpenses,
                                            canAccessCashSafe = canAccessCashSafe,
                                            canAccessReturns = canAccessReturns,
                                            canAccessRecipes = canAccessRecipes,
                                            canAccessShifts = canAccessShifts,
                                            canAccessSettings = canAccessSettings,
                                            canManageUsers = canManageUsers,
                                            canSellOnCredit = canSellOnCredit,
                                        )
                                    onSave(finalUser)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        ) {
                            Text(if (isEdit) "حفظ التعديلات" else "إضافة المستخدم", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
