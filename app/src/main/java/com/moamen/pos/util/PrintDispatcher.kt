package com.moamen.pos.util

import android.content.Context
import com.moamen.pos.R
import kotlinx.coroutines.withContext

/**
 * نتيجة إرسال مستند: [result] ناجحة لو كل الأجزاء اتطبعت (حتى لو على الاحتياطي)، وإلا أول فشل.
 * [fallbackStations] = أسماء المحطات اللي وقعت واتطبع بدالها على الافتراضية، و[queuedStations] = المحطات اللي مستنداتها
 * استنت في الطابور. الاسم الفاضي = المحطة الافتراضية.
 */
data class PrintOutcome(
    val result: Result<String>,
    val fallbackStations: List<String> = emptyList(),
    val queuedStations: List<String> = emptyList(),
    /** المستند راح لمحطة A4: النجاح معناه إن نافذة طباعة النظام اتفتحت (مش إن الورق خرج). */
    val viaSystemDialog: Boolean = false,
) {
    /** تنبيه للعرض (من `strings.xml`) لو حصل احتياطي أو طابور، وإلا null. */
    fun notice(context: Context): String? {
        val lines = mutableListOf<String>()
        if (fallbackStations.isNotEmpty()) {
            lines += context.getString(R.string.print_notice_fallback, joinNames(context, fallbackStations))
        }
        if (queuedStations.isNotEmpty()) {
            lines += context.getString(R.string.print_notice_queued, joinNames(context, queuedStations))
        }
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun joinNames(
        context: Context,
        names: List<String>,
    ): String =
        names
            .map { it.ifBlank { context.getString(R.string.printer_station_default_short) } }
            .distinct()
            .joinToString(context.getString(R.string.print_notice_names_separator))
}

/**
 * نقطة الإرسال الوحيدة للطباعة (خطة محطات الطباعة، المرحلة 2). بتوجّه المستند لمحطته ([PrintRouter])،
 * وبعدين **تولّد البايتات بإعدادات المحطة** (عرض الورق) علاوة على الإرسال، وبعدين:
 * - لو المحطة وقعت وهي إضافية والاحتياطي مفعّل: تطبع على الافتراضية (بايتات متولّدة من جديد لورقها) وتنبّه.
 * - لو لسه فاشل (أو الاحتياطي مقفول أو الافتراضية نفسها وقعت): المستند يستنى في [PrintQueueStore] وتقدر تعيد طباعته.
 *
 * زر «محطات الطباعة المتعددة» مقفول = إرسال واحد على الطابعة الحالية، من غير جدول ولا احتياطي ولا طابور (السلوك القديم بالظبط).
 * ولو الطابعة نفسها لسه ما اتحددتش ("NONE") ده خطأ إعداد مش عطل، فما بيتسجّلش في الطابور.
 */
@Suppress("TooManyFunctions") // مساعدات رسم وطباعة مترابطة
object PrintDispatcher {
    /** يطبع مستند واحد من النوع [docType]. [generate] بتولّد البايتات بإعدادات المحطة اللي اتوجّه لها. */
    suspend fun print(
        context: Context,
        docType: PrintDocType,
        settings: PrinterSettings,
        generate: (PrinterSettings) -> ByteArray,
    ): PrintOutcome = printRouted(context, docType, settings, null, generate)

    /**
     * زي [print] لمستند له قالب كامل لـ A4 ([a4]): لو التوجيه وصل لمحطة A4، بيتولّد الـ PDF ويتبعت لنافذة طباعة النظام
     * بدل [generate] (القالب المضغوط للحراري). لو وصل لمحطة حرارية أو الميزة مقفولة، نفس مسار [print] بالظبط (المرحلة 7).
     */
    suspend fun printWithA4(
        context: Context,
        docType: PrintDocType,
        settings: PrinterSettings,
        a4: A4Job,
        generate: (PrinterSettings) -> ByteArray,
    ): PrintOutcome = printRouted(context, docType, settings, a4, generate)

    private suspend fun printRouted(
        context: Context,
        docType: PrintDocType,
        settings: PrinterSettings,
        a4: A4Job?,
        generate: (PrinterSettings) -> ByteArray,
    ): PrintOutcome =
        withContext(AppDispatchers.io) {
            if (!AppSettingsManager.isMultiPrintStationsEnabled(context)) {
                return@withContext sendOnce(context, settings) { generate(settings) }
            }
            val route = routeFor(context, settings)
            val station = PrintRouter.stationFor(docType, route.stations, route.table)
            if (station.isA4 && a4 != null) {
                val document = withContext(AppDispatchers.default) { a4.document() }
                return@withContext PrintOutcome(A4PdfPrinter.print(context, a4.jobName, document), viaSystemDialog = true)
            }
            // محطة A4 من غير قالب A4 للمستند (المستدعي ما بعتش [a4]) ما ينفعش تاخد بايتات ESC/POS: الافتراضية بدلها
            runJob(context, docType, settings, if (station.isA4) route.stations.first() else station, route, generate)
        }

    /**
     * يطبع بون التحضير موزّع على المحطات حسب تصنيف بنوده. [generate] بتاخد إعدادات المحطة وبنودها وعنوان قسم
     * (اسم المحطة لما البون يتقسم على أكتر من محطة، وفاضي لو جزء واحد).
     */
    suspend fun <T> printKitchen(
        context: Context,
        settings: PrinterSettings,
        items: List<T>,
        categoryOf: (T) -> Long?,
        generate: (PrinterSettings, List<T>, String) -> ByteArray,
    ): PrintOutcome =
        withContext(AppDispatchers.io) {
            if (!AppSettingsManager.isMultiPrintStationsEnabled(context)) {
                return@withContext sendOnce(context, settings) { generate(settings, items, "") }
            }
            val route = routeFor(context, settings)
            val parts = PrintRouter.splitByStation(items, categoryOf, route.stations, route.table)
            val outcomes =
                parts.map { part ->
                    val title = if (parts.size > 1) displayName(context, part.station) else ""
                    runJob(context, PrintDocType.KITCHEN_TICKET, settings, part.station, route) { s -> generate(s, part.items, title) }
                }
            PrintOutcome(
                result = outcomes.firstOrNull { it.result.isFailure }?.result ?: outcomes.last().result,
                fallbackStations = outcomes.flatMap { it.fallbackStations },
                queuedStations = outcomes.flatMap { it.queuedStations },
            )
        }

    /** يعيد طباعة مستند فاشل من الطابور على نفس محطته (بنفس البايتات). */
    suspend fun retry(
        context: Context,
        settings: PrinterSettings,
        jobId: String,
    ): Result<String> =
        withContext(AppDispatchers.io) {
            val record =
                PrintQueueStore.load(context).firstOrNull { it.id == jobId && it.status == PrintJobStatus.FAILED }
                    ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.print_queue_job_missing)))
            val station =
                PrintStationStore.allStations(context, settings).firstOrNull { it.id == record.stationId }
                    ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.print_queue_station_missing)))
            val bytes =
                PrintQueueStore.readBytes(context, jobId)
                    ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.print_queue_bytes_missing)))
            val result = PrinterConfigManager.printReceipt(context, station.applyTo(settings), bytes)
            if (result.isSuccess) {
                PrintQueueStore.markDone(context, jobId)
            } else {
                PrintQueueStore.markFailed(context, jobId, result.exceptionOrNull()?.localizedMessage.orEmpty())
            }
            result
        }

    private class Route(
        val stations: List<PrintStation>,
        val table: PrintRoutingTable,
    )

    private fun routeFor(
        context: Context,
        settings: PrinterSettings,
    ): Route {
        val stations = PrintStationStore.allStations(context, settings)
        return Route(stations, PrintRoutingStore.load(context).pruned(stations.map { it.id }.toSet()))
    }

    private suspend fun runJob(
        context: Context,
        docType: PrintDocType,
        settings: PrinterSettings,
        station: PrintStation,
        route: Route,
        generate: (PrinterSettings) -> ByteArray,
    ): PrintOutcome {
        val stationSettings = station.applyTo(settings)
        val bytes =
            withContext(AppDispatchers.default) { renderSafely { generate(stationSettings) } }
                .getOrElse { return PrintOutcome(Result.failure(it)) }
        val first = PrinterConfigManager.printReceipt(context, stationSettings, bytes)
        if (first.isSuccess) {
            PrintQueueStore.addDone(context, record(docType, station, PrintJobStatus.DONE))
            return PrintOutcome(first)
        }
        if (stationSettings.connectionType == "NONE") return PrintOutcome(first)
        PrintFallback.fallbackFor(station, route.stations, route.table)?.let { fallback ->
            val fallbackSettings = fallback.applyTo(settings)
            val fallbackBytes = withContext(AppDispatchers.default) { renderSafely { generate(fallbackSettings) } }.getOrNull()
            val second = fallbackBytes?.let { PrinterConfigManager.printReceipt(context, fallbackSettings, it) }
            if (second != null && second.isSuccess) {
                PrintQueueStore.addDone(context, record(docType, station, PrintJobStatus.DONE, viaFallback = true))
                return PrintOutcome(second, fallbackStations = listOf(station.name))
            }
        }
        val error = first.exceptionOrNull()?.localizedMessage.orEmpty()
        PrintQueueStore.addFailed(context, record(docType, station, PrintJobStatus.FAILED, error), bytes)
        return PrintOutcome(first, queuedStations = listOf(station.name))
    }

    /** إرسال واحد على الطابعة الحالية من غير توجيه ولا طابور (السلوك القديم لما محطات الطباعة المتعددة مقفولة). */
    private suspend fun sendOnce(
        context: Context,
        settings: PrinterSettings,
        generate: () -> ByteArray,
    ): PrintOutcome =
        renderSafely(generate).fold(
            onSuccess = { PrintOutcome(PrinterConfigManager.printReceipt(context, settings, it)) },
            onFailure = { PrintOutcome(Result.failure(it)) },
        )

    /**
     * رسم المستند للصورة ممكن يفشل (ذاكرة أو حجم صورة غير صالح). الفشل بيرجع كنتيجة طباعة فاشلة بتظهر للمستخدم، مش
     * استثناء يوقع التطبيق. مفيش رجوع لنص خام: الصورة هي المسار الوحيد، فمفيش اختلاف ترميز بين الطابعات.
     */
    private fun renderSafely(generate: () -> ByteArray): Result<ByteArray> =
        try {
            Result.success(generate())
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException(e.message ?: "OutOfMemory", e))
        }

    private fun record(
        docType: PrintDocType,
        station: PrintStation,
        status: PrintJobStatus,
        error: String = "",
        viaFallback: Boolean = false,
    ): PrintJobRecord =
        PrintJobRecord(
            id = PrintQueueStore.newJobId(),
            docType = docType,
            stationId = station.id,
            stationName = station.name,
            createdAt = System.currentTimeMillis(),
            status = status,
            error = error,
            viaFallback = viaFallback,
        )

    private fun displayName(
        context: Context,
        station: PrintStation,
    ): String = station.name.ifBlank { context.getString(R.string.printer_station_default_short) }
}
