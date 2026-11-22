package com.moamen.pos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Clear
import com.moamen.pos.ui.icons.ContentCopy
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Key
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.icons.Send
import com.moamen.pos.ui.icons.Shield
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Blue400
import com.moamen.pos.ui.theme.Blue500
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Red400
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Sky400
import com.moamen.pos.ui.theme.Slate200
import com.moamen.pos.ui.theme.Slate400
import com.moamen.pos.ui.theme.Slate500
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.theme.Slate800
import com.moamen.pos.ui.theme.Slate900
import com.moamen.pos.ui.theme.WhatsAppGreen
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.LicenseManager
import com.moamen.pos.util.TrialServer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ActivationScreen(onActivated: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val code = remember { LicenseManager.deviceCode(context) }
    var key by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by rememberSaveable { mutableStateOf(0) }
    var checking by rememberSaveable { mutableStateOf(false) }

    // الحالة الحالية (تُعاد قراءتها بعد كل محاولة مزامنة مع الخادم)
    val state = remember(tick) { LicenseManager.check(context) }
    val noToken = remember(tick) { !LicenseManager.hasToken(context) }

    val notice =
        when (state.result) {
            LicenseManager.Result.TRIAL_EXPIRED -> {
                stringResource(R.string.activation_screen_6)
            }

            LicenseManager.Result.NEEDS_INTERNET -> {
                stringResource(R.string.activation_screen_15)
            }

            LicenseManager.Result.CLOCK_TAMPERED -> {
                stringResource(R.string.activation_screen_9)
            }

            else -> {
                null
            }
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Slate900,
                                Slate800,
                            ),
                    ),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Card(
                modifier =
                    Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = Slate800.copy(alpha = 0.95f),
                    ),
                border = BorderStroke(1.dp, Slate700),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // أيقونة الرأس الاحترافية
                    Surface(
                        shape = CircleShape,
                        color = Blue500.copy(alpha = 0.15f),
                        border = BorderStroke(1.5.dp, Blue500.copy(alpha = 0.4f)),
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Blue400,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.activation_screen_8),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )

                    Text(
                        text = stringResource(R.string.activation_screen_14),
                        fontSize = 12.sp,
                        color = Slate400,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    // إشعار الحالة إن وجد (خطأ أو انتهاء التجربة)
                    AnimatedVisibility(
                        visible = notice != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Red500.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Red500.copy(alpha = 0.35f)),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Red400,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = notice ?: "",
                                    color = Red300,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // زر إعادة التحقق / المزامنة مع الخادم
                    if (noToken || state.result == LicenseManager.Result.CLOCK_TAMPERED) {
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            enabled = !checking,
                            onClick = {
                                checking = true
                                scope.launch {
                                    val synced = withContext(AppDispatchers.io) { TrialServer.sync(context) }
                                    checking = false
                                    if (LicenseManager.isActivated(context)) {
                                        onActivated()
                                    } else {
                                        if (!synced) {
                                            Toast
                                                .makeText(
                                                    context,
                                                    "تعذّر الاتصال بالخادم. تأكد من الإنترنت وحاول مرة أخرى",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                        }
                                        tick++
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Sky400.copy(alpha = 0.6f)),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor = Sky400,
                                ),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            if (checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Sky400,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.activation_screen_10), fontSize = 13.sp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.activation_screen_4), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // بطاقة كود الجهاز
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Slate900,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = Sky400,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.activation_screen_11),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Slate400,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Device Code", code))
                                        Toast.makeText(context, "تم نسخ كود الجهاز بنجاح", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = stringResource(R.string.activation_screen_13),
                                        tint = Slate400,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            SelectionContainer {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Sky400,
                                    letterSpacing = 2.sp,
                                )
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.activation_screen_2) + LicenseManager.keyFingerprint(),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Slate400,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // زر واتساب مباشر لإرسال كود الجهاز
                    Button(
                        onClick = { openActivationWhatsApp(context, code) },
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.activation_screen_12),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    // فاصل أنيق
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(Slate700),
                        )
                        Text(
                            text = stringResource(R.string.activation_screen_3),
                            fontSize = 11.sp,
                            color = Slate500,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(Slate700),
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // حقل إدخال المفتاح
                    OutlinedTextField(
                        value = key,
                        onValueChange = {
                            key = it
                            error = null
                        },
                        label = { Text(stringResource(R.string.activation_screen_1)) },
                        placeholder = { Text("XXXX.XXXX...", color = Slate600) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Key,
                                contentDescription = null,
                                tint = if (error != null) Red400 else Sky400,
                            )
                        },
                        trailingIcon = {
                            if (key.isNotEmpty()) {
                                IconButton(onClick = {
                                    key = ""
                                    error = null
                                }) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.common_clear),
                                        tint = Slate500,
                                    )
                                }
                            }
                        },
                        isError = error != null,
                        supportingText = {
                            if (error != null) {
                                Text(
                                    text = error ?: "",
                                    color = Red400,
                                    fontSize = 11.sp,
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Blue500,
                                unfocusedBorderColor = Slate700,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Slate200,
                                focusedContainerColor = Slate900,
                                unfocusedContainerColor = Slate900,
                                focusedLabelColor = Blue400,
                                unfocusedLabelColor = Slate400,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(14.dp))

                    // زر التفعيل النهائي
                    Button(
                        enabled = key.isNotBlank(),
                        onClick = {
                            val result = LicenseManager.activate(context, key)
                            if (result.result == LicenseManager.Result.VALID) {
                                Toast.makeText(context, "تم تفعيل البرنامج بنجاح! مرحباً بك.", Toast.LENGTH_LONG).show()
                                onActivated()
                            } else {
                                error =
                                    when (result.result) {
                                        LicenseManager.Result.WRONG_DEVICE -> "هذا المفتاح مخصص لجهاز آخر وليس لهذا الجهاز"
                                        LicenseManager.Result.EXPIRED -> "مفتاح التفعيل منتهي الصلاحية"
                                        LicenseManager.Result.CLOCK_TAMPERED -> "تاريخ الجهاز غير صحيح، يرجى ضبط الوقت"
                                        else -> "مفتاح غير صالح، تأكد من نسخه كاملاً بدون مسافات زائدة (بصمة التطبيق: ${LicenseManager.keyFingerprint()})"
                                    }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Blue500,
                                disabledContainerColor = Slate800,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.activation_screen_7),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.activation_screen_5),
                        fontSize = 10.sp,
                        color = Slate500,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
