package com.moamen.pos.ui.viewmodel

import android.content.Context
import androidx.core.content.edit
import com.moamen.pos.R
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.GuardedResult
import com.moamen.pos.sync.IdentityReset
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.BackupCrypto
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.PreRestoreBackup
import com.moamen.pos.util.TableMapStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RESTORE_FAILED_MESSAGE = "فشل استرجاع النسخة الاحتياطية. تحقق من الملف وحاول مرة أخرى."
private const val RESTORE_OPERATION_LABEL = "استعادة نسخة احتياطية"
private const val FACTORY_RESET_LABEL = "إعادة ضبط المصنع"

/**
 * النسخ الاحتياطي والاسترجاع وإعادة الضبط: تصدير النسخة الكاملة (عادية ومشفّرة) واسترجاعها مع التحقق من
 * ربط المخزون بالمنتجات، وإعادة الضبط (factoryReset وfactoryResetApp) بمسح قاعدة البيانات والإعدادات.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (لا توجد أصلاً في هذه الدوال).
 *
 * @param clearAllTables تمسح كل جداول قاعدة البيانات (db.clearAllTables() في الـViewModel).
 * @param integrityProblems تفحص القاعدة بعد الاستعادة (integrity_check وforeign_key_check) وترجع المشاكل؛ فارغة = سليمة.
 * @param clearCurrentUser تُسجّل خروج المستخدم الحالي بعد إعادة الضبط.
 * @param setAppSettings تكتب إعدادات التطبيق الجديدة (الافتراضية) في حالة الـViewModel بعد إعادة الضبط.
 * @param logFailure تسجّل سبب فشل إعادة الضبط (بدون بيانات حساسة).
 * @param syncGuard شرط «ارفع أولاً» (المرحلة 8): الاستعادة وإعادة التهيئة تمسحان جداول المتجر، فعلى جهاز منضمّ
 *   لا تُنفَّذان وفيه عمليات لم تُرفع إلا بتأكيد المدير مرتين. وبعد الاستعادة يصير الجهاز جديداً للمتجر.
 */
