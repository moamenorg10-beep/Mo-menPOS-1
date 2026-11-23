package com.moamen.pos.util.discovery

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.moamen.pos.domain.printing.BluetoothScanPlan
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterGuesser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * فحص البلوتوث (المرحلة 9): الأجهزة المقترنة فوراً، وبعدين البحث عن الأجهزة القريبة غير المقترنة لو الخطة
 * [BluetoothScanPlan.FULL]. الأذونات بتتفحص قبل كده في [com.moamen.pos.domain.printing.DiscoveryPermissions]،
 * وأي رفض وقت التنفيذ ([SecurityException]) بيتحول لنتيجة فاضية مش انهيار.
 */
@SuppressLint("MissingPermission")
class BluetoothPrinterScanner(
    private val context: Context,
) {
    /** بيبعت كل جهاز يتلقى، وبيخلص لما البحث يخلص (أو يتلغى بإلغاء الـ collector). الخطة الغير كاملة بتتخطى البحث. */
    fun scan(plan: BluetoothScanPlan): Flow<PrinterCandidate> =
        channelFlow {
            val adapter = adapter()
            if (adapter != null && plan != BluetoothScanPlan.UNAVAILABLE && isEnabled(adapter)) {
                for (device in bonded(adapter)) candidateOf(device, paired = true)?.let { send(it) }
                if (plan == BluetoothScanPlan.FULL) discover(adapter)
            }
        }

    @Suppress("DEPRECATION") // fallback للأجهزة التي لا توفّر BluetoothManager.adapter
    private fun adapter(): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter ?: BluetoothAdapter.getDefaultAdapter()

    private fun isEnabled(adapter: BluetoothAdapter): Boolean =
        try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            false
        }

    private fun bonded(adapter: BluetoothAdapter): Set<BluetoothDevice> =
        try {
            adapter.bondedDevices.orEmpty()
        } catch (_: SecurityException) {
            emptySet()
        }

    private fun candidateOf(
        device: BluetoothDevice?,
        paired: Boolean,
    ): PrinterCandidate? =
        try {
            val address = device?.address
            if (device == null || address.isNullOrBlank()) {
                null
            } else {
                val name = device.name.orEmpty()
                val guess = PrinterGuesser.bluetooth(name, device.bluetoothClass?.deviceClass)
                PrinterCandidate(DiscoverySource.BLUETOOTH, name, address, PrinterGuesser.PORT_RAW, guess, paired)
            }
        } catch (_: SecurityException) {
            null
        }

    private suspend fun ProducerScope<PrinterCandidate>.discover(adapter: BluetoothAdapter) {
        val finished = CompletableDeferred<Unit>()
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    receiverContext: Context,
                    intent: Intent,
                ) {
                    when (intent.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            candidateOf(device, paired = false)?.let { trySend(it) }
                        }

                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            finished.complete(Unit)
                        }
                    }
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        try {
            if (startDiscovery(adapter)) withTimeoutOrNull(DISCOVERY_TIMEOUT_MS) { finished.await() }
        } finally {
            stopDiscovery(adapter)
            context.unregisterReceiver(receiver)
        }
    }

    private fun startDiscovery(adapter: BluetoothAdapter): Boolean =
        try {
            adapter.startDiscovery()
        } catch (_: SecurityException) {
            false
        }

    private fun stopDiscovery(adapter: BluetoothAdapter) {
        try {
            adapter.cancelDiscovery()
        } catch (_: SecurityException) {
            // الإذن اتسحب أثناء البحث: مفيش حاجة تتقفل
        }
    }

    private companion object {
        /** البحث الكلاسيكي بيخلص لوحده في حدود 12 ثانية؛ ده حد أمان لو إشارة الانتهاء ما وصلتش. */
        const val DISCOVERY_TIMEOUT_MS = 20_000L
    }
}
