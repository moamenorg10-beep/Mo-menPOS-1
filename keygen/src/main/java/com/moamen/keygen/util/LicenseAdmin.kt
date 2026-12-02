package com.moamen.keygen.util

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * مولّد المفاتيح المدمج (للمالك فقط) — يعمل بالكامل على الموبايل، بدون كمبيوتر.
 *
 * زوج المفاتيح ثابت ومحدد مسبقاً في [LicenseKeyring]: المفتاح العام موجود أصلاً داخل تطبيق الكاشير،
 * والمفتاح الخاص موجود هنا. عند أول تشغيل تكتب كلمة مرور فقط، فيُشفَّر المفتاح الخاص بها ويُحفظ
 * على جهازك، وبعدها تولّد مفاتيح تعمل مع التطبيق مباشرة بلا أي إعداد آخر.
 *
 * لو حُذف المولّد أو مُسحت بياناته أو نسيت كلمة المرور: ثبّته من جديد واكتب كلمة مرور جديدة،
 * وكل المفاتيح القديمة تظل صالحة لأن زوج المفاتيح لم يتغير.
 */
object LicenseAdmin {
    // قيمة ثابتة لا تتغير أبداً بعد إصدار أول مفتاح
    private const val ITERATIONS = 600_000
    const val MIN_PASSPHRASE = 12

    private const val PREFS = "license_admin_prefs"
    private const val K_SEALED = "sealed_private_key"
    private const val K_PUBLIC = "public_key"
    private const val K_LOG = "issued_log"
    private const val LOG_LIMIT = 50
    private const val LOG_FIELDS_BEFORE_PLANS = 4
    private const val LOG_FIELDS = 5

    /** رمز الخطة الأساسية داخل المفتاح؛ يطابق `LicensePlans.BASIC_CODE` في التطبيق. */
    const val PLAN_BASIC = "basic"

    /** رمز الخطة المتقدمة داخل المفتاح؛ يطابق `LicensePlans.ADVANCED_CODE` في التطبيق. */
    const val PLAN_ADVANCED = "advanced"

    /** [plan] فارغ في السجلات القديمة التي سبقت الخطط. */
    data class Issued(
        val date: String,
        val name: String,
        val device: String,
        val expiry: String,
        val plan: String = "",
    )

    private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------- الإعداد (كلمة مرور فقط) ----------------

    /**
     * هل يوجد ختم محفوظ **يطابق** زوج المفاتيح المضمّن؟
     * ختم قديم من نسخة سابقة من المولّد (مفتاح مختلف) لا يُعتبر موجوداً، فيطلب منك المولّد كلمة مرور جديدة.
     */
    fun hasKey(context: Context): Boolean =
        prefs(context).contains(K_SEALED) &&
            prefs(context).getString(K_PUBLIC, null) == LicenseKeyring.PUBLIC_KEY_B64

    /** المفتاح العام (Base64) المضمّن، وهو المطابق لما في أول عنصر في LicenseManager.PUBLIC_KEYS_B64 داخل التطبيق. */
    fun publicKey(): String = LicenseKeyring.PUBLIC_KEY_B64

    /** رقم إصدار المولّد وبصمة مفتاحه. يجب أن تطابق البصمة المعروضة في شاشة التفعيل داخل التطبيق. */
    const val VERSION = 2

    fun keyFingerprint(): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(Base64.decode(LicenseKeyring.PUBLIC_KEY_B64, Base64.DEFAULT))
            .take(4)
            .joinToString("") { "%02X".format(it) }
            .chunked(4)
            .joinToString("-")

    /**
     * إعداد أول مرة: يشفّر المفتاح الخاص المضمّن بكلمة المرور ويحفظه. ثقيل (ثانية أو أكثر)،
     * فشغّله خارج الـ Main thread.
     */
    @Throws(Exception::class)
    fun createKey(
        context: Context,
        passphrase: String,
    ): String {
        require(passphrase.length >= MIN_PASSPHRASE) { "جملة المرور قصيرة" }
        val der = Base64.decode(LicenseKeyring.PRIVATE_KEY_PKCS8_B64, Base64.DEFAULT)
        // تأكد أن الخاص والعام المضمّنين زوج واحد قبل حفظ أي شيء
        check(isMatchingPair(der)) { "المفتاح الخاص لا يطابق العام" }
        val sealed = seal(der, passphrase)
        prefs(context).edit {
            putString(K_SEALED, sealed)
            putString(K_PUBLIC, LicenseKeyring.PUBLIC_KEY_B64)
        }
        return LicenseKeyring.PUBLIC_KEY_B64
    }

    /** يفك الختم المحفوظ. يرمي استثناء لو الجملة خاطئة. ثقيل، فخارج الـ Main thread. */
    @Throws(Exception::class)
    fun unlock(
        context: Context,
        passphrase: String,
    ): PrivateKey {
        val sealed =
            prefs(context).getString(K_SEALED, null)
                ?: throw IllegalStateException("لا يوجد ختم محفوظ")
        return unseal(sealed, passphrase)
    }

