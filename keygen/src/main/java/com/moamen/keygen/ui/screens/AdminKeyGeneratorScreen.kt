package com.moamen.keygen.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moamen.keygen.R
import com.moamen.keygen.util.LicenseAdmin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.PrivateKey

@Composable
fun AdminKeyGeneratorScreen() {
    val context = LocalContext.current
    var hasKey by remember { mutableStateOf(LicenseAdmin.hasKey(context)) }
    var privateKey by remember { mutableStateOf<PrivateKey?>(null) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("مولّد مفاتيح التفعيل", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "الإصدار ${LicenseAdmin.VERSION} · بصمة المفاتيح: ${LicenseAdmin.keyFingerprint()}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.height(16.dp))

        val key = privateKey
        when {
            key != null -> {
                GeneratorForm(key)
            }

            hasKey -> {
                UnlockForm(onUnlocked = { privateKey = it })
            }

            else -> {
                SetupForm(onReady = {
                    hasKey = true
                    privateKey = it
                })
            }
        }
    }
}

// ------------------------------------------------------------------
// إعداد أول مرة: كلمة مرور فقط
// ------------------------------------------------------------------

@Composable
private fun SetupForm(onReady: (PrivateKey) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pass1 by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text(
        "أول تشغيل: اكتب كلمة مرور (${LicenseAdmin.MIN_PASSPHRASE} حرفاً على الأقل). " +
            "ستُطلب منك كل مرة تفتح فيها المولّد. لا تُحفظ في أي مكان، فلو نسيتها ثبّت المولّد من جديد واكتب كلمة جديدة، " +
            "والمفاتيح التي أصدرتها قبل ذلك تظل صالحة.",
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = pass1,
        onValueChange = {
            pass1 = it
            error = null
        },
        label = { Text("كلمة المرور") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = pass2,
        onValueChange = {
            pass2 = it
            error = null
        },
        label = { Text("أعد كتابتها") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Button(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            if (pass1.length < LicenseAdmin.MIN_PASSPHRASE) {
                error = "كلمة المرور قصيرة، ${LicenseAdmin.MIN_PASSPHRASE} حرفاً على الأقل"
            } else if (pass1 != pass2) {
                error = "كلمتا المرور غير متطابقتين"
            } else {
                busy = true
                error = null
                scope.launch {
                    val result =
                        withContext(Dispatchers.Default) {
                            runCatching {
                                LicenseAdmin.createKey(context, pass1)
                                LicenseAdmin.unlock(context, pass1)
                            }
                        }
                    busy = false
                    result
                        .onSuccess {
                            pass1 = ""
                            pass2 = ""
                            onReady(it)
                        }.onFailure { error = "تعذر الإعداد" }
                }
            }
        },
    ) { Text(if (busy) "جاري الإعداد..." else "حفظ والبدء") }

    if (error != null) {
        Spacer(Modifier.height(8.dp))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

// ------------------------------------------------------------------
// فتح الختم
// ------------------------------------------------------------------

@Composable
private fun UnlockForm(onUnlocked: (PrivateKey) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = password,
        onValueChange = {
            password = it
            error = null
        },
        label = { Text("كلمة المرور") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        isError = error != null,
        supportingText = { error?.let { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Button(
        enabled = password.isNotEmpty() && !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            scope.launch {
                // فك التشفير ثقيل عمداً (ثانية أو أكثر)، فيتم خارج الـ Main thread
                val result =
                    withContext(Dispatchers.Default) {
                        runCatching { LicenseAdmin.unlock(context, password) }
                    }
                busy = false
                result
                    .onSuccess {
                        password = ""
                        onUnlocked(it)
                    }.onFailure { error = "كلمة المرور غير صحيحة" }
            }
        },
    ) { Text(if (busy) "جاري الفتح..." else "فتح") }
}

// ------------------------------------------------------------------
// إصدار المفاتيح
// ------------------------------------------------------------------

/** أقصى مدة مسموحة لمفتاح غير دائم بالأيام. */
private const val MAX_LICENSE_DAYS = 3650

/** مدخلات نموذج الإصدار كما كتبها المشرف. */
private class IssueRequest(
    val device: String,
    val name: String,
    val daysText: String,
    val lifetime: Boolean,
    val plan: String,
)

/** نتيجة محاولة الإصدار: رسالة خطأ أو مفتاح، وليس الاثنين معاً. */
private class IssueOutcome(
    val error: String?,
    val key: String?,
)

/** يتحقق من المدخلات ويصدر المفتاح ويسجّله في السجل المحلي. */
private fun issueKey(
    context: Context,
    key: PrivateKey,
    request: IssueRequest,
): IssueOutcome {
    val days: Int? = if (request.lifetime) null else request.daysText.toIntOrNull()
    val daysOk = request.lifetime || (days != null && days in 1..MAX_LICENSE_DAYS)
    val deviceClean = LicenseAdmin.normalizeDevice(request.device)
    return when {
        !daysOk -> {
            IssueOutcome("المدة من 1 إلى 3650 يوماً", null)
        }

        deviceClean == null -> {
            IssueOutcome("كود الجهاز غير صالح (12 خانة مثل A1B2-C3D4-E5F6)", null)
        }

        else -> {
            val issued = LicenseAdmin.issue(key, deviceClean, days, request.plan)
            if (issued == null) {
                IssueOutcome("تعذر إصدار المفتاح، أعد تثبيت المولّد", null)
            } else {
                LicenseAdmin.log(context, request.name, deviceClean, days, request.plan)
                IssueOutcome(null, issued)
            }
        }
    }
}

/** اختيار خطة المفتاح (أساسية أو متقدمة). */
@Composable
private fun PlanSelector(
    plan: String,
    onPlanChange: (String) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.plan_label))
        Spacer(Modifier.width(8.dp))
        RadioButton(selected = plan == LicenseAdmin.PLAN_BASIC, onClick = { onPlanChange(LicenseAdmin.PLAN_BASIC) })
        Text(stringResource(R.string.plan_basic))
        Spacer(Modifier.width(8.dp))
        RadioButton(selected = plan == LicenseAdmin.PLAN_ADVANCED, onClick = { onPlanChange(LicenseAdmin.PLAN_ADVANCED) })
        Text(stringResource(R.string.plan_advanced))
    }
}

@Composable
private fun GeneratorForm(key: PrivateKey) {
    val context = LocalContext.current
    var device by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var daysText by remember { mutableStateOf("365") }
    var lifetime by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf(LicenseAdmin.PLAN_ADVANCED) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(LicenseAdmin.history(context)) }

    OutlinedTextField(
        value = device,
        onValueChange = {
            device = it
            error = null
        },
        label = { Text("كود جهاز العميل") },
        placeholder = { Text("A1B2-C3D4-E5F6") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("اسم العميل") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = daysText,
            onValueChange = {
                daysText = it.filter(Char::isDigit)
                error = null
            },
            enabled = !lifetime,
            label = { Text("المدة بالأيام") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Checkbox(checked = lifetime, onCheckedChange = { lifetime = it })
        Text("دائم")
    }
    PlanSelector(plan = plan, onPlanChange = { plan = it })

    if (error != null) {
        Spacer(Modifier.height(8.dp))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            val request = IssueRequest(device, name, daysText, lifetime, plan)
            val outcome = issueKey(context, key, request)
            error = outcome.error
            result = outcome.key
            if (outcome.key != null) history = LicenseAdmin.history(context)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("توليد المفتاح") }

    val shown = result
    if (shown != null) {
        Spacer(Modifier.height(16.dp))
        Text("مفتاح التفعيل:", style = MaterialTheme.typography.titleSmall)
        SelectionContainer {
            Text(shown, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copyText(context, "license", shown) }) { Text("نسخ") }
            OutlinedButton(onClick = { shareText(context, "مفتاح التفعيل:\n$shown") }) { Text("مشاركة (واتساب)") }
        }
    }

    if (history.isNotEmpty()) {
        Spacer(Modifier.height(24.dp))
        Text("آخر المفاتيح الصادرة من هذا الجهاز:", style = MaterialTheme.typography.titleSmall)
        history.take(10).forEach {
            val exp = if (it.expiry == "NEVER") "دائم" else it.expiry
            val planLabel =
                when (it.plan) {
                    LicenseAdmin.PLAN_BASIC -> stringResource(R.string.plan_basic)
                    LicenseAdmin.PLAN_ADVANCED -> stringResource(R.string.plan_advanced)
                    else -> "—"
                }
            Text(
                "${it.date} | ${it.name.ifBlank { "—" }} | ${it.device} | $exp | $planLabel",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

// ------------------------------------------------------------------

private fun copyText(
    context: Context,
    label: String,
    text: String,
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
}

private fun shareText(
    context: Context,
    text: String,
) {
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    context.startActivity(Intent.createChooser(send, "إرسال"))
}
