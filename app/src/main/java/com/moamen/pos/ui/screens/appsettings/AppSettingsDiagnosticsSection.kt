package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.DiagnosticsExporter
import com.moamen.pos.util.createDiagnosticsExporter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * قسم «ملف التشخيص» (خطة 5.3) في تبويب البيانات: زر يحفظ سجل الأخطاء وتقارير الانهيار في ملف نصي يختار المستخدم
 * مكانه (نافذة الحفظ المعتادة في أندرويد)، ليرسله للدعم الفني. التطبيق يعمل بلا إنترنت ولا يرسل أي شيء بنفسه.
 * نصوص القسم وكلمات بحثه في `strings.xml` (قاعدة `no-arabic-literals`).
 *
 * اسم الدالة بحرف صغير عمدًا: detekt `FunctionNaming` يرفض الأسماء الكبيرة لدوال لا تحمل `@Composable`، ولا يتسع
 * الـ baseline لمخالفات جديدة. لذلك لا توجد هنا دالة composable منفصلة: كل شيء داخل `item`.
 */
fun LazyListScope.appSettingsDiagnosticsSection(
    uiState: AppSettingsScreenState,
    context: Context,
) {
    val searchQuery by uiState.searchQuery
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, context.getString(R.string.settings_diagnostics_keywords))) {
        item {
            CategoryHeader(
                title = stringResource(R.string.settings_diagnostics_title),
                subtitle = stringResource(R.string.settings_diagnostics_subtitle),
                icon = Icons.Default.Assessment,
                iconColor = Sky600,
            )
        }
        item {
            val scope = rememberCoroutineScope()
            val exporter = remember(context) { createDiagnosticsExporter(context) }
            val exportLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/plain"),
                ) { uri: Uri? ->
                    // الملف يُبنى بعد أن يختار المستخدم المكان، فيضم آخر ما سُجّل حتى هذه اللحظة.
                    if (uri != null) scope.launch { saveDiagnostics(context, uri, exporter) }
                }
            SettingsCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_diagnostics_hint),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { exportLauncher.launch(exporter.suggestedFileName()) },
                        modifier = Modifier.fillMaxWidth().testTag("export_diagnostics_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_diagnostics_export),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** يبني الملف على خيط IO ويكتبه في [uri] ثم يعرض نتيجة الحفظ. */
private suspend fun saveDiagnostics(
    context: Context,
    uri: Uri,
    exporter: DiagnosticsExporter,
) {
    val saved = withContext(AppDispatchers.io) { BackupHelper.writeTextToUri(context, uri, exporter.build()) }
    val message = if (saved) R.string.diagnostics_export_done else R.string.diagnostics_export_failed
    Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
}
