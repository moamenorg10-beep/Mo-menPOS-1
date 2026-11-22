package com.moamen.pos.ui.screens.printer

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.moamen.pos.R
import com.moamen.pos.domain.printing.BluetoothScanPlan
import com.moamen.pos.domain.printing.DiscoveryEntry
import com.moamen.pos.domain.printing.DiscoveryPermissions
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.GuessConfidence
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterKind

/**
 * حالة نافذة اكتشاف الطابعات (المرحلة 9). كل فحص جديد بياخد رقم دفعة ([begin])، وأي نتيجة بتوصل من فحص قديم اتلغى
 * (رقمه مش الحالي) بتتجاهل، فإعادة الفحص ما بتخلطش النتايج ولا بتقفل المؤشر بدري.
 */
@Stable
class PrinterDiscoveryState {
    val found = mutableStateListOf<PrinterCandidate>()
    var scanning by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var networkProgress by mutableFloatStateOf(0f)
    var bluetoothPlan by mutableStateOf(BluetoothScanPlan.FULL)
    var onLocalNetwork by mutableStateOf(true)
    var selected by mutableStateOf<DiscoveryEntry?>(null)
    private var generation = 0

    /** بداية فحص جديد: بيمسح النتايج القديمة وبيرجّع رقم الدفعة. */
    fun begin(
        plan: BluetoothScanPlan,
        onLan: Boolean,
    ): Int {
        generation++
        found.clear()
        networkProgress = 0f
        bluetoothPlan = plan
        onLocalNetwork = onLan
        scanning = true
        finished = false
        return generation
    }

    fun add(
        batch: Int,
        candidate: PrinterCandidate,
    ) {
        if (batch == generation) found += candidate
    }

    fun progress(
        batch: Int,
        value: Float,
    ) {
        if (batch == generation) networkProgress = value
    }

    fun end(batch: Int) {
        if (batch == generation) {
            scanning = false
            finished = true
        }
    }
}

/** أذونات الاكتشاف الممنوحة حالياً من اللي بيطلبه [DiscoveryPermissions] على إصدار الجهاز. */
internal fun grantedDiscoveryPermissions(context: Context): Set<String> =
    DiscoveryPermissions
        .requestable(Build.VERSION.SDK_INT)
        .filter { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        .toSet()

@StringRes
internal fun PrinterKind.labelRes(): Int =
    when (this) {
        PrinterKind.THERMAL -> R.string.printer_discovery_kind_thermal
        PrinterKind.REGULAR -> R.string.printer_discovery_kind_regular
        else -> R.string.printer_discovery_kind_unknown
    }

@StringRes
internal fun GuessConfidence.labelRes(): Int =
    when (this) {
        GuessConfidence.HIGH -> R.string.printer_discovery_confidence_high
        GuessConfidence.MEDIUM -> R.string.printer_discovery_confidence_medium
        GuessConfidence.LOW -> R.string.printer_discovery_confidence_low
    }

@StringRes
internal fun DiscoverySource.labelRes(): Int =
    when (this) {
        DiscoverySource.BLUETOOTH -> R.string.printer_discovery_source_bluetooth
        DiscoverySource.NETWORK -> R.string.printer_discovery_source_network
        DiscoverySource.USB -> R.string.printer_discovery_source_usb
    }
