package com.moamen.pos.util

/**
 * جدول توجيه الطباعة (خطة محطات الطباعة، المرحلة 2). بيتخزّن في إعدادات الجهاز ([PrintRoutingStore]) مش في قاعدة البيانات،
 * وبيتجاهله الإرسال كله طول ما زر «محطات الطباعة المتعددة» مقفول.
 *
 * - [docRoutes]: نوع المستند إلى معرّف محطة. اللي مش موجود فيه بيروح للمحطة الافتراضية.
 * - [categoryRoutes]: تصنيف المنتج إلى معرّف محطة، وبيتطبّق على بون التحضير بس. التصنيف اللي مش موجود هنا
 *   بيتبع محطة بون التحضير في [docRoutes]. ولو التصنيف موجّه صراحة للمحطة الافتراضية بيفضل محفوظ
 *   (يختلف عن «يتبع بون التحضير» لما بون التحضير نفسه موجّه لمحطة تانية).
 * - [fallbackToDefault]: لو محطة إضافية وقعت، اطبع على الافتراضية مع تنبيه. لو مقفول أو الافتراضية نفسها وقعت،
 *   المستند بيستنى في الطابور ([PrintQueueStore]).
 */
data class PrintRoutingTable(
    val docRoutes: Map<PrintDocType, String> = emptyMap(),
    val categoryRoutes: Map<Long, String> = emptyMap(),
    val fallbackToDefault: Boolean = true,
) {
    /** بيضبط محطة [docType]. الافتراضية = مفيش توجيه (بيتشال من الجدول علشان الحفظ يفضل نضيف). */
    fun withDocRoute(
        docType: PrintDocType,
        stationId: String,
    ): PrintRoutingTable =
        copy(
            docRoutes =
                if (stationId == PrintStation.DEFAULT_ID) docRoutes - docType else docRoutes + (docType to stationId),
        )

    /** بيضبط محطة تصنيف. null = يتبع بون التحضير (بيتشال من الجدول). */
    fun withCategoryRoute(
        categoryId: Long,
        stationId: String?,
    ): PrintRoutingTable =
        copy(categoryRoutes = if (stationId == null) categoryRoutes - categoryId else categoryRoutes + (categoryId to stationId))

    /** بيشيل كل توجيه لمحطة اتحذفت. */
    fun withoutStation(stationId: String): PrintRoutingTable =
        copy(
            docRoutes = docRoutes.filterValues { it != stationId },
            categoryRoutes = categoryRoutes.filterValues { it != stationId },
        )

    /** بيشيل أي توجيه لمحطة مش موجودة في [validIds] (المحطة الافتراضية دايماً صالحة). */
    fun pruned(validIds: Set<String>): PrintRoutingTable {
        val valid = validIds + PrintStation.DEFAULT_ID
        return copy(
            docRoutes = docRoutes.filterValues { it in valid },
            categoryRoutes = categoryRoutes.filterValues { it in valid },
        )
    }
}

/** جزء من بون التحضير ليتطبع على [station]: البنود اللي توجّهت لها. */
data class StationPart<T>(
    val station: PrintStation,
    val items: List<T>,
)

/** قرار الاحتياطي لما محطة تفشل (دالة نقية بدون Android). */
object PrintFallback {
    /**
     * المحطة اللي نجرّب عليها بعد فشل [failed]: الافتراضية لو المحطة الفاشلة إضافية والاحتياطي مفعّل، وإلا null
     * (يعني المستند يستنى في الطابور).
     */
    fun fallbackFor(
        failed: PrintStation,
        stations: List<PrintStation>,
        table: PrintRoutingTable,
    ): PrintStation? =
        if (failed.id != PrintStation.DEFAULT_ID && table.fallbackToDefault) {
            stations.firstOrNull { it.id == PrintStation.DEFAULT_ID }
        } else {
            null
        }
}
