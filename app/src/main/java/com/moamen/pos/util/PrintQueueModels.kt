package com.moamen.pos.util

/** حالة مستند في طابور الطباعة: فشل وبيستنى إعادة الطباعة، أو تمّت (بتفضل في السجل لفترة). */
enum class PrintJobStatus { FAILED, DONE }

/**
 * سجل مستند في طابور الطباعة. بايتات المستند الفاشل متخزنة في ملف لوحده ([PrintQueueStore])،
 * أما التمّت فبتتسجّل بياناتها بس.
 * [stationName] فاضي = المحطة الافتراضية. [viaFallback] = اتطبع على الافتراضية لأن [stationId] وقعت.
 */
data class PrintJobRecord(
    val id: String,
    val docType: PrintDocType,
    val stationId: String,
    val stationName: String,
    val createdAt: Long,
    val status: PrintJobStatus,
    val error: String = "",
    val viaFallback: Boolean = false,
)

/** قواعد تقليم الطابور (دوال نقية). القائمة بترتيب الأحدث أولاً. */
object PrintQueueRules {
    /** أقصى عدد مستندات فاشلة محفوظة بايتاتها (كل واحد ممكن يكون عشرات الكيلوبايت). */
    const val MAX_FAILED = 30

    /** أقصى عدد سجلات «تمت» للعرض (بيانات بس). */
    const val MAX_DONE = 20

    data class Trimmed(
        val kept: List<PrintJobRecord>,
        val dropped: List<PrintJobRecord>,
    )

    /** بيحتفظ بأحدث [MAX_FAILED] فاشل وأحدث [MAX_DONE] تمّت، والباقي بيتحذف مع بايتاته. */
    fun trim(records: List<PrintJobRecord>): Trimmed {
        val keepIds = HashSet<String>()
        keepIds += records.filter { it.status == PrintJobStatus.FAILED }.take(MAX_FAILED).map { it.id }
        keepIds += records.filter { it.status == PrintJobStatus.DONE }.take(MAX_DONE).map { it.id }
        val (kept, dropped) = records.partition { it.id in keepIds }
        return Trimmed(kept, dropped)
    }

    /** معرّف المستند صالح كاسم ملف (حروف وأرقام وشرطة سفلية بس) علشان ما يتخرجش من مجلد الطابور. */
    fun isSafeId(id: String): Boolean = id.isNotEmpty() && id.length <= 40 && id.all { it.isLetterOrDigit() && it.code < 128 || it == '_' }
}
