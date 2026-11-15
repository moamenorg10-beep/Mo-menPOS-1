package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.AdminPanelSettings
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Lock
import com.moamen.pos.ui.icons.Login
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.icons.Visibility
import com.moamen.pos.ui.icons.VisibilityOff
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.LoginResult
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.ImageStorage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: PosViewModel,
    onLoginSuccess: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    // قائمة المستخدمين النشطين
    val availableUsers = if (activeUsers.isNotEmpty()) activeUsers else allUsers

    var selectedUser by remember(availableUsers) {
        mutableStateOf(
            currentUser ?: availableUsers.firstOrNull(),
        )
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun performLogin() {
        errorMessage = null
        val user = selectedUser
        if (user == null) {
            errorMessage = "يرجى اختيار اسم المستخدم من القائمة المنسدلة"
            return
        }
        if (passwordInput.isBlank()) {
            errorMessage = "يرجى كتابة كلمة المرور يدوياً"
            return
        }

        viewModel.login(user.username, passwordInput) { result ->
            when (result) {
                LoginResult.SUCCESS -> {
                    Toast.makeText(context, "مرحباً بك، ${user.displayName}!", Toast.LENGTH_SHORT).show()
                    onLoginSuccess()
                }

                LoginResult.INVALID_CREDENTIALS -> {
                    errorMessage = "كلمة المرور غير صحيحة، يرجى المحاولة مرة أخرى!"
                }

                LoginResult.TOO_MANY_ATTEMPTS -> {
                    val seconds = viewModel.loginLockSecondsLeft(user.username)
                    errorMessage = "محاولات خاطئة كثيرة. حاول مرة أخرى بعد $seconds ثانية."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "تسجيل الدخول وصلاحيات المستخدم",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // لوجو المتجر المعين من شاشة الإعدادات
                Surface(
                    shape = CircleShape,
                    color = PosPrimary.copy(alpha = 0.12f),
                    border = BorderStroke(2.dp, PosPrimary.copy(alpha = 0.35f)),
                    modifier =
                        Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .testTag("login_store_logo"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val resolvedLogo = ImageStorage.resolveImagePath(LocalContext.current, appSettings.storeLogoUri, "store_logo")
                        if (resolvedLogo.isNotBlank()) {
                            AsyncImage(
                                model = resolvedLogo,
                                contentDescription = "لوجو المتجر",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = "أيقونة المتجر",
                                tint = PosPrimary,
                                modifier = Modifier.size(48.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = appSettings.storeName.ifBlank { "Mo'menPOS" },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "نظام نقاط البيع وإدارة الصلاحيات والمطاعم",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (allUsers.isEmpty()) {
                    InitialAdminSetupCard(
                        viewModel = viewModel,
                        onSetupComplete = onLoginSuccess,
                    )
                } else {
                    // بطاقة تسجيل الدخول
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("login_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                        ) {
                            Text(
                                text = "تسجيل دخول المستخدم",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = PosPrimary,
                            )
                            Text(
                                text = "اختر المستخدم من القائمة ثم اكتب كلمة المرور يدوياً",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            // 1. القائمة المنسدلة لاختيار اسم المستخدم (Dropdown Menu)
                            Text(
                                text = "اسم المستخدم (قائمة منسدلة):",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            SearchableDropdown(
                                label = "اسم المستخدم",
                                options = availableUsers,
                                selectedOption = selectedUser,
                                onOptionSelected = { user ->
                                    selectedUser = user
                                    errorMessage = null
                                    passwordInput = ""
                                },
                                optionToString = { it.displayName },
                                itemSecondaryText = { "@${it.username}" },
                                placeholder = "اختر المستخدم...",
                                searchPlaceholder = "بحث بالاسم أو اسم المستخدم...",
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PosPrimary) },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .testTag("username_dropdown_box"),
                                customItemContent = { user, isSelected ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .testTag("user_item_${user.username}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                if (user.role == UserRole.ADMIN) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                                                contentDescription = null,
                                                tint = if (user.role == UserRole.ADMIN) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = user.displayName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = "@${user.username}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color =
                                                when (user.role) {
                                                    "ADMIN" -> PosPrimary.copy(alpha = 0.15f)
                                                    "SUPERVISOR" -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                        ) {
                                            Text(
                                                text =
                                                    when (user.role) {
                                                        "ADMIN" -> "مدير عام"
                                                        "SUPERVISOR" -> "مشرف"
                                                        "INVENTORY_MANAGER" -> "مخازن"
                                                        else -> "كاشير"
                                                    },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color =
                                                    when (user.role) {
                                                        "ADMIN" -> PosPrimary
                                                        "SUPERVISOR" -> MaterialTheme.colorScheme.onPrimaryContainer
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                },
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // 2. كتابة كلمة المرور يدوياً (Manual Password Entry)
                            Text(
                                text = "كلمة المرور (كتابة يدوية):",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    errorMessage = null
                                },
                                label = { Text("كلمة المرور", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("اكتب كلمة المرور...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = PosPrimary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                keyboardActions =
                                    KeyboardActions(
                                        onDone = { performLogin() },
                                    ),
                                shape = RoundedCornerShape(10.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PosPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    ),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .testTag("password_input_field"),
                            )

                            // عرض رسالة الخطأ إن وجدت
                            AnimatedVisibility(visible = errorMessage != null) {
                                errorMessage?.let { error ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "⚠️ $error",
                                        color = PosDanger,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // زر تسجيل الدخول
                            Button(
                                onClick = { performLogin() },
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("login_submit_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "تسجيل الدخول",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InitialAdminSetupCard(
    viewModel: PosViewModel,
    onSetupComplete: () -> Unit,
) {
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("initial_admin_setup_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text("إعداد حساب المدير", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PosPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("اسم المدير", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("اسم المستخدم", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text("كلمة المرور (8 أحرف فأكثر)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("initial_admin_password"),
            )
            errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, color = PosDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    viewModel.createInitialAdmin(username, displayName, password) { success, message ->
                        if (success) onSetupComplete() else errorMessage = message
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("initial_admin_setup_button"),
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("إنشاء الحساب", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
