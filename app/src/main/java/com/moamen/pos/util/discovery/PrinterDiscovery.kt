package com.moamen.pos.util.discovery

import android.content.Context
import com.moamen.pos.domain.printing.BluetoothScanPlan
import com.moamen.pos.domain.printing.PrinterCandidate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * اكتشاف الطابعات (المرحلة 9): بيشغّل ماسحات البلوتوث وUSB والشبكة مع بعض ويبعت كل طابعة تتلقى لـ [onFound]. بيخلص لما الماسحات
 * كلها تخلص، وإلغاؤه (إلغاء الـ coroutine اللي شغّله) بيوقف البحث ويفكّ المستقبِلات.
 * كل النداءات على خيط المُنادي (الواجهة)، والشغل التقيل جوه الماسحات على خيوط الإدخال والإخراج.
 */
class PrinterDiscovery(
    private val context: Context,
) {
    /**
     * [bluetooth] خطة البلوتوث حسب الأذونات. [onProgress] بتبلّغ بتقدم فحص الشبكة من 0 إلى 1.
     */
    suspend fun run(
        bluetooth: BluetoothScanPlan,
        onFound: (PrinterCandidate) -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        coroutineScope {
            launch { UsbPrinterScanner(context).scan().forEach(onFound) }
            launch { BluetoothPrinterScanner(context).scan(bluetooth).collect { onFound(it) } }
            launch {
                NetworkPrinterScanner(context)
                    .scan { done, total -> onProgress(if (total == 0) 1f else done.toFloat() / total) }
                    .collect { onFound(it) }
            }
        }
    }
}
