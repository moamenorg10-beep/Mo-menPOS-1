package com.moamen.pos.util

/**
 * يحجب البيانات الشخصية من نص السجل قبل كتابته (خطة 5: ممنوع تسجيل أرقام هواتف أو بيانات عملاء).
 *
 *  - أي رقم من 7 خانات فأكثر (يقبل الفاصل مسافة أو شرطة، وأي نظام أرقام مثل العربية الهندية) يصير [NUMBER_PLACEHOLDER].
 *    يشمل ذلك أرقام الهواتف، وبالتبعية التواريخ المكتوبة كاملة والمبالغ الكبيرة؛ التحفظ مقصود.
 *  - أي عنوان بريد يصير [EMAIL_PLACEHOLDER].
 *
 * الأرقام القصيرة (رموز الأخطاء، أعداد المشاكل، أرقام الأسطر) تبقى كما هي لأنها تفيد التشخيص.
 */
object LogSanitizer {
    const val NUMBER_PLACEHOLDER = "<num>"
    const val EMAIL_PLACEHOLDER = "<email>"

    /** أقصى عدد إطارات تُكتب من مسار الاستثناء الواحد. */
    const val MAX_FRAMES = 25

    /** أقصى عدد أسباب متسلسلة (`Caused by`) تُكتب بعد الاستثناء الأول. */
    const val MAX_CAUSES = 3

    private val email = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
    private val longNumber = Regex("""\+?\p{Nd}(?:[ \t-]?\p{Nd}){6,}""")

    fun sanitize(text: String): String = longNumber.replace(email.replace(text, EMAIL_PLACEHOLDER), NUMBER_PLACEHOLDER)

    /**
     * وصف الاستثناء للسجل: اسم الصنف ورسالته المحجوبة ثم المسار (إطارات الكود لا تحمل بيانات مستخدم)،
     * ثم الأسباب المتسلسلة حتى [MAX_CAUSES].
     */
    fun describe(throwable: Throwable): String {
        val out = StringBuilder()
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth <= MAX_CAUSES) {
            val item: Throwable = current
            if (depth > 0) out.append("Caused by: ")
            out.append(item.javaClass.name)
            val message = item.message
            if (!message.isNullOrBlank()) out.append(": ").append(sanitize(message))
            out.append('\n')
            for (frame in item.stackTrace.take(MAX_FRAMES)) {
                out.append("\tat ").append(frame).append('\n')
            }
            current = item.cause
            depth++
        }
        return out.toString().trimEnd()
    }
}
