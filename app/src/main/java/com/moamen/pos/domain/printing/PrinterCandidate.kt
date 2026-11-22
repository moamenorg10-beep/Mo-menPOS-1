package com.moamen.pos.domain.printing

import com.moamen.pos.util.PrintStation

/** مصدر الاكتشاف (المرحلة 9): بلوتوث أو USB أو الشبكة المحلية. */
enum class DiscoverySource { BLUETOOTH, USB, NETWORK }

/**
 * نوع الطابعة المرجَّح. **ترجيح مش ضمان**: بيتخمّن من الاتصال وشركة الجهاز واسمه، وبعدها طباعة تجريبية تأكد.
 * [NOT_PRINTER] جهاز واضح إنه مش طابعة (سماعة، موبايل...) وما بيتعرضش في النتايج.
 */
enum class PrinterKind { THERMAL, REGULAR, UNKNOWN, NOT_PRINTER }

/** قوة التخمين: HIGH إشارتين مستقلتين متفقتين، MEDIUM إشارة واحدة، LOW تلميح ضعيف. */
enum class GuessConfidence { LOW, MEDIUM, HIGH }

/**
 * تخمين نوع الطابعة وورقها. [paperWidth] = 58 أو 80 للحراري، و[PrintStation.PAPER_A4] للطابعة العادية.
 * عرض الورق نفسه ترجيح من الاسم (أو الافتراضي حسب الاتصال) ولازم يتأكد بالطباعة التجريبية.
 */
data class PrinterGuess(
    val kind: PrinterKind,
    val confidence: GuessConfidence,
    val paperWidth: Int,
)

/**
 * طابعة اتلقت في الفحص. [address]: عنوان MAC للبلوتوث، عنوان IP للشبكة، أو `VVVV:PPPP` (معرّفا الشركة والمنتج) لـ USB.
 * [name] ممكن يبقى فاضي (طابعة شبكة ما أعلنتش عن اسمها)، والشاشة بتعرض العنوان بدله.
 */
data class PrinterCandidate(
    val source: DiscoverySource,
    val name: String,
    val address: String,
    val port: Int,
    val guess: PrinterGuess,
    val paired: Boolean = false,
) {
    /** مفتاح التكرار: نفس المصدر ونفس العنوان = نفس الطابعة (المنفذ مش جزء منه). */
    val key: String get() = source.name + "|" + address.trim().lowercase()
}
