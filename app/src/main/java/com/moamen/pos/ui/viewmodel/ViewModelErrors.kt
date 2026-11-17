package com.moamen.pos.ui.viewmodel

import com.moamen.pos.util.AppLog

private const val TAG = "PosViewModel"

/** يسجّل فشل عملية بنوع الاستثناء فقط (بدون رسالته) كي لا تتسرّب بيانات عميل إلى السجل. */
internal fun logFailure(e: Throwable) = AppLog.w(TAG, "operation failed: ${e.javaClass.simpleName}")

/**
 * رسالة للمستخدم من استثناء: تُعرض رسالة الاستثناء فقط إن كتبناها نحن بالعربية (IllegalArgument/IllegalState)،
 * وإلا تُعرض [fallback] حتى لا تظهر رسائل تقنية (مسارات أو SQL) في الواجهة. كانت داخل [PosViewModel].
 */
internal fun userMessage(
    e: Throwable?,
    fallback: String = "حدث خطأ غير متوقع. حاول مرة أخرى.",
): String {
    if (e == null) return fallback
    val authored =
        (e is IllegalArgumentException || e is IllegalStateException) &&
            e.message?.any { it in '؀'..'ۿ' } == true
    return if (authored) e.message ?: fallback else fallback
}