    private fun isMatchingPair(privateDer: ByteArray): Boolean =
        try {
            val kf = KeyFactory.getInstance("EC")
            val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privateDer))
            val pub =
                kf.generatePublic(
                    X509EncodedKeySpec(Base64.decode(LicenseKeyring.PUBLIC_KEY_B64, Base64.DEFAULT)),
                )
            val probe = "probe".toByteArray(Charsets.UTF_8)
            val sig =
                Signature.getInstance("SHA256withECDSA").run {
                    initSign(priv)
                    update(probe)
                    sign()
                }
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub)
                update(probe)
                verify(sig)
            }
        } catch (_: java.security.GeneralSecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }

    // ---------------- إصدار المفاتيح ----------------

    /**
     * كود الجهاز كما يكتبه العميل (A1B2-c3d4-...) ← 12 خانة hex كبيرة، أو null لو غير صالح.
     * يتسامح مع المسافات والنص الزائد حول الكود (مثل "ID: A1B2-C3D4-E5F6") وحرف O بدل الصفر.
     */
    fun normalizeDevice(input: String): String? {
        val strict = input.filter { it.isLetterOrDigit() }.uppercase().replace('O', '0')
        if (Regex("[0-9A-F]{12}").matches(strict)) return strict
        val m = Regex("([0-9A-Fa-f]{4})[-\\s]?([0-9A-Fa-f]{4})[-\\s]?([0-9A-Fa-f]{4})").find(input.uppercase().replace('O', '0'))
        return m?.groupValues?.drop(1)?.joinToString("")
    }

    /**
     * يصدر مفتاح تفعيل. days = null يعني دائم. يرجع null لو كود الجهاز غير صالح،
     * أو لو المفتاح الناتج لم يجتز التحقق الذاتي بالمفتاح العام (لا يُعرض للعميل مفتاح لا يعمل).
     * الصيغة DEVICE|EXPIRY|PLAN والتوقيع DER، ويتحقق منها LicenseManager.
     */
    fun issue(
        privateKey: PrivateKey,
        deviceInput: String,
        days: Int?,
        plan: String = PLAN_ADVANCED,
    ): String? {
        val device = normalizeDevice(deviceInput) ?: return null
        val expiry = if (days == null) "NEVER" else dayInt(days).toString()
        val payload = "$device|$expiry|$plan".toByteArray(Charsets.UTF_8)
        val sig =
            Signature.getInstance("SHA256withECDSA").run {
                initSign(privateKey)
                update(payload)
                sign()
            }
        // تحقق ذاتي بالمفتاح العام المضمّن في التطبيق، حتى لا يخرج مفتاح غير صالح أبداً
        val ok =
            try {
                val pub =
                    KeyFactory.getInstance("EC").generatePublic(
                        X509EncodedKeySpec(Base64.decode(LicenseKeyring.PUBLIC_KEY_B64, Base64.DEFAULT)),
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
        if (!ok) return null
        return b64u(payload) + "." + b64u(sig)
    }

    // ---------------- سجل الإصدار (محلي على هذا الجهاز) ----------------

    fun log(
        context: Context,
        name: String,
        device: String,
        days: Int?,
        plan: String,
    ) {
        val line =
            listOf(
                dayInt(0).toString(),
                name.replace("|", " ").replace("\n", " ").trim(),
                device,
                if (days == null) "NEVER" else dayInt(days).toString(),
                plan,
            ).joinToString("|")
        val old =
            prefs(context)
                .getString(K_LOG, "")
                .orEmpty()
                .lines()
                .filter { it.isNotBlank() }
        prefs(context).edit { putString(K_LOG, (listOf(line) + old).take(LOG_LIMIT).joinToString("\n")) }
    }

    fun history(context: Context): List<Issued> =
        prefs(context)
            .getString(K_LOG, "")
            .orEmpty()
            .lines()
            .filter { it.isNotBlank() }
            .mapNotNull {
                val f = it.split("|")
                when (f.size) {
                    LOG_FIELDS_BEFORE_PLANS -> Issued(f[0], f[1], f[2], f[3])
                    LOG_FIELDS -> Issued(f[0], f[1], f[2], f[3], f[4])
                    else -> null
                }
            }

    // ---------------- داخلي ----------------

    private fun seal(
        plain: ByteArray,
        passphrase: String,
    ): String {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val aesKey = pbkdf2Sha256(passphrase.toByteArray(Charsets.UTF_8), salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
        return Base64.encodeToString(salt + iv + cipher.doFinal(plain), Base64.NO_WRAP) // ... ciphertext || tag
    }

    private fun unseal(
        sealedB64: String,
        passphrase: String,
    ): PrivateKey {
        val blob = Base64.decode(sealedB64, Base64.DEFAULT)
        val salt = blob.copyOfRange(0, 16)
        val iv = blob.copyOfRange(16, 28)
        val cipherText = blob.copyOfRange(28, blob.size)
        val aesKey = pbkdf2Sha256(passphrase.toByteArray(Charsets.UTF_8), salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
        val der = cipher.doFinal(cipherText) // جملة خاطئة => AEADBadTagException
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(der))
    }

    /** اليوم + days بصيغة yyyyMMdd بالتوقيت المحلي (المفتاح صالح حتى آخر هذا اليوم). */
    private fun dayInt(daysFromToday: Int): Int {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysFromToday) }
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    private fun b64u(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    /** PBKDF2-HMAC-SHA256 بطول 32 بايت (كتلة واحدة). مكتوبة يدوياً لأن الجاهز منها لا يتوفر قبل Android 8 (minSdk هنا 24). */
    private fun pbkdf2Sha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val out = u.copyOf()
        for (i in 1 until iterations) {
            u = mac.doFinal(u)
            for (j in out.indices) out[j] = (out[j].toInt() xor u[j].toInt()).toByte()
        }
        return out
    }
}
