package com.moamen.pos.util

import android.content.Context

/**
 * قرارات التوجيه: كل مستند بيعدّي بنوعه ([PrintDocType]) ومنه لمحطته ([PrintStation]).
 * الإرسال الفعلي (توليد البايتات بعد التوجيه، الاحتياطي، الطابور) في [PrintDispatcher].
 *
 * قائمة المحطات المتاحة أولها دايماً المحطة الافتراضية ([PrintStationStore.allStations])، وطول ما زر
 * «محطات الطباعة المتعددة» مقفول هي الوحيدة، فكل المستندات بتروح الطابعة الحالية زي ما كانت.
 */
object PrintRouter {
    /** المحطة الافتراضية لأي مستند لما الميزة مقفولة (مفيش جدول توجيه). */
    fun stationFor(
        docType: PrintDocType,
        settings: PrinterSettings,
    ): PrintStation =
        when (docType) {
            PrintDocType.CUSTOMER_RECEIPT,
            PrintDocType.KITCHEN_TICKET,
            PrintDocType.BARCODE_LABEL,
            PrintDocType.REPORT,
            PrintDocType.INVENTORY_DOC,
            -> PrintStation.fromSettings(settings)
        }

    /**
     * محطة مستند من النوع [docType] حسب [table]. محطة مش موجودة (اتحذفت) أو محطة A4 لمستند ما بيدعمش A4
     * ([PrintDocType.supportsA4]) بترجع للافتراضية.
     */
    fun stationFor(
        docType: PrintDocType,
        stations: List<PrintStation>,
        table: PrintRoutingTable,
    ): PrintStation = resolve(table.docRoutes[docType], stations, docType)

    /** هل المحطة [station] ينفع تستلم مستند من النوع [docType]؟ محطة A4 للمستندات اللي بتدعم A4 بس. */
    fun canUse(
        docType: PrintDocType,
        station: PrintStation,
    ): Boolean = !station.isA4 || docType.supportsA4

    /**
     * بيوزّع بنود بون التحضير على المحطات حسب تصنيف كل بند.
     * البند اللي تصنيفه موجّه لمحطة موجودة بيروح لها، وغير كده (من غير تصنيف أو تصنيف من غير توجيه أو محطته اتحذفت)
     * بيروح لمحطة بون التحضير. الأجزاء بترتيب أول ظهور للمحطة، وترتيب البنود جوه كل جزء محفوظ.
     * مفيش أجزاء فاضية، ولو القائمة فاضية بيرجع جزء واحد فاضي لمحطة بون التحضير.
     */
    fun <T> splitByStation(
        items: List<T>,
        categoryOf: (T) -> Long?,
        stations: List<PrintStation>,
        table: PrintRoutingTable,
    ): List<StationPart<T>> {
        val kitchen = stationFor(PrintDocType.KITCHEN_TICKET, stations, table)
        if (items.isEmpty()) return listOf(StationPart(kitchen, emptyList()))
        val grouped = LinkedHashMap<String, MutableList<T>>()
        for (item in items) {
            val explicit =
                categoryOf(item)
                    ?.let { table.categoryRoutes[it] }
                    ?.let { id -> stations.firstOrNull { it.id == id && canUse(PrintDocType.KITCHEN_TICKET, it) } }
            grouped.getOrPut((explicit ?: kitchen).id) { mutableListOf() } += item
        }
        return grouped.map { (id, part) -> StationPart(stations.first { it.id == id }, part) }
    }

    /**
     * إرسال مباشر للمحطة الافتراضية من غير توجيه ولا احتياطي ولا طابور: للطباعة التجريبية في «الربط والاتصال»
     * (بتجرّب إعدادات الاتصال قبل الحفظ، فما ينفعش تروح لمحطة تانية).
     */
    suspend fun sendDirect(
        context: Context,
        settings: PrinterSettings,
        bytes: ByteArray,
    ): Result<String> = PrinterConfigManager.printReceipt(context, settings, bytes)

    private fun resolve(
        id: String?,
        stations: List<PrintStation>,
        docType: PrintDocType,
    ): PrintStation = stations.firstOrNull { it.id == id && canUse(docType, it) } ?: stations.first()
}
