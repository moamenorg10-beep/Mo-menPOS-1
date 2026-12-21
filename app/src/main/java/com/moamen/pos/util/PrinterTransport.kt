package com.moamen.pos.util

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

/** إرسال بايتات ESC/POS إلى الطابعة عبر الشبكة أو البلوتوث أو USB (يُستدعى من [PrinterConfigManager.printReceipt]). */
internal object PrinterTransport {
    private const val CONNECT_SETTLE_MILLIS = 150L
    private const val CHUNK_DELAY_MILLIS = 40L

    /**
     * Sends ESC/POS print job over TCP Network Socket
     */
    suspend fun sendNetworkPrintJob(
        ip: String,
        port: Int,
        bytes: ByteArray,
    ): Result<String> =
        withContext(AppDispatchers.io) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, port), 3500)
                    socket.soTimeout = 4000
                    val os: OutputStream = socket.getOutputStream()
                    os.write(bytes)
                    os.flush()
                }
                Result.success("تم إرسال أمر الطباعة بنجاح إلى $ip:$port")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: java.io.IOException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            }
        }

    /**
     * Sends ESC/POS print job over Bluetooth RFCOMM (SPP) using real BluetoothAdapter & BluetoothSocket
     */
    suspend fun sendBluetoothPrintJob(
        context: Context,
        macAddress: String,
        bytes: ByteArray,
    ): Result<String> =
        withContext(AppDispatchers.io) {
            try {
                if (macAddress.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("لم يتم تحديد عنوان MAC لطابعة البلوتوث في الإعدادات"))
                }

                val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

                @Suppress("DEPRECATION") // fallback للأجهزة التي لا توفّر BluetoothManager.adapter
                val adapter =
                    bluetoothManager?.adapter ?: BluetoothAdapter.getDefaultAdapter()
                        ?: return@withContext Result.failure(IllegalStateException("البلوتوث غير متوفر على هذا الجهاز"))

                if (!adapter.isEnabled) {
                    return@withContext Result.failure(IllegalStateException("البلوتوث غير مفعّل، يرجى تشغيل البلوتوث من إعدادات الهاتف"))
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        return@withContext Result.failure(SecurityException("يرجى منح إذن الاتصال بالبلوتوث من إعدادات الهاتف"))
                    }
                }

                val device =
                    try {
                        adapter.getRemoteDevice(macAddress.trim())
                    } catch (e: IllegalArgumentException) {
                        return@withContext Result.failure(IllegalArgumentException("عنوان ماك البلوتوث غير صالح: $macAddress", e))
                    }

                // Standard Serial Port Profile (SPP) UUID for thermal receipt printers
                val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

                try {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    ) {
                        adapter.cancelDiscovery()
                    }
                } catch (_: SecurityException) {
                } catch (_: IllegalStateException) {
                }

                var socket: BluetoothSocket? = null
                var connected = false
                var lastError: Exception? = null

                // Strategy 1: Standard Secure RFCOMM Socket
                try {
                    socket = device.createRfcommSocketToServiceRecord(sppUuid)
                    socket.connect()
                    connected = true
                } catch (e1: kotlinx.coroutines.CancellationException) {
                    throw e1
                } catch (e1: Exception) {
                    // Bluetooth implementations expose platform-specific failures; preserve them while trying the legacy socket path.
                    lastError = e1
                    // Strategy 2: Insecure RFCOMM Socket for legacy or budget thermal printers
                    try {
                        try {
                            socket?.close()
                        } catch (_: java.io.IOException) {
                        }
                        socket = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
                        socket.connect()
                        connected = true
                    } catch (e2: kotlinx.coroutines.CancellationException) {
                        throw e2
                    } catch (e2: Exception) {
                        // Keep the reflection-based RFCOMM fallback for devices that reject both standard sockets.
                        lastError = e2
                        // Strategy 3: Reflection RFCOMM Socket on Channel 1
                        try {
                            try {
                                socket?.close()
                            } catch (_: java.io.IOException) {
                            }
                            val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                            socket = m.invoke(device, 1) as BluetoothSocket
                            socket.connect()
                            connected = true
                        } catch (e3: kotlinx.coroutines.CancellationException) {
                            throw e3
                        } catch (e3: Exception) {
                            // Record the final platform failure so the caller receives the actual connection error.
                            try {
                                socket?.close()
                            } catch (_: java.io.IOException) {
                            }
                            lastError = e3
                        }
                    }
                }

                if (connected && socket != null) {
                    try {
                        val os = socket.outputStream
                        // إرسال على دفعات صغيرة: صور الـ Raster كبيرة وبتفيض ذاكرة طابعات البلوتوث لو اتبعتت مرة واحدة
                        // مهلة صغيرة بعد الاتصال: بعض الطابعات بتضيّع أول البايتات
                        kotlinx.coroutines.delay(CONNECT_SETTLE_MILLIS)
                        var offset = 0
                        while (offset < bytes.size) {
                            val n = minOf(1024, bytes.size - offset)
                            os.write(bytes, offset, n)
                            os.flush()
                            offset += n
                            if (bytes.size > 4096) {
                                // حوالي 25KB في الثانية، علشان ذاكرة الطابعة ما تفيضش
                                kotlinx.coroutines.delay(CHUNK_DELAY_MILLIS)
                            }
                        }
                        // مهلة أطول قليلاً لتفريغ الإيصالات الطويلة قبل إغلاق المقبس (وبدون حجب الخيط)
                        kotlinx.coroutines.delay(500)
                        val devName =
                            try {
                                device.name ?: macAddress
                            } catch (_: SecurityException) {
                                macAddress
                            }
                        Result.success("تم إرسال أمر الطباعة بنجاح إلى طابعة البلوتوث الحقيقية ($devName)")
                    } finally {
                        try {
                            socket.close()
                        } catch (_: java.io.IOException) {
                        }
                    }
                } else {
                    val errMessage = lastError?.localizedMessage ?: "فشل الاتصال بطابعة البلوتوث"
                    Result.failure(
                        Exception("تعذر الاتصال بطابعة البلوتوث ($macAddress): $errMessage. تأكد من تشغيل الطابعة وإقرانها عبر البلوتوث"),
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: java.io.IOException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            } catch (e: IllegalStateException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            }
        }

    /**
     * Sends ESC/POS print job over USB OTG / Direct USB connection
     */
    suspend fun sendUsbPrintJob(
        context: Context,
        bytes: ByteArray,
    ): Result<String> =
        withContext(AppDispatchers.io) {
            try {
                val usbManager =
                    context.getSystemService(Context.USB_SERVICE) as? android.hardware.usb.UsbManager
                        ?: return@withContext Result.failure(IllegalStateException("خدمة USB غير متوفرة على هذا الجهاز"))
                val deviceList = usbManager.deviceList
                if (deviceList.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("لم يتم العثور على أي طابعة USB متصلة. يرجى توصيل الطابعة عبر كابل USB/OTG"),
                    )
                }

                // Find a USB printer interface (Class 7) or first device with OUT endpoint
                var targetDevice: android.hardware.usb.UsbDevice? = null
                var targetInterface: android.hardware.usb.UsbInterface? = null
                var targetEndpoint: android.hardware.usb.UsbEndpoint? = null

                for (device in deviceList.values) {
                    for (i in 0 until device.interfaceCount) {
                        val intf = device.getInterface(i)
                        for (e in 0 until intf.endpointCount) {
                            val ep = intf.getEndpoint(e)
                            if (ep.direction == android.hardware.usb.UsbConstants.USB_DIR_OUT) {
                                targetDevice = device
                                targetInterface = intf
                                targetEndpoint = ep
                                if (intf.interfaceClass == 7) break
                            }
                        }
                        if (targetDevice != null && targetInterface?.interfaceClass == 7) break
                    }
                    if (targetDevice != null && targetInterface?.interfaceClass == 7) break
                }

                if (targetDevice == null || targetInterface == null || targetEndpoint == null) {
                    return@withContext Result.failure(IllegalStateException("تعذر العثور على منفذ طباعة متوافق في أجهزة USB المتصلة"))
                }

                val connection =
                    usbManager.openDevice(targetDevice)
                        ?: return@withContext Result.failure(SecurityException("يرجى منح إذن استخدام طابعة USB عند ظهور النافذة التنبيهية"))

                try {
                    connection.claimInterface(targetInterface, true)
                    // إرسال على دفعات 16KB (حد bulkTransfer في أندرويد)
                    var transferred = 0
                    var sent = 0
                    while (sent < bytes.size) {
                        val n = minOf(16384, bytes.size - sent)
                        val chunk = if (sent == 0 && n == bytes.size) bytes else bytes.copyOfRange(sent, sent + n)
                        val r = connection.bulkTransfer(targetEndpoint, chunk, chunk.size, 5000)
                        if (r <= 0) { // صفر كمان فشل، وإلا الحلقة ما تخلصش
                            transferred = -1
                            break
                        }
                        sent += r // المنقول فعلاً (ممكن يبقى أقل من الدفعة)
                        transferred = sent
                    }
                    connection.releaseInterface(targetInterface)
                    if (transferred >= 0) {
                        Result.success("تم إرسال أمر الطباعة بنجاح إلى طابعة USB (${targetDevice.productName ?: targetDevice.deviceName})")
                    } else {
                        Result.failure(Exception("فشل إرسال البيانات لطابعة USB ($transferred)"))
                    }
                } finally {
                    connection.close()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Result.failure(e)
            } catch (e: IllegalStateException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            }
        }
}
