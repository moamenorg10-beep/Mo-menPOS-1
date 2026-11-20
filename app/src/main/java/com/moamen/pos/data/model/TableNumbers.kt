package com.moamen.pos.data.model

import java.util.Locale

/** سبب رفض رقم الطاولة قبل ما يتحفظ على السلة. */
enum class TableNumberProblem { EMPTY, TOO_LONG, INVALID_CHARS }

/** نتيجة محاولة تحديد طاولة على السلة (الواجهة بتحوّلها لرسالة من `strings.xml`). */
enum class TableNumberOutcome {
    /** اتحفظ الرقم على السلة. */
    OK,

    /** الرقم اتمسح (السلة من غير طاولة). */
    CLEARED,

    /** الزر مقفول في الإعدادات. */
    DISABLED,

    /** السلة بتعدّل فاتورة محفوظة: الطاولة بتتعرض بس. */
    EDITING,

    /** فيه طلب مفتوح على نفس الرقم. */
    OCCUPIED,
    TOO_LONG,
    INVALID_CHARS,
}

/**
 * رقم الطاولة على الطلب المفتوح والطلب (`tableNumber`). متخزن كنص علشان يقبل أرقام وحروف (VIP1).
 *
 * قرار المرحلة 4 (سؤال الصيغة): **حروف وأرقام وشرطة بس، لحد 12 حرف، من غير مسافات**. الرقم بيتحفظ بصيغته
 * الموحّدة [canonical] (أرقام لاتينية وحروف كبيرة) علشان `vip1` و`VIP1` و`٥` و`5` يبقوا نفس الطاولة في فحص التكرار.
 * [normalize] (من المرحلة 3) لسه بتنضّف القيمة بس من غير توحيد، وبتُستخدم وقت الاستعادة من نسخة احتياطية.
 */
object TableNumbers {
    /** أقصى طول لرقم الطاولة. */
    const val MAX_LENGTH = 12

    /** نتيجة حفظ فاتورة معلقة اترفضت لأن فيه طلب مفتوح على نفس الطاولة. */
    const val HELD_TABLE_TAKEN = -1L

    private val allowedChars = Regex("[\\p{L}\\p{Nd}-]+")

    /** بيشيل المسافات من الأطراف. الفاضي أو null بيرجع null (من غير طاولة)، والأطول من [MAX_LENGTH] بيتقصّ. */
    fun normalize(raw: String?): String? =
        raw
            ?.trim()
            ?.take(MAX_LENGTH)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    /**
     * الصيغة الموحّدة للمقارنة والتخزين: بيشيل كل المسافات، ويحوّل الأرقام العربية والفارسية للاتينية،
     * ويكبّر الحروف اللاتينية. الفاضي أو null بيرجع نص فاضي.
     */
    fun canonical(raw: String?): String {
        if (raw == null) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch.isWhitespace() -> Unit
                ch in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                ch in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                else -> sb.append(ch)
            }
        }
        return sb.toString().uppercase(Locale.ROOT)
    }

    /** null لو الرقم سليم، وإلا سبب الرفض. */
    fun problemOf(raw: String?): TableNumberProblem? {
        val value = canonical(raw)
        return when {
            value.isEmpty() -> TableNumberProblem.EMPTY
            value.length > MAX_LENGTH -> TableNumberProblem.TOO_LONG
            !allowedChars.matches(value) -> TableNumberProblem.INVALID_CHARS
            else -> null
        }
    }

    /** هل [candidate] هو نفس رقم أي طاولة في [openTables] (بعد التوحيد)؟ القيم الفاضية بتتجاهل. */
    fun isTaken(
        candidate: String,
        openTables: Collection<String?>,
    ): Boolean {
        val wanted = canonical(candidate)
        if (wanted.isEmpty()) return false
        return openTables.any { it != null && canonical(it) == wanted }
    }

    /** الطاولات المشغولة مرتبة ومن غير تكرار، لعرضها في نافذة الاختيار. */
    fun occupied(openTables: Collection<String?>): List<String> =
        openTables
            .mapNotNull { it?.let(::canonical)?.takeIf { value -> value.isNotEmpty() } }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
}
