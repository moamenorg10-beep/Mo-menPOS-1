package com.moamen.pos.sync

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * شاشة تجربة مؤقتة لتجربة ربط Drive على جهاز حقيقي (المرحلة 6، الخطوة الأولى من الخطة).
 * موجودة في نسخة debug فقط. تقرأ فقط ولا تكتب في Drive.
 * تُحذف أو تُستبدل بشاشة «ربط Drive» النهائية بعد نتيجة التجربة.
 */
class DriveExperimentActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = DriveAuthStore(applicationContext)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DriveExperimentScreen(store)
                }
            }
        }
    }
}

@Composable
private fun DriveExperimentScreen(store: DriveAuthStore) {
    val context = LocalContext.current
    val manager =
        remember {
            DriveAuthManager(store, GoogleDriveTokenSource(context.applicationContext))
        }
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf("جاهز. اختر الحساب أولاً.") }
    var linkedEmail by remember { mutableStateOf(manager.linkedEmail()) }
    var needsRelink by remember { mutableStateOf(manager.needsRelink()) }
    var pendingEmail by remember { mutableStateOf<String?>(null) }

    fun refreshState() {
        linkedEmail = manager.linkedEmail()
        needsRelink = manager.needsRelink()
    }

    // بعد شاشة الموافقة من Google: نعيد طلب الرمز للحساب نفسه.
    val consentLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val email = pendingEmail
            if (email == null) {
                status = "لا يوجد حساب معلّق"
            } else if (result.resultCode != Activity.RESULT_OK) {
                status = "أُلغيت الموافقة على الصلاحية"
            } else {
                scope.launch {
                    status = describeTokenResult(manager.linkAccount(email))
                    refreshState()
                }
            }
        }

    fun startLink(email: String) {
        pendingEmail = email
        scope.launch {
            val result = manager.linkAccount(email)
            if (result is DriveTokenResult.NeedsConsent && result.intent != null) {
                status = "يلزم موافقة على الصلاحية في شاشة Google"
                consentLauncher.launch(result.intent)
            } else {
                status = describeTokenResult(result)
            }
            refreshState()
        }
    }

    val pickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val email = DriveAccountPicker.emailFromResult(result.data)
            if (email == null) {
                status = "لم يُختر حساب"
            } else {
                status = "اخترت $email، جاري طلب الرمز..."
                startLink(email)
            }
        }

    fun listAppDataFiles() {
        status = "جاري طلب القائمة من Drive..."
        scope.launch {
            status =
                try {
                    val transport = DriveSyncTransport({ manager.accessTokenOrNull() })
                    val files = transport.listFiles(prefix = null, pageSize = 100, pageToken = null).files
                    "appDataFolder: ${files.size} ملف" +
                        files.joinToString("") { "\n- ${it.name} (${it.size} بايت)" }
                } catch (e: Exception) {
                    "فشل طلب القائمة: ${e.javaClass.simpleName}: ${e.message}"
                }
            refreshState()
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "تجربة ربط Drive (debug)")
        Text(text = "الحساب المربوط: ${linkedEmail ?: "لا يوجد"}")
        Text(text = "يلزم الربط من جديد: ${if (needsRelink) "نعم" else "لا"}")
        Text(text = "الحالة: $status")

        Button(onClick = {
            pickerLauncher.launch(DriveAccountPicker.chooseAccountIntent(linkedEmail))
        }) {
            Text("1) اختيار الحساب وطلب الصلاحية")
        }

        Button(onClick = { listAppDataFiles() }) {
            Text("2) قائمة ملفات appDataFolder")
        }

        Button(onClick = {
            manager.unlink()
            status = "تم فك الربط"
            refreshState()
        }) {
            Text("فك الربط")
        }
    }
}

private fun describeTokenResult(result: DriveTokenResult): String =
    when (result) {
        // لا نعرض قيمة الرمز نفسه، فقط طوله للتأكد من وصوله.
        is DriveTokenResult.Token -> "نجح: حُصل على رمز وصول (طول ${result.value.length}) وتم ربط الحساب"

        is DriveTokenResult.NeedsConsent -> "يلزم موافقة على الصلاحية"

        is DriveTokenResult.Invalid -> "الحساب غير صالح: ${result.message}"

        is DriveTokenResult.Transient -> "خطأ عابر: ${result.message}"
    }
