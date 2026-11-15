package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.AdminPanelSettings
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Key
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.Security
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
import com.moamen.pos.ui.viewmodel.PosViewModel

private const val ROLE_ADMIN = UserRole.ADMIN
private const val CANCEL_TEXT = "إلغاء"
private const val ADMIN_CANNOT_DISABLE_MESSAGE = "لا يمكن تعطيل حساب المدير العام الرئيسي!"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserPermissionsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    var showAddUserDialog by remember { mutableStateOf(false) }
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
                                viewModel.updateUser(user.copy(isActive = active))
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
                viewModel.addUser(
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
                viewModel.updateUser(updatedUser) { success, msg ->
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
                viewModel.updateUser(user.copy(passwordHash = newPass)) { _, _ ->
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
                        viewModel.deleteUser(user.id) { _, msg ->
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
                            )
                            if (isCurrentLoggedIn) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PosSuccess.copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = "المستخدم الحالي",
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
                            text = "اسم الدخول: @${user.username} | الدور: ${getRoleArabicName(user.role)}",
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
            Text("الصلاحيات الممنوحة:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (user.canAccessPos) PermissionBadge("نقطة البيع 🛒", PosPrimary)
                if (user.canAccessInventory) PermissionBadge("المخزون 📦", Emerald600)
                if (user.canAccessReports) PermissionBadge("التقارير 📊", Violet600)
                if (user.canAccessPurchases) PermissionBadge("المشتريات 🛍️", Amber600)
                if (user.canAccessCashSafe) PermissionBadge("الصندوق 💰", Sky600)
                if (user.canAccessExpenses) PermissionBadge("المصروفات 💸", Rose600)
                if (user.canAccessReturns) PermissionBadge("المرتجعات 🔄", Pink600)
                if (user.canAccessRecipes) PermissionBadge("الرسيبي 📖", Indigo700)
                if (user.canAccessShifts) PermissionBadge("الورديات ⏱️", Teal600)
                if (user.canAccessSettings) PermissionBadge("الإعدادات ⚙️", MaterialTheme.colorScheme.onSurfaceVariant)
                if (user.canSellOnCredit) PermissionBadge("بيع آجل 📒", Rose600)
                if (user.canManageUsers) PermissionBadge("إدارة المستخدمين 👥", Amber700)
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
                    Text("كلمة المرور", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }

                Button(
                    onClick = onEditPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("الصلاحيات", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }

                if (user.username != "admin") {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = PosDanger.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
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

@Composable
fun ChangePasswordDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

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
                        .padding(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "تغيير كلمة المرور: ${user.displayName}",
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
                        label = { Text("كلمة المرور الجديدة", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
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
                        label = { Text("تأكيد كلمة المرور", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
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
                            Text("إلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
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
                            Text("حفظ", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
