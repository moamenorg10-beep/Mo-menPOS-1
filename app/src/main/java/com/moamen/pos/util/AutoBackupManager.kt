package com.moamen.pos.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.moamen.pos.PosApplication
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object AutoBackupManager {
    private const val PERIODIC_WORK_NAME = "momen_pos_auto_backup_periodic"
    private const val LAUNCH_WORK_NAME = "momen_pos_auto_backup_launch"
    private const val EXIT_WORK_NAME = "momen_pos_auto_backup_exit"

    /**
     * هل النسخ التلقائي يعمل الآن: فعّله المتجر وخطة الترخيص تشمله. عند تخفيض الخطة يتوقف التشغيل التلقائي
     * (المجدول والعامل) وتبقى النسخ الموجودة، والنسخ اليدوي متاح دائماً.
     */
    internal fun isActive(
        context: Context,
        settings: AppSettings,
    ): Boolean = FeatureGate({ settings }, { LicenseManager.currentPlan(context) }, { false }).isOn(FeatureId.AUTO_BACKUP)

    fun schedule(context: Context) {
        runCatching {
            val settings = AppSettingsManager.getSettings(context)
            if (!isActive(context, settings) || settings.autoBackupIntervalHours <= 0) {
                WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
                return
            }

            val request =
                PeriodicWorkRequestBuilder<AutoBackupWorker>(
                    settings.autoBackupIntervalHours.toLong(),
                    TimeUnit.HOURS,
                ).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }.onFailure {
            AppLog.w("AutoBackupManager", "schedule skipped: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    fun triggerOnLaunch(context: Context) {
        runCatching {
            val settings = AppSettingsManager.getSettings(context)
            if (!isActive(context, settings) || !settings.autoBackupOnLaunch) return

            val request =
                OneTimeWorkRequestBuilder<AutoBackupWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                LAUNCH_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }.onFailure {
            AppLog.w("AutoBackupManager", "launch trigger skipped: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    fun triggerOnExit(context: Context) {
        runCatching {
            val settings = AppSettingsManager.getSettings(context)
            if (!isActive(context, settings) || !settings.autoBackupOnExit) return

            val request =
                OneTimeWorkRequestBuilder<AutoBackupWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                EXIT_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }.onFailure {
            AppLog.w("AutoBackupManager", "exit trigger skipped: ${it.javaClass.simpleName}: ${it.message}")
        }
    }
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(AppDispatchers.io) { runBackup() }

    private suspend fun runBackup(): Result {
        return try {
            val settings = AppSettingsManager.getSettings(applicationContext)
            if (!AutoBackupManager.isActive(applicationContext, settings)) {
                return Result.success()
            }

            val app =
                applicationContext as? PosApplication
                    ?: error("AutoBackupWorker requires PosApplication.")
            val backupData = app.container.posRepository.exportFullBackupData()
            val plain = BackupHelper.createFullBackupJson(backupData)
            val password = AutoBackupPassword.load(applicationContext)
            val json = if (password == null) plain else BackupCrypto.encrypt(plain, password)
            val fileName = "$BACKUP_FILE_PREFIX${AppDateFormatter("yyyyMMdd_HHmmss", Locale.US).format(Date())}.json"
            // المجلد الذي اختاره المستخدم كان يُحوَّل إلى اسم مجلد داخل ذاكرة التطبيق الخاصة (لا يصل إليها المستخدم وتُحذف
            // مع إزالة التطبيق)، فلا تُكتب النسخة أبداً في المسار المختار. الآن تُكتب فيه فعلاً عبر Storage Access Framework،
            // وإن لم يُختر مسار أو سقطت صلاحيته نحتفظ بنسخة داخلية حتى لا تضيع.
            val wroteToChosenFolder =
                settings.backupDirectoryUri.isNotBlank() &&
                    writeToChosenFolder(applicationContext, settings.backupDirectoryUri, fileName, json)
            if (!wroteToChosenFolder) {
                val backupDir = File(applicationContext.filesDir, INTERNAL_BACKUP_DIR)
                if (!backupDir.exists()) backupDir.mkdirs()
                File(backupDir, fileName).writeText(json)
                pruneInternalFolder(backupDir)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.security.GeneralSecurityException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: BackupCryptoException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: java.io.IOException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: android.database.sqlite.SQLiteException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: SecurityException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: IllegalArgumentException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        } catch (e: IllegalStateException) {
            AppLog.w("AutoBackupWorker", "automatic backup failed: ${e.javaClass.simpleName}")
            Result.retry()
        }
    }

    /** يكتب النسخة في المجلد المختار (شجرة SAF). يعيد false عند أي فشل ليُستعمل المسار الداخلي بدلاً منه. */
    private fun writeToChosenFolder(
        context: Context,
        treeUriString: String,
        fileName: String,
        json: String,
    ): Boolean {
        return try {
            val resolver = context.contentResolver
            val treeUri = treeUriString.toUri()
            val parentUri =
                DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri),
                )
            val fileUri =
                DocumentsContract.createDocument(resolver, parentUri, "application/json", fileName)
                    ?: return false
            val output = resolver.openOutputStream(fileUri) ?: return false
            output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            pruneChosenFolder(context, treeUri, parentUri)
            true
        } catch (e: java.io.IOException) {
            AppLog.w("AutoBackupWorker", "chosen folder unavailable: ${e.javaClass.simpleName}")
            false
        } catch (e: SecurityException) {
            AppLog.w("AutoBackupWorker", "chosen folder unavailable: ${e.javaClass.simpleName}")
            false
        } catch (e: IllegalArgumentException) {
            AppLog.w("AutoBackupWorker", "chosen folder unavailable: ${e.javaClass.simpleName}")
            false
        }
    }

    /** يُبقي آخر [MAX_KEPT_BACKUPS] نسخة تلقائية فقط في المجلد المختار؛ كانت تتراكم بلا حد. */
    private fun pruneChosenFolder(
        context: Context,
        treeUri: Uri,
        parentUri: Uri,
    ) {
        runCatching {
            val childrenUri =
                DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    DocumentsContract.getDocumentId(parentUri),
                )
            val projection =
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                )
            val found = ArrayList<Pair<String, String>>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    if (name.startsWith(BACKUP_FILE_PREFIX)) found.add(docId to name)
                }
            }
            // أسماء الملفات تحمل التاريخ والوقت، فالترتيب بالاسم تنازلياً = الأحدث أولاً.
            found.sortedByDescending { it.second }.drop(MAX_KEPT_BACKUPS).forEach { (docId, _) ->
                DocumentsContract.deleteDocument(
                    context.contentResolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                )
            }
        }
    }

    private fun pruneInternalFolder(dir: File) {
        runCatching {
            dir
                .listFiles { f -> f.isFile && f.name.startsWith(BACKUP_FILE_PREFIX) }
                ?.sortedByDescending { it.name }
                ?.drop(MAX_KEPT_BACKUPS)
                ?.forEach { it.delete() }
        }
    }

    private companion object {
        const val BACKUP_FILE_PREFIX = "momen_pos_auto_backup_"
        const val INTERNAL_BACKUP_DIR = "auto_backups"
        const val MAX_KEPT_BACKUPS = 30
    }
}
