package com.moamen.pos.util.discovery

import android.content.Context
import com.moamen.pos.domain.printing.DiscoveryMerge
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterKind
import com.moamen.pos.domain.printing.PrinterTestPage
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrinterSettings

/** نتيجة الطباعة التجريبية: اتبعتت، أو إذن USB اترفض، أو فشلت بسبب [Failed.reason]. */
sealed interface TestPrintOutcome {
    data object Sent : TestPrintOutcome

    data object UsbDenied : TestPrintOutcome

    data class Failed(
        val reason: String,
    ) : TestPrintOutcome
}

/**
 * الطباعة التجريبية للطابعة المكتشفة قبل ما تتحفظ كمحطة: بتبعت صفحة ESC/POS ([PrinterTestPage]) مباشرة على الطابعة
 * ([PrintRouter.sendDirect] من غير توجيه ولا طابور ولا احتياطي، زي تجربة «الربط والاتصال»). بتأكد الاتصال وعرض الورق،
 * لكن مش بتضمن إن النوع صح: المستخدم هو اللي يحكم من الورقة.
 */
object DiscoveryTestPrint {
    private const val TEST_STATION_ID = "discovery_test"

    suspend fun run(
        context: Context,
        candidate: PrinterCandidate,
        paper: Int,
        base: PrinterSettings,
    ): TestPrintOutcome {
        val station = DiscoveryMerge.suggestedStation(candidate, TEST_STATION_ID, PrinterKind.THERMAL, paper)
        val usbDenied = candidate.source == DiscoverySource.USB && !UsbPrinterScanner(context).ensurePermission(candidate.address)
        return if (station == null || usbDenied) {
            if (usbDenied) TestPrintOutcome.UsbDenied else TestPrintOutcome.Failed("")
        } else {
            val bytes = PrinterTestPage.bytes(station.paperWidth, candidate.source.name, candidate.address)
            PrintRouter
                .sendDirect(context, station.applyTo(base), bytes)
                .fold(onSuccess = { TestPrintOutcome.Sent }, onFailure = { TestPrintOutcome.Failed(it.localizedMessage.orEmpty()) })
        }
    }
}
