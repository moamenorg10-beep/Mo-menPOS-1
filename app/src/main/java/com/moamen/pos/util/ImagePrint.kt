package com.moamen.pos.util

import android.graphics.Bitmap
import com.moamen.pos.data.model.Order
import java.io.ByteArrayOutputStream

/**
 * نقطة الطباعة بالصور الوحيدة: أي مستند (فاتورة، بون مطبخ، ملصق، إشعار، تقرير) بيتحوّل لصورة وبعدين لأوامر Raster وإطار
 * الطباعة (تهيئة، درج النقدية، تغذية، قص). مفيش نص ESC/POS ولا كود صفحة، فالنتيجة واحدة على كل الطابعات (58 و80،
 * بلوتوث وشبكة وUSB، أي ماركة بتدعم GS v 0 أو ESC *).
 */
object ImagePrint {
    private const val FEED_LINES: Byte = 4
    private const val FRAME_OVERHEAD = 64

    private const val ESC: Byte = 0x1B
    private const val GS: Byte = 0x1D
    private const val CMD_INIT: Byte = 0x40 // ESC @
    private const val CMD_ALIGN: Byte = 0x61 // ESC a n
    private const val ALIGN_CENTER: Byte = 0x01
    private const val CMD_DRAWER: Byte = 0x70 // ESC p m t1 t2
    private const val DRAWER_PIN: Byte = 0x00
    private const val DRAWER_ON_TIME: Byte = 0x19
    private const val DRAWER_OFF_TIME: Byte = 0xFA.toByte()
    private const val CMD_FEED: Byte = 0x64 // ESC d n
    private const val CMD_CUT: Byte = 0x56 // GS V
    private const val CUT_PARTIAL_WITH_FEED: Byte = 0x42 // GS V B n
    private const val CUT_FEED_ZERO: Byte = 0x00

    private val INIT = byteArrayOf(ESC, CMD_INIT)
    private val CENTER = byteArrayOf(ESC, CMD_ALIGN, ALIGN_CENTER) // محاذاة وسط (الصورة بعرض الورق بالظبط)
    private val DRAWER_PULSE = byteArrayOf(ESC, CMD_DRAWER, DRAWER_PIN, DRAWER_ON_TIME, DRAWER_OFF_TIME)
    private val FEED = byteArrayOf(ESC, CMD_FEED, FEED_LINES)
    private val CUT = byteArrayOf(GS, CMD_CUT, CUT_PARTIAL_WITH_FEED, CUT_FEED_ZERO) // قص جزئي بعد التغذية

    /** خيارات إطار الطباعة: فتح الدرج قبل أول صورة، وعدد النسخ. */
    class Job(
        val openDrawer: Boolean = false,
        val copies: Int = 1,
    )

    /** درج النقدية بيتفتح لو مفعّل في الإعدادات وطلب البيع اتدفع نقداً. */
    fun shouldOpenDrawer(
        order: Order,
        settings: PrinterSettings,
    ): Boolean =
        settings.openCashDrawer &&
            (order.cashPaid > 0L || order.paymentMethod.contains("نقد", true) || order.paymentMethod.contains("CASH", true))

    /** يلف [raster] (بايتات الصورة) بإطار الطباعة، مرة لكل نسخة. */
    fun frame(
        raster: ByteArray,
        settings: PrinterSettings,
        job: Job = Job(),
    ): ByteArray {
        val out = ByteArrayOutputStream(raster.size * job.copies.coerceAtLeast(1) + FRAME_OVERHEAD)
        repeat(job.copies.coerceAtLeast(1)) {
            out.write(INIT)
            out.write(CENTER)
            if (job.openDrawer) out.write(DRAWER_PULSE)
            out.write(raster)
            out.write(FEED)
            if (settings.autoCutPaper) out.write(CUT)
        }
        return out.toByteArray()
    }

    /** بايتات Raster لصورة واحدة بإعدادات الطابعة (الوضع والغمق). */
    fun raster(
        bitmap: Bitmap,
        settings: PrinterSettings,
    ): ByteArray = RasterEncoder.toRasterBytes(bitmap, settings.rasterMode, settings.rasterThreshold)

    /** بايتات Raster لمستند كامل، صورة صورة (فالمستند الطويل ما بيحجزش ذاكرة كبيرة). */
    fun raster(
        document: PrintDocument,
        settings: PrinterSettings,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        DocumentBitmapRenderer.forEachChunk(document, settings) { bitmap -> out.write(raster(bitmap, settings)) }
        return out.toByteArray()
    }

    /** مستند → أوامر طباعة جاهزة للإرسال. */
    fun bytes(
        document: PrintDocument,
        settings: PrinterSettings,
        job: Job = Job(),
    ): ByteArray = frame(raster(document, settings), settings, job)

    /** صورة المعاينة على الشاشة، نفس اللي هتتطبع بالظبط. */
    fun preview(
        document: PrintDocument,
        settings: PrinterSettings,
    ): Bitmap = DocumentBitmapRenderer.render(document, settings)
}
