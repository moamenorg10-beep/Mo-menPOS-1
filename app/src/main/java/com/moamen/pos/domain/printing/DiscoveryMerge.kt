package com.moamen.pos.domain.printing

import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules

/** طابعة في قائمة النتايج. [matched] = المحطة الموجودة فعلاً لنفس الطابعة (أو null لو لسه مش مضافة). */
data class DiscoveryEntry(
    val candidate: PrinterCandidate,
    val matched: PrintStation?,
)

/** دمج نتايج الماسحات الثلاثة في قائمة واحدة: من غير تكرار، من غير أجهزة مش طابعات، وبترتيب الأرجح الأول. */
object DiscoveryMerge {
    /**
     * [found] كل اللي اتلقى (ممكن نفس الطابعة تظهر أكتر من مرة، زي بلوتوث اتلقت مقترنة وبعدين في الفحص، أو شبكة بالمنفذ ثم بالاسم).
     * [stations] المحطات الحالية (الافتراضية والإضافية) لتعليم اللي مضاف بالفعل.
     */
    fun merge(
        found: Collection<PrinterCandidate>,
        stations: List<PrintStation>,
    ): List<DiscoveryEntry> {
        val byKey = LinkedHashMap<String, PrinterCandidate>()
        for (candidate in found) {
            if (candidate.guess.kind == PrinterKind.NOT_PRINTER) continue
            val previous = byKey[candidate.key]
            byKey[candidate.key] = if (previous == null) candidate else combine(previous, candidate)
        }
        return byKey.values
            .map { DiscoveryEntry(it, stations.firstOrNull { station -> matches(it, station) }) }
            .sortedWith(
                compareBy<DiscoveryEntry> { it.matched != null }
                    .thenBy { it.candidate.guess.kind.ordinal }
                    .thenByDescending { it.candidate.guess.confidence.ordinal }
                    .thenByDescending { it.candidate.paired }
                    .thenBy { it.candidate.name.lowercase() },
            )
    }

    /** نفس الطابعة لقيناها مرتين: بنحتفظ بالأقوى تخميناً، ونكمّل الاسم الفاضي والإقران من التانية. */
    private fun combine(
        a: PrinterCandidate,
        b: PrinterCandidate,
    ): PrinterCandidate {
        val best = if (b.guess.confidence.ordinal > a.guess.confidence.ordinal) b else a
        return best.copy(name = best.name.ifBlank { (if (best === a) b else a).name }, paired = a.paired || b.paired)
    }

    /**
     * هل [station] هي نفس الطابعة؟ بلوتوث بعنوان MAC، وشبكة بعنوان IP، وUSB أي محطة USB
     * (محطة USB واحدة بس مسموحة لأن الإرسال ما بياخدش معرّف جهاز).
     */
    fun matches(
        candidate: PrinterCandidate,
        station: PrintStation,
    ): Boolean =
        when (candidate.source) {
            DiscoverySource.BLUETOOTH -> {
                station.connectionType == "BLUETOOTH" &&
                    station.bluetoothMacAddress.trim().equals(candidate.address.trim(), ignoreCase = true)
            }

            DiscoverySource.NETWORK -> {
                station.connectionType == "NETWORK" && station.networkIpAddress.trim() == candidate.address.trim()
            }

            DiscoverySource.USB -> {
                station.connectionType == "USB"
            }
        }

    /**
     * المحطة المقترحة للطابعة [candidate] بالنوع اللي المستخدم اختاره ([kind]) وعرض الورق [paper] (للحراري بس).
     * الاسم فاضي علشان المستخدم هو اللي يسميها (مطبخ، بار...). الحراري بيتوصّل بنوع اتصال الطابعة نفسها، والطابعة العادية
     * (A4) بتبقى محطة «طابعة النظام» لأن أندرويد هو اللي بيختار الطابعة (الشاشة بتعرضها بس لو زر «الطباعة على A4» مفعّل).
     * بترجّع null لنوع [PrinterKind.NOT_PRINTER].
     */
    fun suggestedStation(
        candidate: PrinterCandidate,
        id: String,
        kind: PrinterKind,
        paper: Int,
    ): PrintStation? =
        when (kind) {
            PrinterKind.REGULAR -> {
                PrintStation(id, PrintStation.CONNECTION_SYSTEM, "", "", "", PrinterGuesser.PORT_RAW, PrintStation.PAPER_A4)
            }

            PrinterKind.THERMAL, PrinterKind.UNKNOWN -> {
                thermalStation(candidate, id, PrintStationRules.paperFor(candidate.source.name, paper))
            }

            PrinterKind.NOT_PRINTER -> {
                null
            }
        }

    private fun thermalStation(
        candidate: PrinterCandidate,
        id: String,
        paper: Int,
    ): PrintStation =
        when (candidate.source) {
            DiscoverySource.BLUETOOTH -> {
                PrintStation(id, "BLUETOOTH", candidate.name, candidate.address, "", PrinterGuesser.PORT_RAW, paper)
            }

            DiscoverySource.NETWORK -> {
                PrintStation(id, "NETWORK", "", "", candidate.address, candidate.port, paper)
            }

            DiscoverySource.USB -> {
                PrintStation(id, "USB", "", "", "", PrinterGuesser.PORT_RAW, paper)
            }
        }
}
