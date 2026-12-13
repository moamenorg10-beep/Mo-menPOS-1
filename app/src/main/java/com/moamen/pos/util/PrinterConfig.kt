package com.moamen.pos.util

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.content.ContextCompat
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem

internal const val DEFAULT_EMPTY_STRING = ""

object PrinterConfigManager : PrinterTicketsAndLabels() {
    fun getSettings(context: Context): PrinterSettings = PrinterSettingsStore.getSettings(context)

    fun saveSettings(
        context: Context,
        settings: PrinterSettings,
    ) {
        PrinterSettingsStore.saveSettings(context, settings)
    }

    /**
     * يرسم فاتورة العميل كصورة بالشكل المختار: الجدول المتصل ("BOXED") أو شكل النص ("TEXT"). المعاينة والطباعة بيستعملوا
     * نفس الدالة فالشكل متطابق. الصورة بتتحرر على المستدعي.
     */
    fun renderReceipt(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String = "ج.م",
        cashierName: String = "",
    ): Bitmap =
        if (settings.receiptStyle == "TEXT") {
            ImagePrint.preview(ReceiptTextDocument.build(order, items, settings, currencySymbol, cashierName), settings)
        } else {
            ReceiptBitmapRenderer.render(order, items, settings, cashierName)
        }

    /**
     * نقطة الدخول الموحدة لطباعة فاتورة العميل. كله صورة Raster (من غير نص ولا كود صفحة): الجدول المتصل، وشكل النص لو
     * اخترته أو لو رسم الجدول فشل لأي سبب، فالطباعة ما بتقفش وما بتتغيّرش بحسب الطابعة.
     */
    fun generateReceiptBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String = "ج.م",
        cashierName: String = "",
    ): ByteArray {
        if (settings.receiptStyle != "TEXT") {
            val boxed =
                runCatching {
                    ReceiptBitmapRenderer.buildPrintBytes(order, items, settings, cashierName)
                }.getOrNull()
            if (boxed != null) return boxed
        }
        return ImagePrint.bytes(
            ReceiptTextDocument.build(order, items, settings, currencySymbol, cashierName),
            settings,
            ImagePrint.Job(openDrawer = ImagePrint.shouldOpenDrawer(order, settings), copies = settings.copiesCount),
        )
    }

    /**
     * Retrieves currently paired Bluetooth printers
     */
    fun getPairedBluetoothPrinters(context: Context): List<Pair<String, String>> {
        return try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

            @Suppress("DEPRECATION") // fallback للأجهزة التي لا توفّر BluetoothManager.adapter
            val adapter = bluetoothManager?.adapter ?: BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    return emptyList()
                }
            }

            val bonded = adapter.bondedDevices ?: return emptyList()
            bonded.map { device ->
                val name =
                    try {
                        device.name ?: "طابعة بلوتوث"
                    } catch (_: SecurityException) {
                        "طابعة حرارية"
                    }
                val mac = device.address ?: ""
                Pair(name, mac)
            }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    /**
     * Unified print job dispatcher for Network, Bluetooth and USB thermal printers
     */
    @Suppress("ReturnCount") // رفض مبكر لنوع اتصال غير صالح قبل الإرسال
    suspend fun printReceipt(
        context: Context,
        settings: PrinterSettings,
        bytes: ByteArray,
    ): Result<String> {
        val target =
            when (settings.connectionType) {
                "NETWORK" -> "NETWORK:${settings.networkIpAddress}:${settings.networkPort}"
                "BLUETOOTH" -> "BLUETOOTH:${settings.bluetoothMacAddress}"
                "USB" -> "USB"
                "NONE" -> return Result.failure(IllegalStateException("لم يتم اختيار طابعة بعد. افتح إعدادات الطابعة واختر نوع الاتصال."))
                else -> return Result.failure(IllegalArgumentException("نوع اتصال الطابعة غير مدعوم: ${settings.connectionType}"))
            }
        return PrinterGate.send(target, bytes.size) {
            when (settings.connectionType) {
                "NETWORK" -> PrinterTransport.sendNetworkPrintJob(settings.networkIpAddress, settings.networkPort, bytes)
                "BLUETOOTH" -> PrinterTransport.sendBluetoothPrintJob(context, settings.bluetoothMacAddress, bytes)
                else -> PrinterTransport.sendUsbPrintJob(context, bytes)
            }
        }
    }
}
