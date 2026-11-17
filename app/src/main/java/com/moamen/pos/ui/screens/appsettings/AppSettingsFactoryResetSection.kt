package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.RestartAlt
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsFactoryResetSection(
    uiState: AppSettingsScreenState,
    context: Context,
    syncBackupViewModel: SyncBackupViewModel,
    onBack: () -> Unit,
) {
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 8. تهيئة المصنع ومسح البيانات بالكامل (Factory Reset)
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.FACTORY)) {
        item {
            CategoryHeader(
                title = "تهيئة المصنع ومسح البيانات بالكامل",
                subtitle = "حذف كافة البيانات والفواتير والمستخدمين لإعادة تهيئة النظام كأنه جديد",
                icon = Icons.Default.RestartAlt,
                iconColor = PosDanger,
            )
        }

        item {
            var showConfirmResetDialog by rememberSaveable { mutableStateOf(false) }

            SettingsCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "تحذير: هذا الإجراء سيقوم بحذف كافة الفواتير والمبيعات والمخازن والوردية الحالية وحسابات الكاشير تماماً. لا يمكن التراجع عن هذا الإجراء بعد تنفيذه.",
                        fontSize = 12.sp,
                        color = PosDanger,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = { showConfirmResetDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("factory_reset_button"),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تهيئة المصنع وحذف البيانات بالكامل", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (showConfirmResetDialog) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showConfirmResetDialog = false },
                    icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = PosDanger, modifier = Modifier.size(36.dp)) },
                    title = { Text("تأكيد تهيئة المصنع ومسح البيانات؟", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                    text = {
                        Text(
                            "هل أنت متأكد تماماً من رغبتك في حذف وتصفير قاعدة البيانات بالكامل؟ سيتم تسجيل خروجك وسيعود التطبيق لحالته الأولية لإنشاء حساب المدير والوردية من جديد.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showConfirmResetDialog = false
                                syncBackupViewModel.factoryResetApp { success ->
                                    if (success) {
                                        Toast.makeText(context, "تمت تهيئة المصنع وإعادة تعيين التطبيق بالكامل بنجاح!", Toast.LENGTH_LONG).show()
                                        onBack()
                                    } else {
                                        Toast.makeText(context, "فشلت عملية إعادة التعيين، يرجى المحاولة لاحقاً.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                        ) {
                            Text("نعم، تهيئة المصنع والمسح", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { showConfirmResetDialog = false }) {
                            Text("إلغاء")
                        }
                    },
                )
            }
        }
    }
}
