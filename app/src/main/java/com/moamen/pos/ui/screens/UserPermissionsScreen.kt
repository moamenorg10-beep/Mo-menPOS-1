package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Security
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.SessionViewModel
import org.koin.androidx.compose.koinViewModel

internal const val ROLE_ADMIN = UserRole.ADMIN
private const val CANCEL_TEXT = "إلغاء"
private const val ADMIN_CANNOT_DISABLE_MESSAGE = "لا يمكن تعطيل حساب المدير العام الرئيسي!"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserPermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sessionViewModel: SessionViewModel = koinViewModel()
    val (allUsers, _, currentUser) = rememberSessionUsersState()

    var showAddUserDialog by rememberSaveable { mutableStateOf(false) }
    var userToEditPermissions by remember { mutableStateOf<User?>(null) }
    var userToChangePassword by remember { mutableStateOf<User?>(null) }
    var userToDelete by remember { mutableStateOf<User?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "إدارة المستخدمين والصلاحيات",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("permissions_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddUserDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_user_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة مستخدم جديد")
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            // بطاقة تعريفية
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = null,
                        tint = PosPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "نظام حماية الصلاحيات والأدوار",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "تحكم كامل فيما يراه الكاشير أو المشرف من فواتير ومخزون وتقارير وإعدادات",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // قائمة المستخدمين
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(allUsers, key = { LazyKeys.user(it.id) }) { user ->
                    val isCurrent = currentUser?.id == user.id
                    UserCardItem(
                        user = user,
                        isCurrentLoggedIn = isCurrent,
                        onEditPermissions = { userToEditPermissions = user },
                        onChangePassword = { userToChangePassword = user },
                        onToggleActive = { active ->
                            if (user.username == "admin" && !active) {
                                Toast.makeText(context, ADMIN_CANNOT_DISABLE_MESSAGE, Toast.LENGTH_SHORT).show()
                            } else {
                                sessionViewModel.updateUser(user.copy(isActive = active))
                            }
                        },
                        onDelete = {
                            if (user.username == "admin") {
                                Toast.makeText(context, "لا يمكن حذف حساب المدير العام الرئيسي!", Toast.LENGTH_SHORT).show()
                            } else {
                                userToDelete = user
                            }
                        },
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }

    // نافذة إضافة مستخدم جديد
    if (showAddUserDialog) {
        AddOrEditUserDialog(
            user = null,
            onDismiss = { showAddUserDialog = false },
            onSave = { newUser ->
                sessionViewModel.addUser(
                    username = newUser.username,
                    displayName = newUser.displayName,
                    password = newUser.passwordHash,
                    role = newUser.role,
                    canAccessPos = newUser.canAccessPos,
                    canAccessInventory = newUser.canAccessInventory,
                    canAccessReports = newUser.canAccessReports,
                    canAccessPurchases = newUser.canAccessPurchases,
                    canAccessExpenses = newUser.canAccessExpenses,
                    canAccessCashSafe = newUser.canAccessCashSafe,
                    canAccessReturns = newUser.canAccessReturns,
                    canAccessRecipes = newUser.canAccessRecipes,
                    canAccessShifts = newUser.canAccessShifts,
                    canAccessSettings = newUser.canAccessSettings,
                    canManageUsers = newUser.canManageUsers,
                    canSellOnCredit = newUser.canSellOnCredit,
                    onComplete = { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (success) showAddUserDialog = false
                    },
                )
            },
        )
    }

    // نافذة تعديل مستخدم وصلاحياته
    userToEditPermissions?.let { user ->
        AddOrEditUserDialog(
            user = user,
            onDismiss = { userToEditPermissions = null },
            onSave = { updatedUser ->
                sessionViewModel.updateUser(updatedUser) { success, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    userToEditPermissions = null
                }
            },
        )
    }

    // نافذة تغيير كلمة المرور
    userToChangePassword?.let { user ->
        ChangePasswordDialog(
            user = user,
            onDismiss = { userToChangePassword = null },
            onSave = { newPass ->
                sessionViewModel.updateUser(user.copy(passwordHash = newPass)) { _, _ ->
                    Toast.makeText(context, "تم تغيير كلمة المرور بنجاح للمستخدم ${user.displayName}!", Toast.LENGTH_SHORT).show()
                    userToChangePassword = null
                }
            },
        )
    }

    // تأكيد حذف المستخدم
    userToDelete?.let { user ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            title = { Text("حذف المستخدم: ${user.displayName}") },
            text = { Text("هل أنت متأكد من رغبتك في حذف هذا الحساب؟ لن يتمكن من تسجيل الدخول إلى النظام بعد ذلك.") },
            confirmButton = {
                Button(
                    onClick = {
                        sessionViewModel.deleteUser(user.id) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            userToDelete = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                ) {
                    Text("نعم، حذف الحساب")
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text(CANCEL_TEXT)
                }
            },
        )
    }
}

@Composable
fun PermissionBadge(
    title: String,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text = title,
            fontSize = 10.sp,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
            softWrap = false,
        )
    }
}

fun getRoleArabicName(role: String): String =
    when (role) {
        "ADMIN" -> "مدير عام (صلاحيات كاملة)"
        "CASHIER" -> "كاشير مبيعات"
        "SUPERVISOR" -> "مشرف فرع"
        "INVENTORY_MANAGER" -> "مسؤول مخازن ومشتريات"
        else -> role
    }

@Composable
fun PermissionSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PosPrimary,
                ),
        )
    }
}
