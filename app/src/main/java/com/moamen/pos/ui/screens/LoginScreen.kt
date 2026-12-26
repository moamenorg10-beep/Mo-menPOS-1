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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.moamen.pos.R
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
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.util.ImageStorage
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: PosViewModel,
    onLoginSuccess: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val (_, activeUsers, currentUser) = rememberSessionUsersState()
    val sessionViewModel: SessionViewModel = koinViewModel()
    // null = قاعدة البيانات لسه ما ردّتش. في الحالة دي نعتمد على آخر حالة معروفة بدل ما نفترض إن مفيش مستخدمين.
    val loadedUsers by sessionViewModel.usersOrNull.collectAsStateWithLifecycle()
    val allUsers = loadedUsers.orEmpty()
    val showInitialSetup = loadedUsers?.isEmpty() ?: !sessionViewModel.hadUsersLastTime
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // قائمة المستخدمين النشطين
    val availableUsers = if (activeUsers.isNotEmpty()) activeUsers else allUsers

    var selectedUser by remember(availableUsers) {
        mutableStateOf(
            currentUser ?: availableUsers.firstOrNull(),
        )
    }

    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun performLogin() {
        errorMessage = null
        val user = selectedUser
        if (user == null) {
            errorMessage = resources.getString(R.string.login_error_select_user)
            return
        }
        if (passwordInput.isBlank()) {
            errorMessage = resources.getString(R.string.login_error_enter_password)
            return
        }

        sessionViewModel.login(user.username, passwordInput) { result ->
            when (result) {
                LoginResult.SUCCESS -> {
                    Toast.makeText(context, resources.getString(R.string.login_welcome_user, user.displayName), Toast.LENGTH_SHORT).show()
                    onLoginSuccess()
                }

                LoginResult.INVALID_CREDENTIALS -> {
                    errorMessage = resources.getString(R.string.login_error_invalid_password)
                }

                LoginResult.TOO_MANY_ATTEMPTS -> {
                    val seconds = sessionViewModel.loginLockSecondsLeft(user.username)
                    errorMessage = resources.getString(R.string.login_error_too_many_attempts, seconds)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.login_screen_11),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = Color.White,
                            )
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
                                contentDescription = stringResource(R.string.login_screen_2),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = stringResource(R.string.login_screen_1),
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
                    text = stringResource(R.string.login_screen_14),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (showInitialSetup) {
                    InitialAdminSetupCard(onSetupComplete = onLoginSuccess)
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
                                text = stringResource(R.string.login_screen_12),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = PosPrimary,
                            )
                            Text(
                                text = stringResource(R.string.login_screen_5),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            // 1. القائمة المنسدلة لاختيار اسم المستخدم (Dropdown Menu)
                            Text(
                                text = stringResource(R.string.login_screen_7),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            SearchableDropdown(
                                label = stringResource(R.string.common_20),
                                options = availableUsers,
                                selectedOption = selectedUser,
                                onOptionSelected = { user ->
                                    selectedUser = user
                                    errorMessage = null
                                    passwordInput = ""
                                },
                                optionToString = { it.displayName },
                                itemSecondaryText = { "@${it.username}" },
                                placeholder = stringResource(R.string.login_screen_6),
                                searchPlaceholder = stringResource(R.string.login_screen_9),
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
                                                        "ADMIN" -> stringResource(R.string.add_or_edit_user_dialog_3)
                                                        "SUPERVISOR" -> stringResource(R.string.add_or_edit_user_dialog_4)
                                                        "INVENTORY_MANAGER" -> stringResource(R.string.add_or_edit_user_dialog_2)
                                                        else -> stringResource(R.string.common_31)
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
                                text = stringResource(R.string.login_screen_13),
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
                                label = { Text(stringResource(R.string.common_14), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = {
                                    Text(stringResource(R.string.login_screen_8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = PosPrimary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription =
                                                if (passwordVisible) {
                                                    stringResource(
                                                        R.string.login_screen_3,
                                                    )
                                                } else {
                                                    stringResource(R.string.login_screen_4)
                                                },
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
                                    text = stringResource(R.string.login_screen_10),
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
