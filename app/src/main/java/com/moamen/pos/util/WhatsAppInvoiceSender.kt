package com.moamen.pos.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * إرسال نص الفاتورة للعميل على واتساب برقمه المسجل على الفاتورة (order.customerPhone).
 *
 * الفتح يتم عبر رابط wa.me الرسمي: يفتح محادثة الرقم نفسه ونص الفاتورة جاهز في خانة الكتابة،
 * ويبقى على الكاشير ضغط زر الإرسال داخل واتساب (واتساب لا يسمح بالإرسال الصامت من تطبيق آخر).
 * لا يحتاج أي إذن جديد ولا حساب واتساب للأعمال.
 */
object WhatsAppInvoiceSender {
    /** مفتاح الدولة الافتراضي للأرقام المحلية التي تبدأ بصفر (مصر). */
    const val DEFAULT_COUNTRY_CODE = "20"

    private const val MIN_DIGITS = 8
    private const val MAX_DIGITS = 15 // حد E.164
    private const val DECIMAL_RADIX = 10
    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    enum class Result { OPENED, INVALID_PHONE, FAILED }

    /**
     * يحوّل الرقم المكتوب (01012345678، +20 101 234 5678، 0020101…، أرقام هندية ٠١٠…) إلى الصيغة
     * الدولية بالأرقام فقط (201012345678). يرجع null لو الرقم فارغ أو طوله غير معقول.
     */
    fun normalizePhone(
        raw: String,
        defaultCountryCode: String = DEFAULT_COUNTRY_CODE,
    ): String? {
        val trimmed = raw.trim()
        val digits = extractDigits(trimmed)
        if (digits.isEmpty()) return null
        val hasPlus = trimmed.startsWith("+")
        val international =
            when {
                hasPlus -> digits
                digits.startsWith("00") -> digits.drop(2)
                digits.startsWith("0") -> defaultCountryCode + digits.drop(1)
                digits.startsWith(defaultCountryCode) && digits.length > defaultCountryCode.length + MIN_DIGITS - 1 -> digits
                else -> defaultCountryCode + digits
            }
        return international.takeIf { it.length in MIN_DIGITS..MAX_DIGITS }
    }

    /** يستخرج الأرقام فقط من النص، ويقبل الأرقام العربية الهندية أيضاً. */
    private fun extractDigits(text: String): String =
        buildString {
            for (ch in text) {
                val d = Character.digit(ch, DECIMAL_RADIX)
                if (d >= 0) append(d)
            }
        }

    /** نص الرسالة: الإيصال داخل كتلة أحادية العرض حتى تبقى أعمدته متراصّة في واتساب. */
    fun buildMessage(receiptText: String): String = "```\n${receiptText.trimEnd()}\n```"

    /** يفتح واتساب (العادي ثم للأعمال ثم المتصفح كحل أخير) على محادثة العميل والفاتورة جاهزة. */
    fun open(
        context: Context,
        rawPhone: String,
        receiptText: String,
    ): Result {
        val number = normalizePhone(rawPhone)
        return if (number == null) Result.INVALID_PHONE else launchChat(context, number, receiptText)
    }

    private fun launchChat(
        context: Context,
        number: String,
        receiptText: String,
    ): Result {
        val uri =
            Uri
                .Builder()
                .scheme("https")
                .authority("wa.me")
                .appendPath(number)
                .appendQueryParameter("text", buildMessage(receiptText))
                .build()
        val candidates = WHATSAPP_PACKAGES.map { pkg -> viewIntent(context, uri).setPackage(pkg) } + viewIntent(context, uri)
        val opened =
            candidates.any { intent ->
                try {
                    context.startActivity(intent)
                    true
                } catch (_: ActivityNotFoundException) {
                    false // جرّب المرشح التالي
                }
            }
        return if (opened) Result.OPENED else Result.FAILED
    }

    private fun viewIntent(
        context: Context,
        uri: Uri,
    ): Intent =
        Intent(Intent.ACTION_VIEW, uri).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
