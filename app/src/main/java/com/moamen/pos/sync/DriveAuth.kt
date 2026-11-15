package com.moamen.pos.sync

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * نطاق Drive الوحيد الذي يطلبه التطبيق: مجلد appDataFolder الخاص به. لا يرى التطبيق أي ملف آخر في Drive.
 */
const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

private const val GOOGLE_ACCOUNT_TYPE = "com.google"

/** نتيجة طلب رمز الوصول لحساب بعينه. */
sealed class DriveTokenResult {
    /** رمز وصول صالح للاستعمال مع Drive REST. */
    data class Token(
        val value: String,
    ) : DriveTokenResult()

    /**
     * تحتاج موافقة تفاعلية على شاشة Google. يجب تشغيل [intent] من واجهة المستخدم ثم إعادة الطلب.
     * في الخلفية تُعامل كانقطاع يتطلب «ربط Drive» من جديد.
     */
    data class NeedsConsent(
        val intent: Intent?,
    ) : DriveTokenResult()

    /** الحساب لم يعد صالحاً (حُذف، أو رُفضت الصلاحية نهائياً). */
    data class Invalid(
        val message: String,
    ) : DriveTokenResult()

    /** خطأ عابر (شبكة، Play Services مشغولة). تُعاد المحاولة في الدورة التالية دون تنبيه. */
    data class Transient(
        val message: String,
    ) : DriveTokenResult()
}

/**
 * مصدر رمز الوصول لحساب بعينه. التنفيذ الحقيقي [GoogleDriveTokenSource]، والاختبارات تستعمل بديلاً.
 */
interface DriveTokenSource {
    suspend fun fetch(accountEmail: String): DriveTokenResult
}

/**
 * تخزين اختيار الحساب وحالة الربط. لا يُخزَّن هنا أي رمز؛ الرموز تديرها Play Services.
 */
class DriveAuthStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun linkedEmail(): String? = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    /** اسم مجلد المزامنة للعرض (الهوية نفسها عنوان طويل لا يُعرض). */
    fun folderLabel(): String? = prefs.getString(KEY_LABEL, null)?.takeIf { it.isNotBlank() }

    fun needsRelink(): Boolean = prefs.getBoolean(KEY_NEEDS_RELINK, false)

    /** يُستدعى بعد نجاح الحصول على رمز لهذا الحساب. يمسح علامة «يلزم الربط من جديد». */
    fun link(email: String) {
        prefs
            .edit()
            .putString(KEY_EMAIL, email)
            .remove(KEY_LABEL)
            .putBoolean(KEY_NEEDS_RELINK, false)
            .apply()
    }

    /** ربط مجلد مزامنة: [identity] عنوان المجلد، و[label] اسمه للعرض. */
    fun link(
        identity: String,
        label: String,
    ) {
        prefs
            .edit()
            .putString(KEY_EMAIL, identity)
            .putString(KEY_LABEL, label)
            .putBoolean(KEY_NEEDS_RELINK, false)
            .apply()
    }

    fun markNeedsRelink() {
        prefs.edit().putBoolean(KEY_NEEDS_RELINK, true).apply()
    }

    fun unlink() {
        prefs
            .edit()
            .remove(KEY_EMAIL)
            .remove(KEY_LABEL)
            .remove(KEY_NEEDS_RELINK)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "drive_auth"
        const val KEY_EMAIL = "linked_email"
        const val KEY_NEEDS_RELINK = "needs_relink"
        const val KEY_LABEL = "folder_label"
    }
}

/**
 * يربط المزامنة بالحساب المختار: يعطي رمز الوصول لوسيط Drive، ويسجّل انقطاع الصلاحية للوحة المدير.
 */
class DriveAuthManager(
    private val store: DriveAuthStore,
    private val source: DriveTokenSource,
) {
    fun linkedEmail(): String? = store.linkedEmail()

    fun linkedLabel(): String? = store.folderLabel()

    fun needsRelink(): Boolean = store.needsRelink()

    /** ربط مجلد المزامنة المختار ([identity] عنوانه). عند [DriveTokenResult.Token] يُحفظ مع [label]. */
    suspend fun linkFolder(
        identity: String,
        label: String,
    ): DriveTokenResult {
        val result = source.fetch(identity)
        if (result is DriveTokenResult.Token) store.link(identity, label)
        return result
    }

    /**
     * الربط التفاعلي. عند [DriveTokenResult.Token] يُحفظ الحساب. عند [DriveTokenResult.NeedsConsent]
     * تشغّل الواجهة الـIntent ثم تستدعي هذه الدالة مرة أخرى بالإيميل نفسه.
     */
    suspend fun linkAccount(email: String): DriveTokenResult {
        val result = source.fetch(email)
        if (result is DriveTokenResult.Token) store.link(email)
        return result
    }

    /**
     * يُستعمل في الخلفية من [DriveSyncTransport]. يعيد null بدل الاستثناء: الدورة تتوقف عن الإرسال
     * والسحب، والبيع لا يتأثر. انقطاع الصلاحية يُسجَّل حتى تظهر لافتة «يلزم ربط Drive من جديد».
     */
    suspend fun accessTokenOrNull(): String? {
        val email = store.linkedEmail() ?: return null
        return when (val result = source.fetch(email)) {
            is DriveTokenResult.Token -> {
                result.value
            }

            is DriveTokenResult.NeedsConsent, is DriveTokenResult.Invalid -> {
                store.markNeedsRelink()
                null
            }

            is DriveTokenResult.Transient -> {
                null
            }
        }
    }

    fun unlink() = store.unlink()
}

/**
 * التنفيذ الحقيقي عبر Google Play Services (GoogleAuthUtil). يعمل في الخلفية بلا Activity.
 * الخطة تفضّل Authorization API لاختيار الحساب، والقرار النهائي بعد تجربة الجهاز في المرحلة 6.
 */
class GoogleDriveTokenSource(
    private val context: Context,
) : DriveTokenSource {
    override suspend fun fetch(accountEmail: String): DriveTokenResult =
        withContext(AppDispatchers.io) {
            try {
                val account = Account(accountEmail, GOOGLE_ACCOUNT_TYPE)
                DriveTokenResult.Token(GoogleAuthUtil.getToken(context, account, "oauth2:$DRIVE_APPDATA_SCOPE"))
            } catch (e: UserRecoverableAuthException) {
                DriveTokenResult.NeedsConsent(e.intent)
            } catch (e: GoogleAuthException) {
                DriveTokenResult.Invalid(e.message ?: "GoogleAuthException")
            } catch (e: IOException) {
                DriveTokenResult.Transient(e.message ?: "IOException")
            } catch (e: SecurityException) {
                DriveTokenResult.Transient(e.message ?: "SecurityException")
            }
        }
}

/** منتقي الحساب القياسي في أندرويد. لا يقرأ قائمة الحسابات بنفسه. */
object DriveAccountPicker {
    fun chooseAccountIntent(currentEmail: String?): Intent =
        AccountManager.newChooseAccountIntent(
            currentEmail?.let { Account(it, GOOGLE_ACCOUNT_TYPE) },
            null,
            arrayOf(GOOGLE_ACCOUNT_TYPE),
            true,
            null,
            null,
            null,
            null,
        )

    /** الإيميل المختار من نتيجة المنتقي، أو null إن ألغى المستخدم. */
    fun emailFromResult(data: Intent?): String? = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.takeIf { it.isNotBlank() }
}
