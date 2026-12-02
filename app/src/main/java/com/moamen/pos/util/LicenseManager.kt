package com.moamen.pos.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.core.content.edit
import com.moamen.pos.domain.feature.LicensePlan
import com.moamen.pos.domain.feature.LicensePlans
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Calendar
import kotlin.math.abs

/**
 * تفعيل أوفلاين بتوقيع رقمي (ECDSA P-256 + SHA-256).
 * التطبيق يحتوي المفتاح العام فقط، فلا يمكن توليد مفاتيح جديدة منه.
 *
 * صيغة المفتاح:  base64url(payload) + "." + base64url(signature DER)
 * صيغة payload:  DEVICE|EXPIRY|PLAN   مثال: A1B2C3D4E5F6|20271231|advanced   (EXPIRY = NEVER للدائم)
 * PLAN: `basic` أو `advanced`؛ والرمز القديم `pro` (قبل الخطط) يُعامل كمتقدمة، انظر [LicensePlans].
 */
object LicenseManager {
    // المفاتيح العامة المقبولة لتوقيع التراخيص (ECDSA P-256). المفتاح الأول هو الحالي ويطابق المولّد (:keygen)،
    // والباقي مفاتيح قديمة تبقى مقبولة حتى لا تتعطل تراخيص عملاء فُعّلوا بها سابقاً. لا تحذف أي مفتاح منها.
    // الاختبار LicenseKeyringTest في :keygen يتأكد أن الأول يطابق زوج المولّد.
    val PUBLIC_KEYS_B64: List<String> =
        listOf(
            // الحالي (المولّد)
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEa+r96Qo5+tdl95T0haU+8AlHOeJDTBdKyN+jnerj+zAd53RXuC0zeQnvYun3fWonKBncfQEfpE7G+CLmdB2dUQ==",
            // القديم (كان مكتوباً في الإصدارات السابقة)
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEwF1h5d+mEs0rQ+Modp0oSqfU1ikNEr3+XnohoF4eZpidLVy8YsIP4iycidt0aPj/C7+yZFMw/yMALYJmNDom3A==",
        )

    /**
     * بصمة قصيرة للمفتاح العام الحالي (XXXX-XXXX). تظهر في شاشة التفعيل وفي المولّد،
     * فلو تطابقت البصمتان فالتطبيق والمولّد من نفس الزوج، ولو اختلفتا فأحدهما نسخة قديمة.
     */
    fun keyFingerprint(): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(Base64.decode(PUBLIC_KEYS_B64.first(), Base64.DEFAULT))
            .take(4)
            .joinToString("") { "%02X".format(it) }
            .chunked(4)
            .joinToString("-")

    private const val PREFS = "license_prefs"
    private const val K_TOKEN = "token"
    private const val K_LAST_SEEN = "last_seen_ms"

    // الفترة التجريبية: القيم القادمة من الخادم (TrialServer) تُحفظ هنا
    private const val K_TRIAL_END = "trial_srv_end" // نهاية التجربة بتوقيت الخادم
    private const val K_TRIAL_SRV_NOW = "trial_srv_now" // وقت الخادم لحظة آخر مزامنة
    private const val K_TRIAL_SYNC = "trial_sync_local" // ساعة الجهاز لحظة آخر مزامنة
    private const val K_TRIAL_SYNC_MONO = "trial_sync_mono" // العدّاد الداخلي (elapsedRealtime) لحظة آخر مزامنة
    private const val DAY_MS = 24L * 60 * 60 * 1000

    // هامش رجوع الساعة في الفترة التجريبية (أضيق من المفتاح المدفوع لأن مدة التجربة قصيرة)
    private const val TRIAL_CLOCK_SLACK_MS = 2L * 60 * 60 * 1000

    // لو ساعة الجهاز بعيدة عن الخادم أقل من هذا، نعتبرها صحيحة ونصفّر حماية الساعة
    private const val CLOCK_OK_MS = 10L * 60 * 1000

    enum class Result {
        VALID,
        NOT_ACTIVATED,
        INVALID,
        WRONG_DEVICE,
        EXPIRED,
        CLOCK_TAMPERED,
        TRIAL,
        TRIAL_EXPIRED,

        /** تجربة لم تُسجَّل على الخادم بعد: يلزم إنترنت مرة واحدة. */
        NEEDS_INTERNET,
    }

    /** expiry: null = دائم، وإلا yyyyMMdd */
    data class State(
        val result: Result,
        val expiry: String? = null,
        val plan: String? = null,
        /** للفترة التجريبية فقط: الأيام المتبقية (تقريب لأعلى). */
        val daysLeft: Int? = null,
        /** للفترة التجريبية فقط: الزمن المتبقي بالملّي ثانية. */
        val msLeft: Long? = null,
    )