@Suppress("LongParameterList") // تبعيات تُحقن من PosViewModel (دوال قراءة/كتابة)، لا حالة متراكمة
internal class BackupOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val context: Context,
    private val clearAllTables: () -> Unit,
    private val integrityProblems: () -> List<String>,
    private val clearCurrentUser: () -> Unit,
    private val setAppSettings: (AppSettings) -> Unit,
    private val logFailure: (Throwable) -> Unit,
    private val syncGuard: SyncDestructiveGuard = PassThroughSyncGuard,
) {
    private fun blockedMessage(unsent: Int): String =
        "أُوقفت العملية: على هذا الجهاز $unsent عملية لم تُرفع إلى بقية أجهزة المتجر وستضيع إن مُسحت البيانات. " +
            "فعّل المزامنة وانتظر رفعها، أو أكّد المتابعة من النافذة التي ظهرت."

    private suspend fun reportRestoreFailure(
        onResult: (Boolean, String) -> Unit,
        message: String,
        error: Throwable? = null,
    ) {
        error?.let { AppLog.w("PosViewModel", "Backup restore failed: ${it.javaClass.simpleName}") }
        withContext(Dispatchers.Main) { onResult(false, message) }
    }

    /**
     * استعادة آمنة (المرحلة 4.4): نسخة من الحالة الحالية تُحفظ أولاً، ثم الاستعادة (معاملة واحدة)، ثم فحص التكامل؛
     * فإن ظهرت مشكلة تُعاد الحالة السابقة تلقائياً ويُرمى [RestoreIntegrityException]. فشل حفظ النسخة يمنع الاستعادة.
     */
    private suspend fun restoreVerified(backupData: BackupHelper.FullBackupData) {
        val before = repository.exportFullBackupData()
        PreRestoreBackup.save(context, BackupHelper.createFullBackupJson(before))
        repository.restoreFullDatabase(backupData)
        val problems = integrityProblems()
        if (problems.isNotEmpty()) {
            AppLog.w("PosViewModel", "Restore integrity check failed: ${problems.size} problem(s), rolling back")
            repository.restoreFullDatabase(before)
            throw RestoreIntegrityException(problems)
        }
    }

    fun exportEncryptedBackup(
        password: String,
        onResult: (String?, String) -> Unit,
    ) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onResult(null, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val data = repository.exportFullBackupData()
                val json = BackupHelper.createFullBackupJson(data)
                val encrypted = BackupCrypto.encrypt(json, password)
                withContext(Dispatchers.Main) {
                    onResult(encrypted, "تم تشفير النسخة بنجاح")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) {
                    onResult(null, encryptionErrorMessage(e))
                }
            } catch (e: org.json.JSONException) {
                withContext(Dispatchers.Main) {
                    onResult(null, encryptionErrorMessage(e))
                }
            } catch (e: java.security.GeneralSecurityException) {
                withContext(Dispatchers.Main) {
                    onResult(null, encryptionErrorMessage(e))
                }
            } catch (e: IllegalArgumentException) {
                withContext(Dispatchers.Main) {
                    onResult(null, encryptionErrorMessage(e))
                }
            } catch (e: IllegalStateException) {
                withContext(Dispatchers.Main) {
                    onResult(null, encryptionErrorMessage(e))
                }
            }
        }
    }

    // يجمع التحقق من الملف وحماية المخزون وحاجز المزامنة والاستعادة الذرية في مسار واحد.
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    fun restoreEncryptedBackup(
        encryptedData: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
        acceptUnsentLoss: Boolean = false,
    ) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val decrypted = BackupCrypto.decrypt(encryptedData, password)
                if (decrypted == null) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "كلمة مرور خاطئة أو ملف تالف")
                    }
                    return@launch
                }

                val backupData = BackupHelper.parseFullBackupJson(decrypted, requireAllSections = true)
                val stockMap = backupData.ingredients.associateBy { it.id }
                val recipesByProduct = backupData.recipes.groupBy { it.productId }
                val violations = ProductStockLinkValidator.validateAll(backupData.products, stockMap, recipesByProduct)
                if (violations.isNotEmpty()) {
                    val first = violations.first()
                    withContext(Dispatchers.Main) {
                        onResult(
                            false,
                            "فشل الاسترجاع: الملف يحتوي على ${violations.size} مخالفة في ربط المخزون بالمنتجات (${first.messageArabic}). تم إلغاء الاستعادة لحماية البيانات.",
                        )
                    }
                    return@launch
                }
                val guarded =
                    syncGuard.run(acceptUnsentLoss, "استعادة نسخة احتياطية مشفّرة", IdentityReset.NEW_DEVICE) {
                        restoreVerified(backupData)
                    }
                if (guarded is GuardedResult.Blocked) {
                    syncGuard.reportBlocked(guarded.unsentOperations, RESTORE_OPERATION_LABEL) {
                        restoreEncryptedBackup(encryptedData, password, onResult, acceptUnsentLoss = true)
                    }
                    withContext(Dispatchers.Main) { onResult(false, blockedMessage(guarded.unsentOperations)) }
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    onResult(true, "تم الاسترجاع بنجاح")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: RestoreIntegrityException) {
                withContext(Dispatchers.Main) { onResult(false, context.getString(R.string.restore_integrity_failed)) }
            } catch (e: android.database.sqlite.SQLiteException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: org.json.JSONException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: java.io.IOException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: java.security.GeneralSecurityException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: SecurityException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: IllegalArgumentException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            } catch (e: IllegalStateException) {
                reportRestoreFailure(onResult, decryptRestoreErrorMessage(e), e)
            }
        }
    }

    fun exportFullBackup(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onReady("")
            return
        }
        scope.launch(AppDispatchers.io) {
            val backupData = repository.exportFullBackupData()
            val json = BackupHelper.createFullBackupJson(backupData)
            withContext(Dispatchers.Main) {
                onReady(json)
            }
        }
    }

    fun restoreFullBackup(
        jsonString: String,
        onResult: (Boolean, String) -> Unit,
        acceptUnsentLoss: Boolean = false,
    ) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val backupData = BackupHelper.parseFullBackupJson(jsonString, requireAllSections = true)
                val stockMap = backupData.ingredients.associateBy { it.id }
                val recipesByProduct = backupData.recipes.groupBy { it.productId }
                val violations = ProductStockLinkValidator.validateAll(backupData.products, stockMap, recipesByProduct)
                if (violations.isNotEmpty()) {
                    val first = violations.first()
                    withContext(Dispatchers.Main) {
                        onResult(
                            false,
                            "فشل استرجاع النسخة: الملف يحتوي على ${violations.size} مخالفة في ربط المخزون بالمنتجات (${first.messageArabic}). تم إلغاء الاستعادة لحماية البيانات.",
                        )
                    }
                    return@launch
                }
                val guarded =
                    syncGuard.run(acceptUnsentLoss, RESTORE_OPERATION_LABEL, IdentityReset.NEW_DEVICE) {
                        restoreVerified(backupData)
                    }
                if (guarded is GuardedResult.Blocked) {
                    syncGuard.reportBlocked(guarded.unsentOperations, RESTORE_OPERATION_LABEL) {
                        restoreFullBackup(jsonString, onResult, acceptUnsentLoss = true)
                    }
                    withContext(Dispatchers.Main) { onResult(false, blockedMessage(guarded.unsentOperations)) }
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استرجاع النسخة الاحتياطية بالكامل بنجاح!")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: RestoreIntegrityException) {
                withContext(Dispatchers.Main) { onResult(false, context.getString(R.string.restore_integrity_failed)) }
            } catch (e: android.database.sqlite.SQLiteException) {
                reportRestoreFailure(onResult, RESTORE_FAILED_MESSAGE, e)
            } catch (e: org.json.JSONException) {
                reportRestoreFailure(onResult, RESTORE_FAILED_MESSAGE, e)
            } catch (e: SecurityException) {
                reportRestoreFailure(onResult, RESTORE_FAILED_MESSAGE, e)
            } catch (e: IllegalArgumentException) {
                reportRestoreFailure(onResult, RESTORE_FAILED_MESSAGE, e)
            } catch (e: IllegalStateException) {
                reportRestoreFailure(onResult, RESTORE_FAILED_MESSAGE, e)
            }
        }
    }

    fun factoryReset(
        onResult: (Boolean) -> Unit,
        acceptUnsentLoss: Boolean = false,
    ) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onResult(false)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val guarded =
                    syncGuard.run(acceptUnsentLoss, FACTORY_RESET_LABEL, IdentityReset.FACTORY) {
                        repository.restoreFullDatabase(BackupHelper.FullBackupData())
                    }
                if (guarded is GuardedResult.Blocked) {
                    syncGuard.reportBlocked(guarded.unsentOperations, FACTORY_RESET_LABEL) {
                        factoryReset(onResult, acceptUnsentLoss = true)
                    }
                    withContext(Dispatchers.Main) { onResult(false) }
                    return@launch
                }
                AppSettingsManager.clearAll(context)
                val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", android.content.Context.MODE_PRIVATE)
                printerPrefs.edit { clear() }
                context.getSharedPreferences(TableMapStore.PREFS_NAME, android.content.Context.MODE_PRIVATE).edit { clear() }
                clearCurrentUser()
                val defaultSettings = AppSettingsManager.resetToDefaults(context)
                setAppSettings(defaultSettings)

                withContext(Dispatchers.Main) {
                    onResult(true)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                logFailure(e)
                withContext(Dispatchers.Main) {
                    onResult(false)
                }
            } catch (e: SecurityException) {
                logFailure(e)
                withContext(Dispatchers.Main) {
                    onResult(false)
                }
            } catch (e: IllegalStateException) {
                logFailure(e)
                withContext(Dispatchers.Main) {
                    onResult(false)
                }
            }
        }
    }

    fun factoryResetApp(
        onComplete: (Boolean) -> Unit,
        acceptUnsentLoss: Boolean = false,
    ) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            onComplete(false)
            return
        }
        scope.launch {
            val guarded: GuardedResult<Boolean> =
                withContext(AppDispatchers.io) {
                    try {
                        syncGuard.run(acceptUnsentLoss, "تهيئة المصنع ومسح البيانات بالكامل", IdentityReset.FACTORY) {
                            clearAllTables()
                            AppSettingsManager.clearAll(context)
                            val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", android.content.Context.MODE_PRIVATE)
                            printerPrefs.edit { clear() }
                            context.getSharedPreferences(TableMapStore.PREFS_NAME, android.content.Context.MODE_PRIVATE).edit { clear() }
                            true
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: android.database.sqlite.SQLiteException) {
                        AppLog.w("PosViewModel", "Application factory reset failed: ${e.javaClass.simpleName}")
                        GuardedResult.Done(false)
                    } catch (e: SecurityException) {
                        AppLog.w("PosViewModel", "Application factory reset failed: ${e.javaClass.simpleName}")
                        GuardedResult.Done(false)
                    } catch (e: IllegalStateException) {
                        AppLog.w("PosViewModel", "Application factory reset failed: ${e.javaClass.simpleName}")
                        GuardedResult.Done(false)
                    }
                }
            if (guarded is GuardedResult.Blocked) {
                syncGuard.reportBlocked(guarded.unsentOperations, "تهيئة المصنع") {
                    factoryResetApp(onComplete, acceptUnsentLoss = true)
                }
                withContext(Dispatchers.Main) { onComplete(false) }
                return@launch
            }
            val success = (guarded as GuardedResult.Done<Boolean>).value
            if (success) {
                clearCurrentUser()
                setAppSettings(AppSettingsManager.resetToDefaults(context))
            }
            withContext(Dispatchers.Main) {
                onComplete(success)
            }
        }
    }
}

/** فشل فحص سلامة القاعدة بعد الاستعادة؛ أُعيدت الحالة السابقة قبل رميه. [problems] للسجل التقني فقط. */
internal class RestoreIntegrityException(
    val problems: List<String>,
) : Exception("restore integrity check failed: ${problems.size} problem(s)")

private fun encryptionErrorMessage(e: Throwable): String = "خطأ في التشفير: ${e.message}"

private fun decryptRestoreErrorMessage(e: Throwable): String = "خطأ في فك التشفير أو الاسترجاع: ${e.message}"
