package com.moamen.pos.data

/**
 * تنسيق أرقام المستندات الظاهرة (فاتورة، مرتجع، توريد، وردية) والبحث بها.
 *
 * الشكل المعتمد: `<رمز الجهاز>-<التسلسل>` بلا أصفار زائدة، مثل `A-1042`.
 * رمز الجهاز حرف أو رقمان ([isValidDeviceCode]).
 */
object DocumentNumbers {
    private val DEVICE_CODE = Regex("^[A-Z0-9]{1,2}$")

    fun format(
        deviceCode: String,
        seq: Long,
    ): String = "$deviceCode-$seq"

    /** يوحّد رمز الجهاز (حذف المسافات وحروف كبيرة). النتيجة قد لا تكون صالحة، فتحقق بـ [isValidDeviceCode]. */
    fun normalizeDeviceCode(raw: String): String = raw.trim().uppercase()

    fun isValidDeviceCode(code: String): Boolean = DEVICE_CODE.matches(code)

    /** يزيل المسافات وعلامة `#` من مدخل البحث أو الباركود الممسوح. */
    fun normalizeInput(input: String): String = input.trim().removePrefix("#").trim()

    /**
     * مطابقة بحث جزئية (للقوائم): يقبل `1042` أو `A-1042` أو جزءاً منهما، مع `#` اختيارية.
     * المدخل الفارغ يطابق كل شيء.
     */
    fun matches(
        number: String,
        query: String,
    ): Boolean {
        val q = normalizeInput(query)
        if (q.isEmpty()) return true
        return number.contains(q, ignoreCase = true)
    }

    /**
     * مطابقة كاملة (للباركود الممسوح): الرقم نفسه `A-1042`، أو التسلسل وحده `1042`.
     * التسلسل وحده يطابق أي جهاز، فعلى المستدعي أن يتأكد أن النتيجة وحيدة (انظر [findUnique]).
     */
    fun sameNumber(
        number: String,
        input: String,
    ): Boolean {
        val q = normalizeInput(input)
        if (q.isEmpty()) return false
        if (number.equals(q, ignoreCase = true)) return true
        return q.all { it.isDigit() } && number.substringAfterLast('-') == q
    }

    /**
     * يرجع العنصر الوحيد المطابق تماماً للمدخل، أو null إن لم يوجد أو كان المدخل ملتبساً
     * (مثلاً `1042` موجود في جهازين). المطابقة الصريحة بالرمز الكامل تُفضَّل دائماً.
     */
    fun <T> findUnique(
        items: List<T>,
        input: String,
        numberOf: (T) -> String,
    ): T? {
        val q = normalizeInput(input)
        items.firstOrNull { numberOf(it).equals(q, ignoreCase = true) }?.let { return it }
        val hits = items.filter { sameNumber(numberOf(it), q) }
        return hits.singleOrNull()
    }
}
