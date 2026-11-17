package com.moamen.pos.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.CloudDownload
import com.moamen.pos.ui.icons.CloudUpload
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.PosWarning
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.BackupCrypto
import com.moamen.pos.util.BackupHelper
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val syncBackupViewModel: SyncBackupViewModel = activitySyncBackupViewModel()
    val context = LocalContext.current

    val customersViewModel: CustomersViewModel = koinViewModel()
    val inventoryViewModel: InventoryViewModel = koinViewModel()
    val ordersViewModel: OrdersViewModel = koinViewModel()
    val productsViewModel: ProductsViewModel = koinViewModel()
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val products by productsViewModel.products.collectAsStateWithLifecycle()
    val ingredients by inventoryViewModel.stockItems.collectAsStateWithLifecycle()
    val customers by customersViewModel.customers.collectAsStateWithLifecycle()
    val suppliers by suppliersViewModel.suppliers.collectAsStateWithLifecycle()
    val ordersCount by ordersViewModel.orderCount.collectAsStateWithLifecycle()

    // State for temporary content to save
    var pendingExportContent by remember { mutableStateOf<String?>(null) }
    var pendingExportMimeType by remember { mutableStateOf("application/json") }
    // State for restore confirmation
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var showEncryptPasswordDialog by remember { mutableStateOf(false) }
    var showDecryptPasswordDialog by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var pendingEnvelope by remember { mutableStateOf<String?>(null) }

    // Launcher to CREATE/SAVE a document (Full JSON Backup) to Phone storage or Google Drive
    val createDocumentLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(pendingExportMimeType),
        ) { uri: Uri? ->
            val exportContent = pendingExportContent
            if (uri != null && exportContent != null) {
                val success = BackupHelper.writeTextToUri(context, uri, exportContent)
                if (success) {
                    Toast.makeText(context, "تم حفظ الملف بنجاح على الهاتف / جوجل درايف!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "حدث خطأ أثناء كتابة وحفظ الملف", Toast.LENGTH_SHORT).show()
                }
            }
            pendingExportContent = null
        }
    // Launcher to OPEN/RESTORE Full JSON Backup
    val openFullBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                val content = BackupHelper.readTextFromUri(context, uri)
                if (!content.isNullOrBlank()) {
                    if (BackupCrypto.isEncrypted(content)) {
                        pendingEnvelope = content
                        showDecryptPasswordDialog = true
                    } else {
                        pendingRestoreJson = content
                        showRestoreConfirmDialog = true
                    }
                } else {
                    Toast.makeText(context, "الملف المحدد فارغ أو غير صالح", Toast.LENGTH_SHORT).show()
                }
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "النسخ الاحتياطي واسترجاع البيانات",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("backup_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // كارت إحصائية البيانات الحالية
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "حالة قاعدة البيانات الحالية",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PosSuccess.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    text = "محدثة ومحفوظة محلياً",
                                    color = PosSuccess,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DataStatItem(title = "المنتجات", count = "${products.size}")
                            DataStatItem(title = "المخزون", count = "${ingredients.size}")
                            DataStatItem(title = "العملاء", count = "${customers.size}")
                            DataStatItem(title = "الموردين", count = "${suppliers.size}")
                            DataStatItem(title = "الفواتير", count = "$ordersCount")
                        }
                    }
                }
            }

            // كارت حفظ نسخة احتياطية على الهاتف أو جوجل درايف
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = PosPrimary.copy(alpha = 0.12f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        tint = PosPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "حفظ نسخة احتياطية كاملة",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "على ذاكرة الهاتف أو مجلد Google Drive مباشرة",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "تقوم هذه العملية بإنشاء ملف نسخة احتياطية آمن وشامل يحتوي على كل المنتجات، المكونات، شجرة الوصفات، الفواتير، العملاء، الموردين، والمصروفات. يمكنك حفظه في Google Drive أو الهاتف ومشاركته.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    syncBackupViewModel.exportFullBackup { jsonString ->
                                        val timestamp = AppDateFormatter("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                        val fileName = "momen_pos_backup_$timestamp.json"
                                        pendingExportContent = jsonString
                                        pendingExportMimeType = "application/json"
                                        createDocumentLauncher.launch(fileName)
                                    }
                                },
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_backup_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حفظ النسخة", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    syncBackupViewModel.exportFullBackup { jsonString ->
                                        val timestamp = AppDateFormatter("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                        val shareIntent =
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية مؤمن POS - $timestamp")
                                                putExtra(Intent.EXTRA_TEXT, jsonString)
                                            }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "مشاركة النسخة عبر Google Drive / البريد / التطبيقات"),
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PosPrimary),
                                modifier = Modifier.height(48.dp).testTag("share_backup_button"),
                            ) {
                                Text("مشاركة", color = PosPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { showEncryptPasswordDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PosPrimary),
                                modifier = Modifier.height(48.dp).testTag("encrypt_backup_button"),
                            ) {
                                Text("تشفير وحفظ", color = PosPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // ... Existing card restore
            // كارت استرجاع النسخة الاحتياطية من الهاتف أو جوجل درايف
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = Amber600.copy(alpha = 0.15f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = Amber600,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "استرجاع نسخة احتياطية",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "من الهاتف أو Google Drive (ملفات .json)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "اختر ملف النسخة الاحتياطية المحفوظ سابقاً لاستعادة جميع بيانات النظام بدقة. سيتم استبدال البيانات الحالية بالبيانات المسترجعة.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    openFullBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_backup_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = Amber600),
                                shape = RoundedCornerShape(10.dp),
                            ) { Text("استرجاع نسخة") }
                            Text(
                                text = "يُكتشف تشفير النسخة تلقائيًا ويُطلب رمزها عند الحاجة.",
                                modifier = Modifier.padding(top = 8.dp),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // تنويه إرشادي حول Google Drive
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تلميح: عند الضغط على حفظ، يمكنك اختيار مجلد Google Drive من القائمة الجانبية لنافذة حفظ الملفات في أندرويد لحفظها مباشرة في السحابة.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }

    if (showEncryptPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showEncryptPasswordDialog = false
                passwordInput = ""
            },
            title = { Text("تشفير النسخة الاحتياطية", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("أدخل كلمة مرور قوية لتشفير النسخة الاحتياطية. لا يمكن استعادة النسخة بدونها.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("كلمة المرور") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    syncBackupViewModel.exportEncryptedBackup(passwordInput) { envelope, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        if (envelope != null) {
                            pendingExportContent = envelope
                            pendingExportMimeType = "application/json"
                            val timestamp = AppDateFormatter("yyyyMMdd_HHmmss", Locale.US).format(Date())
                            createDocumentLauncher.launch("momen_pos_backup_enc_$timestamp.json")
                        }
                    }
                    showEncryptPasswordDialog = false
                    passwordInput = ""
                }) { Text("تشفير") }
            },
        )
    }

    if (showDecryptPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showDecryptPasswordDialog = false
                passwordInput = ""
                pendingEnvelope = null
            },
            title = { Text("فك تشفير النسخة") },
            text = {
                Column {
                    Text("أدخل كلمة المرور لفك تشفير هذه النسخة.")
                    OutlinedTextField(value = passwordInput, onValueChange = { passwordInput = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    pendingEnvelope?.let { env ->
                        syncBackupViewModel.restoreEncryptedBackup(env, passwordInput) { success, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                    showDecryptPasswordDialog = false
                    passwordInput = ""
                }) { Text("فك التشفير") }
            },
        )
    }

    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmDialog = false
                pendingRestoreJson = null
            },
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = PosWarning, modifier = Modifier.size(36.dp))
            },
            title = {
                Text(
                    text = "تأكيد استرجاع النسخة الاحتياطية",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Text(
                    text = "تنبيه: سيتم استبدال كافة البيانات المسجلة حالياً بالبيانات الموجودة في ملف النسخة الاحتياطية المسترجعة.\n\nهل أنت متأكد من رغبتك في المتابعة؟",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val json = pendingRestoreJson
                        showRestoreConfirmDialog = false
                        pendingRestoreJson = null
                        if (json != null) {
                            syncBackupViewModel.restoreFullBackup(json) { success, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("استرجاع الآن", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirmDialog = false
                        pendingRestoreJson = null
                    },
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("إلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }
}
