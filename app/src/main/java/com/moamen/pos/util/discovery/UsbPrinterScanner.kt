package com.moamen.pos.util.discovery

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterGuesser
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * فحص أجهزة USB الموصولة (المرحلة 9) وطلب إذن استخدام الطابعة. الإرسال الحالي ([com.moamen.pos.util.PrinterTransport.sendUsbPrintJob])
 * بيفتح الجهاز مباشرة وبيفشل من غير إذن، ومفيش مكان تاني في التطبيق بيطلب الإذن، فالطلب بيتعمل هنا لما المستخدم يختار الطابعة.
 * معرّف الجهاز ([PrinterCandidate.address]) = `VVVV:PPPP` (الشركة والمنتج بالهكس).
 */
class UsbPrinterScanner(
    private val context: Context,
) {
    private fun manager(): UsbManager? = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    /** كل جهاز USB موصول يبان إنه ممكن يكون طابعة (غير الطابعات بيتشال في الدمج). */
    fun scan(): List<PrinterCandidate> =
        manager()
            ?.deviceList
            ?.values
            .orEmpty()
            .map { candidateOf(it) }

    private fun candidateOf(device: UsbDevice): PrinterCandidate {
        var printerInterface = false
        var outEndpoint = false
        for (i in 0 until device.interfaceCount) {
            val usbInterface = device.getInterface(i)
            printerInterface = printerInterface || PrinterGuesser.isPrinterInterfaceClass(usbInterface.interfaceClass)
            for (e in 0 until usbInterface.endpointCount) {
                outEndpoint = outEndpoint || usbInterface.getEndpoint(e).direction == UsbConstants.USB_DIR_OUT
            }
        }
        val name = productNameOf(device)
        val guess = PrinterGuesser.usb(device.vendorId, name, printerInterface, outEndpoint)
        return PrinterCandidate(DiscoverySource.USB, name, addressOf(device), PrinterGuesser.PORT_RAW, guess)
    }

    private fun productNameOf(device: UsbDevice): String =
        try {
            device.productName.orEmpty()
        } catch (_: SecurityException) {
            ""
        }

    /**
     * هل الإذن ممنوح للجهاز [address]؟ لو لأ بيطلبه من المستخدم (نافذة النظام) وبيستنى الرد لحد دقيقة.
     * false لو الجهاز اتفصل أو المستخدم رفض أو الوقت خلص.
     */
    suspend fun ensurePermission(address: String): Boolean {
        val usbManager = manager()
        val device = usbManager?.deviceList?.values?.firstOrNull { addressOf(it) == address }
        return when {
            usbManager == null || device == null -> false
            usbManager.hasPermission(device) -> true
            else -> withTimeoutOrNull(PERMISSION_TIMEOUT_MS) { requestPermission(usbManager, device) } ?: false
        }
    }

    // الـ PendingIntent لازم mutable من أندرويد 12 (النظام بيملا فيه نتيجة الإذن) وقبل كده هو mutable افتراضياً
    @SuppressLint("UnspecifiedImmutableFlag")
    private suspend fun requestPermission(
        usbManager: UsbManager,
        device: UsbDevice,
    ): Boolean =
        suspendCancellableCoroutine { continuation ->
            val action = context.packageName + PERMISSION_ACTION_SUFFIX
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        receiverContext: Context,
                        intent: Intent,
                    ) {
                        unregister(this)
                        if (continuation.isActive) continuation.resume(intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false))
                    }
                }
            ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
            continuation.invokeOnCancellation { unregister(receiver) }
            // أندرويد 12 وأحدث بيملا الـ extras جوه الـ PendingIntent فلازم يبقى mutable (الـ Intent صريح بحزمة التطبيق)
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pending =
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or mutable,
                )
            usbManager.requestPermission(device, pending)
        }

    private fun unregister(receiver: BroadcastReceiver) {
        try {
            context.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // اتشال قبل كده (الرد وصل ثم اتلغى الانتظار)
        }
    }

    companion object {
        private const val PERMISSION_ACTION_SUFFIX = ".USB_PRINTER_PERMISSION"
        private const val PERMISSION_TIMEOUT_MS = 60_000L

        /** معرّف عرض ثابت للجهاز: `VVVV:PPPP`. */
        fun addressOf(device: UsbDevice): String = String.format(Locale.ROOT, "%04X:%04X", device.vendorId, device.productId)
    }
}