    /** الكود الذي يرسله العميل لك، مثل A1B2-C3D4-E5F6. */
    @SuppressLint("HardwareIds")
    fun deviceCode(context: Context): String {
        val androidId =
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID,
            ) ?: "unknown"
        val digest =
            MessageDigest
                .getInstance("SHA-256")
                .digest("$androidId|${context.packageName}".toByteArray(Charsets.UTF_8))
        return digest
            .take(6)
            .joinToString("") { "%02X".format(it) }
            .chunked(4)
            .joinToString("-")
    }

    /**
     * يُستدعى بحالة الترخيص بعد كل فحص أو تفعيل. يضبطه `AppModule` ليغذّي `SettingsState.licensePlan`،
     * فتتبع الوحدات المفتاح الحالي أينما جرى الفحص (التشغيل، الفحص الدوري، شاشة التفعيل أو نافذته)
     * دون أن يتذكر كل مستدعٍ تحديث الخطة بنفسه.
     */
    @Volatile
    var onStateChecked: ((State) -> Unit)? = null

    /** آخر خطة حُسبت في هذه العملية، تقرؤها المسارات الكثيرة الاستدعاء (الطباعة) دون إعادة فحص التوقيع كل مرة. */
    @Volatile
    private var lastPlan: LicensePlan? = null

    /** يتحقق من المفتاح المحفوظ (يُستدعى عند كل تشغيل). */
    fun check(context: Context): State =
        checkNow(context).also {
            lastPlan = planOf(it)
            onStateChecked?.invoke(it)
        }

    private fun checkNow(context: Context): State {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // لا يوجد مفتاح: الفترة التجريبية يحددها الخادم (TrialServer)
        val token = prefs.getString(K_TOKEN, null) ?: return trialState(context)
        return evaluate(context, token, commitClock = true)
    }

    /** خطة الترخيص التي تقرر الوحدات المتاحة، من حالة الترخيص [state] (الفترة التجريبية تفتح كل الوحدات). */
    fun planOf(state: State): LicensePlan =
        LicensePlans.resolve(
            isTrial = state.result == Result.TRIAL,
            isPaid = state.result == Result.VALID,
            planCode = state.plan,
        )

    /** خطة الترخيص الآن لمن لا يصله الحقن (عمال الخلفية): آخر خطة محسوبة، وإن لم توجد فيفحص الترخيص. */
    fun currentPlan(context: Context): LicensePlan = lastPlan ?: planOf(check(context))

    /**
     * آخر خطة محسوبة دون أي فحص، لقراءات الطباعة الكثيرة الاستدعاء. قبل أول فحص (والفحص يجري عند بدء التطبيق)
     * تُعاد المتقدمة، كالقيمة الابتدائية في `SettingsState`، فلا تُحجب وحدة بسبب فحص لم يحدث بعد.
     */
    fun knownPlan(): LicensePlan = lastPlan ?: LicensePlan.ADVANCED

    /** ينسى الخطة المخزّنة؛ للاختبارات كي لا تتسرّب خطة اختبار إلى اختبار آخر في العملية نفسها. */
    internal fun forgetPlan() {
        lastPlan = null
    }

    /** هل حُفظ مفتاح تفعيل على هذا الجهاز؟ (لو لا، فالتطبيق في وضع الفترة التجريبية) */
    fun hasToken(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(K_TOKEN, null) != null

    /** يسمح بالاستخدام: مفتاح سليم، أو فترة تجريبية سارية. */
    fun isActivated(context: Context): Boolean = check(context).result.let { it == Result.VALID || it == Result.TRIAL }

    /** يتحقق من المفتاح المُدخل، ولو سليم يحفظه. */
    fun activate(
        context: Context,
        input: String,
    ): State {
        val state = evaluate(context, input, commitClock = false)
        if (state.result == Result.VALID) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit { putString(K_TOKEN, input.filterNot { it.isWhitespace() }) }
            check(context)
        }
        return state
    }

    // ------------------------------------------------------------------

    private fun evaluate(
        context: Context,
        rawToken: String,
        commitClock: Boolean,
    ): State {
        val parsed = verifySignature(rawToken) ?: return State(Result.INVALID)
        val (device, expiry, plan) = parsed
        if (device != deviceCode(context).replace("-", "")) return State(Result.WRONG_DEVICE)

        // حماية من إرجاع ساعة الجهاز للخلف (للمفاتيح اللي لها تاريخ انتهاء فقط).
        // المفتاح الدائم (NEVER) لا يعتمد على التاريخ، فلا نقفله بسبب الساعة أبداً.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastSeen = prefs.getLong(K_LAST_SEEN, 0L)

        if (expiry != "NEVER") {
            if (now + DAY_MS < lastSeen) return State(Result.CLOCK_TAMPERED, expiry, plan)
            if (commitClock && now > lastSeen) prefs.edit { putLong(K_LAST_SEEN, now) }
            val exp = expiry.toIntOrNull() ?: return State(Result.INVALID)
            if (todayAsInt() > exp) return State(Result.EXPIRED, expiry, plan)
        }
        return State(Result.VALID, expiry.orNever(), plan)
    }

    /**
     * يحفظ رد الخادم (TrialServer.sync). الأوقات كلها بتوقيت الخادم (ملّي ثانية).
     * يرجع false لو الرد غير منطقي (فلا يُحفظ شيء).
     */
    fun applyTrialReply(
        context: Context,
        serverNow: Long,
        start: Long,
        end: Long,
    ): Boolean {
        if (start <= 0L || end < start || serverNow < start) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val local = System.currentTimeMillis()
        prefs.edit {
            putLong(K_TRIAL_END, end)
            putLong(K_TRIAL_SRV_NOW, serverNow)
            putLong(K_TRIAL_SYNC, local)
            putLong(K_TRIAL_SYNC_MONO, SystemClock.elapsedRealtime())
            // ساعة الجهاز مطابقة للخادم تقريباً ← نصفّر "آخر وقت شوهد" (يعالج تقديم التاريخ ثم إرجاعه)
            if (abs(serverNow - local) < CLOCK_OK_MS) putLong(K_LAST_SEEN, local)
        }
        return true
    }

    /** الفترة التجريبية من آخر رد محفوظ من الخادم (بدون اتصال بالشبكة هنا). */
    private fun trialState(context: Context): State {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val end = prefs.getLong(K_TRIAL_END, 0L)
        val syncLocal = prefs.getLong(K_TRIAL_SYNC, 0L)
        if (end == 0L || syncLocal == 0L) return State(Result.NEEDS_INTERNET)

        val now = System.currentTimeMillis()
        val lastSeen = prefs.getLong(K_LAST_SEEN, 0L)
        if (now + TRIAL_CLOCK_SLACK_MS < lastSeen) return State(Result.CLOCK_TAMPERED)
        if (now > lastSeen) prefs.edit { putLong(K_LAST_SEEN, now) }

        // الزمن المنقضي منذ آخر مزامنة = الأكبر من ساعة الجهاز والعدّاد الداخلي.
        // العدّاد لا يتأثر بتغيير التاريخ (ويتصفّر عند إعادة تشغيل الجهاز فقط).
        var sinceSync = now - syncLocal
        val syncMono = prefs.getLong(K_TRIAL_SYNC_MONO, -1L)
        val mono = SystemClock.elapsedRealtime()
        if (syncMono >= 0L && mono >= syncMono) sinceSync = maxOf(sinceSync, mono - syncMono)
        if (sinceSync < 0L) sinceSync = 0L

        val serverNow = prefs.getLong(K_TRIAL_SRV_NOW, 0L) + sinceSync
        if (serverNow >= end) return State(Result.TRIAL_EXPIRED, daysLeft = 0, msLeft = 0L)
        val msLeft = end - serverNow
        return State(Result.TRIAL, daysLeft = ((msLeft + DAY_MS - 1) / DAY_MS).toInt(), msLeft = msLeft)
    }

    private fun String.orNever(): String? = if (this == "NEVER") null else this

    private fun todayAsInt(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    private fun verifySignature(rawToken: String): Triple<String, String, String>? {
        val parts = rawToken.filterNot { it.isWhitespace() }.split(".")
        if (parts.size != 2) return null
        val payload = b64d(parts[0]) ?: return null
        val sig = b64d(parts[1]) ?: return null
        val valid =
            PUBLIC_KEYS_B64.any { keyB64 ->
                try {
                    val pub =
                        KeyFactory.getInstance("EC").generatePublic(
                            X509EncodedKeySpec(Base64.decode(keyB64, Base64.DEFAULT)),
                        )
                    Signature.getInstance("SHA256withECDSA").run {
                        initVerify(pub)
                        update(payload)
                        verify(sig)
                    }
                } catch (_: java.security.GeneralSecurityException) {
                    false
                } catch (_: IllegalArgumentException) {
                    false
                }
            }
        if (!valid) return null
        val f = String(payload, Charsets.UTF_8).split("|")
        if (f.size != 3) return null
        return Triple(f[0], f[1], f[2])
    }

    private fun b64d(s: String): ByteArray? =
        try {
            Base64.decode(s + "=".repeat((4 - s.length % 4) % 4), Base64.URL_SAFE)
        } catch (e: IllegalArgumentException) {
            null
        }
}
