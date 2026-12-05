package com.moamen.pos.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Date
import java.util.Locale

/**
 * يرسم فاتورة العميل كصورة Bitmap بتصميم "الجدول المتصل":
 *  - ترويسة (الشعار + اسم المحل + العنوان الفرعي + الجملة الترحيبية).
 *  - جدول "بيانات الفاتورة" (رقم الفاتورة، التاريخ، العميل/الطاولة، الهاتف، العنوان، الدفع، المستخدم).
 *  - جدول الأصناف (الصنف | الكمية | السعر | القيمة) بخطوط وأعمدة متصلة وصفوف متبادلة التظليل.
 *  - جدول "الإجماليات والحسابات" (الخصم، الضريبة، التوصيل، الإجمالي) + جملة الشكر.
 *
 * كل صف اختياري (الخصم، الضريبة، الهاتف، العنوان، طريقة الدفع...) بيظهر فقط لو مفعّل في الإعدادات.
 *
 * نفس الصورة بتتعرض في المعاينة وبتتطبع على الطابعة (Raster) فالشكل متطابق، وكمان مش محتاجين
 * ArabicEscPosHelper (تشكيل/عكس الحروف) لأن Android بيشكّل العربي لوحده.
 *
 * عرض الصورة: ورق 58mm = 384 نقطة، وورق 80mm من إعداد الطابعة (rasterWidthDots): 576 افتراضي أو 512.
 * طريقة الإرسال (rasterMode): GSV0 الأشهر والمدعوم في أغلب الطابعات، أو ESC_STAR للطابعات القديمة.
 *
 * الألوان: الكحلي والخطوط الداكنة بتتطبع أسود، والتظليل الفاتح بيتطبع أبيض (حد الغمق 80-220).
 */
object ReceiptBitmapRenderer {
    private const val WHITE = Color.WHITE

    /** كحلي التصميم: لون الترويسات والنصوص (سطوعه ~54 فيتطبع أسود). */
    private val NAVY = Color.rgb(31, 58, 95)

    /** لون الخطوط الداخلية الرفيعة (سطوعه ~83 فتظهر في الطباعة حتى مع درجة "فاتح"). */
    private val HAIRLINE = Color.rgb(70, 85, 110)

    /** تظليل الصفوف المتبادلة (فاتح جداً فيتطبع أبيض). */
    private val STRIPE = Color.rgb(233, 238, 245)

    /** تظليل صف الإجمالي. */
    private val HILITE = Color.rgb(220, 228, 239)

    /** عرض الصورة بالنقاط: 384 لورق 58mm، ولورق 80mm من الإعدادات مقصوص لأقرب مضاعف 8 (شرط ESC/POS Raster). */
    fun widthPx(settings: PrinterSettings): Int =
        if (settings.paperWidth == 58) {
            384
        } else {
            (settings.rasterWidthDots.coerceIn(384, 832) / 8) * 8
        }

    private val moneyFmt = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))

    private fun money(qirsh: Long): String = moneyFmt.format(Money.toPounds(qirsh))

    private fun plain(qirsh: Long): String = String.format(Locale.US, "%.2f", Money.toPounds(qirsh))

    private fun qty(milli: Long): String = String.format(Locale.US, "%.2f", Qty.toDouble(milli))

    private fun loadLogo(path: String): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val file = File(path)
            if (file.exists() && file.isFile && file.length() > 0) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                null
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    fun render(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        cashierName: String,
    ): Bitmap {
        val width = widthPx(settings)
        val logoBmp: Bitmap? =
            if (settings.showLogo && settings.logoUri.isNotBlank()) {
                loadLogo(settings.logoUri)
            } else {
                null
            }
        try {
            // المرور الأول لحساب الطول فقط (الرسم خارج حدود الصورة بيتجاهل)، والتاني للرسم الفعلي.
            val scratch = createBitmap(1, 1)
            val height = draw(Canvas(scratch), width, order, items, settings, cashierName, logoBmp)
            scratch.recycle()
            val bmp = createBitmap(width, height)
            val canvas = Canvas(bmp)
            canvas.drawColor(WHITE)
            draw(canvas, width, order, items, settings, cashierName, logoBmp)
            return bmp
        } finally {
            logoBmp?.recycle()
        }
    }

    // ------------------------------------------------------------------------------------
    // الرسم. بيرجع الطول الكلي المستخدم بالبكسل.
    // ------------------------------------------------------------------------------------
    // الرسم عملية واحدة مترابطة على Canvas وتستخدم أدوات تخطيط محلية.
    @Suppress(
        "LongParameterList",
        "LongMethod",
        "CyclomaticComplexMethod",
        "NestedBlockDepth",
    )
    private fun draw(
        canvas: Canvas,
        width: Int,
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings, // واجهة الرسم تقبل الرمز لكن هذا التصميم لا يعرضه داخل الصفوف
        cashierName: String,
        logoBmp: Bitmap? = null,
    ): Int {
        val scale = width / 384f
        val margin = 6f * scale
        val pad = 8f * scale // مسافة داخلية في الخلايا
        val gap = 6f * scale // مسافة بين الأقسام
        val borderW = (1.8f * scale).coerceAtLeast(2f) // سمك الإطار الخارجي
        val hairW = (1f * scale).coerceAtLeast(1f) // سمك الخطوط الداخلية
        val radius = 10f * scale
        val headH = 30f * scale // ارتفاع شريط عنوان الجدول
        val minRowH = 30f * scale
        val bodySize = 15f * scale
        val smallSize = 12f * scale

        val left = margin
        val right = width - margin
        val inner = right - left

        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = borderW
                color = NAVY
            }
        val hairPaint =
            Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = hairW
                color = HAIRLINE
            }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        var y = margin

        // ---------- أدوات مساعدة ----------

        /** نص بخط عريض، بعرض [w]، يلتف على أسطر لو طويل. الاتجاه RTL دائماً. */
        fun layout(
            s: String,
            w: Float,
            size: Float,
            align: Layout.Alignment,
            color: Int = NAVY,
        ): StaticLayout {
            val p =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = size
                }
            return StaticLayout.Builder
                .obtain(s, 0, s.length, p, w.toInt().coerceAtLeast(10))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1f)
                .setIncludePad(false)
                .build()
        }

        /** نفس layout لكن بيصغّر الخط (لحد [minSize]) لحد ما النص يكفي في سطر واحد. */
        fun fitted(
            s: String,
            w: Float,
            size: Float,
            minSize: Float,
            align: Layout.Alignment,
            color: Int = NAVY,
        ): StaticLayout {
            var current = size
            var l = layout(s, w, current, align, color)
            while (current > minSize && l.lineCount > 1) {
                current -= 1f
                l = layout(s, w, current, align, color)
            }
            return l
        }

        fun drawLayout(
            l: StaticLayout,
            x: Float,
            top: Float,
        ) {
            canvas.withTranslation(x, top) { l.draw(canvas) }
        }

        fun roundBorder(
            l: Float,
            t: Float,
            r: Float,
            b: Float,
        ) {
            canvas.drawRoundRect(RectF(l, t, r, b), radius, radius, borderPaint)
        }

        /** ينفّذ الرسم داخل حدود مستطيل بزوايا دائرية (عشان التظليل ما يخرجش عن الإطار). */
        fun clipped(
            l: Float,
            t: Float,
            r: Float,
            b: Float,
            block: () -> Unit,
        ) {
            val path = Path().apply { addRoundRect(RectF(l, t, r, b), radius, radius, Path.Direction.CW) }
            canvas.withSave {
                clipPath(path)
                block()
            }
        }

        fun fillRect(
            l: Float,
            t: Float,
            r: Float,
            b: Float,
            color: Int,
        ) {
            fillPaint.color = color
            canvas.drawRect(l, t, r, b, fillPaint)
        }

        fun hLine(
            x1: Float,
            x2: Float,
            yy: Float,
        ) = canvas.drawLine(x1, yy, x2, yy, hairPaint)

        fun vLine(
            xx: Float,
            y1: Float,
            y2: Float,
        ) = canvas.drawLine(xx, y1, xx, y2, hairPaint)

        /** شريط عنوان داكن بنص أبيض على اليمين (ونص اختياري على الشمال). */
        fun headerBar(
            l: Float,
            t: Float,
            r: Float,
            title: String,
            leftText: String? = null,
        ) {
            fillRect(l, t, r, t + headH, NAVY)
            val titleW = if (leftText == null) (r - l) - 2 * pad else (r - l) * 0.42f
            val tl = fitted(title, titleW, 17f * scale, 11f * scale, Layout.Alignment.ALIGN_NORMAL, WHITE)
            drawLayout(tl, r - pad - titleW, t + (headH - tl.height) / 2f)
            if (leftText != null) {
                val lw = (r - l) * 0.52f - pad
                val ll = fitted(leftText, lw, 16f * scale, 10f * scale, Layout.Alignment.ALIGN_OPPOSITE, WHITE)
                drawLayout(ll, l + pad, t + (headH - ll.height) / 2f)
            }
        }

        /** أيقونة قبعة الشيف (رسم بسيط أحادي اللون يطبع كويس على الطابعة الحرارية). */
        fun drawChefHat(
            cx: Float,
            top: Float,
            size: Float,
        ) {
            fillPaint.color = NAVY
            canvas.drawCircle(cx, top + 0.34f * size, 0.34f * size, fillPaint)
            canvas.drawCircle(cx - 0.30f * size, top + 0.50f * size, 0.24f * size, fillPaint)
            canvas.drawCircle(cx + 0.30f * size, top + 0.50f * size, 0.24f * size, fillPaint)
            canvas.drawRect(cx - 0.38f * size, top + 0.50f * size, cx + 0.38f * size, top + 0.72f * size, fillPaint)
            canvas.drawRoundRect(
                RectF(cx - 0.36f * size, top + 0.78f * size, cx + 0.36f * size, top + size),
                0.06f * size,
                0.06f * size,
                fillPaint,
            )
        }

        // ---------- 1) الترويسة ----------
        if (settings.showLogo) {
            if (logoBmp != null && !logoBmp.isRecycled) {
                val maxW = inner * 0.45f
                val maxH = 80f * scale
                val bmpW = logoBmp.width.toFloat()
                val bmpH = logoBmp.height.toFloat()
                if (bmpW > 0 && bmpH > 0) {
                    val ratio = minOf(maxW / bmpW, maxH / bmpH, 1.0f)
                    val drawW = bmpW * ratio
                    val drawH = bmpH * ratio
                    val drawLeft = (width - drawW) / 2f
                    val srcRect = Rect(0, 0, logoBmp.width, logoBmp.height)
                    val dstRect = RectF(drawLeft, y, drawLeft + drawW, y + drawH)
                    val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(logoBmp, srcRect, dstRect, bmpPaint)
                    y += drawH + gap
                }
            } else {
                when (settings.logoPreset) {
                    "BURGER", "COFFEE" -> {
                        val icon = if (settings.logoPreset == "BURGER") "🍔" else "☕"
                        val l = layout(icon, inner, 34f * scale, Layout.Alignment.ALIGN_CENTER)
                        drawLayout(l, left, y)
                        y += l.height + gap
                    }

                    else -> {
                        val hatSize = 52f * scale
                        drawChefHat(width / 2f, y, hatSize)
                        y += hatSize + gap
                    }
                }
            }
        }

        val nameL =
            fitted(
                settings.storeName.ifBlank { "الفاتورة" },
                inner,
                36f * scale,
                16f * scale,
                Layout.Alignment.ALIGN_CENTER,
            )
        drawLayout(nameL, left, y)
        y += nameL.height + gap * 0.5f

        if (settings.storeSubtitle.isNotBlank()) {
            val l = fitted(settings.storeSubtitle, inner, 20f * scale, 11f * scale, Layout.Alignment.ALIGN_CENTER)
            drawLayout(l, left, y)
            y += l.height + gap * 0.5f
        }

        if (settings.welcomeMessage.isNotBlank()) {
            // جملة ترحيبية بين خطين جانبيين (لو دخلت في سطر واحد)
            val tagW = inner * 0.70f
            val l = fitted(settings.welcomeMessage, tagW, 14f * scale, 10f * scale, Layout.Alignment.ALIGN_CENTER)
            drawLayout(l, (width - tagW) / 2f, y)
            if (l.lineCount == 1) {
                val textHalf = l.getLineWidth(0) / 2f
                val lineY = y + l.height / 2f
                val outer = inner * 0.04f
                val a1 = left + outer
                val b1 = width / 2f - textHalf - pad
                if (b1 > a1) {
                    hLine(a1, b1, lineY)
                    hLine(width - b1, width - a1, lineY)
                }
            }
            y += l.height
        }
        y += gap * 1.5f

        // ---------- 2) جدول بيانات الفاتورة ----------
        run {
            val dateStr = AppDateFormatter("dd/MM/yyyy", Locale.US).format(Date(order.createdAt))
            val cal =
                java.util.Calendar
                    .getInstance()
                    .apply { timeInMillis = order.createdAt }
            val ampm = if (cal.get(java.util.Calendar.AM_PM) == java.util.Calendar.AM) "ص" else "م"
            val timeStr = AppDateFormatter("hh:mm:ss", Locale.US).format(Date(order.createdAt)) + " " + ampm

            val info =
                buildList {
                    add("التاريخ والوقت" to "$dateStr  -  $timeStr")
                    settings.tableNumberFor(order)?.let { add(settings.tableLabel to it) }
                    add("العميل / الطاولة" to order.customerName.ifBlank { "عميل نقدي" })
                    if (settings.receiptShowCustomerInfo && order.customerPhone.isNotBlank()) {
                        add("رقم الهاتف" to order.customerPhone)
                    }
                    if (settings.receiptShowCustomerInfo && order.customerAddress.isNotBlank()) {
                        add("العنوان" to order.customerAddress)
                    }
                    if (settings.receiptShowPaymentMethod) {
                        add("طريقة الدفع" to PrinterConfigManager.getPaymentName(order.paymentMethod))
                    }
                    if (cashierName.isNotBlank()) add("المستخدم" to cashierName)
                }
            val labelW = inner * 0.30f
            val valueW = inner - labelW - 3 * pad
            val rowLayouts =
                info.map { (label, value) ->
                    val ll = fitted("$label:", labelW, bodySize, 10f * scale, Layout.Alignment.ALIGN_NORMAL)
                    val vl = fitted(value, valueW, bodySize, 11f * scale, Layout.Alignment.ALIGN_NORMAL)
                    ll to vl
                }
            val rowHeights = rowLayouts.map { (ll, vl) -> maxOf(minRowH, maxOf(ll.height, vl.height) + pad * 1.2f) }

            val top = y
            val bottom = top + headH + rowHeights.sum()

            clipped(left, top, right, bottom) {
                var ry = top + headH
                headerBar(left, top, right, "بيانات الفاتورة", "رقم الفاتورة: ${order.orderNumber}")
                rowLayouts.forEachIndexed { i, (ll, vl) ->
                    val h = rowHeights[i]
                    drawLayout(ll, right - pad - labelW, ry + (h - ll.height) / 2f)
                    drawLayout(vl, left + pad, ry + (h - vl.height) / 2f)
                    ry += h
                    if (i < rowLayouts.lastIndex) hLine(left, right, ry)
                }
            }
            roundBorder(left, top, right, bottom)
            y = bottom + gap * 1.5f
        }

        // ---------- 3) جدول الأصناف ----------
        run {
            // من اليمين: الصنف | الكمية | السعر | القيمة
            val wQty = inner * 0.15f
            val wPrice = inner * 0.20f
            val wTotal = inner * 0.22f
            val wName = inner - wQty - wPrice - wTotal
            val xName = right - wName
            val xQty = xName - wQty
            val xPrice = xQty - wPrice
            val xTotal = left

            class Row(
                val title: StaticLayout,
                val extras: List<StaticLayout>,
                val qty: StaticLayout,
                val price: StaticLayout,
                val total: StaticLayout,
                val height: Float,
            )

            val nameW = wName - 2 * pad
            val rows =
                items.map { item ->
                    val lineTotal = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
                    val titleL =
                        layout(
                            ReceiptLayout.itemTitle(item.productName, item.variantName),
                            nameW,
                            bodySize,
                            Layout.Alignment.ALIGN_NORMAL,
                        )
                    val extraTexts =
                        buildList {
                            if (settings.receiptShowAddons && item.addonNames.isNotEmpty()) {
                                add("+ " + item.addonNames.joinToString("، "))
                            }
                            if (settings.receiptShowItemDiscount && item.discountAmount > 0L) {
                                add("خصم: -${plain(item.discountAmount)}")
                            }
                            if (settings.receiptShowItemNotes && item.itemNote.isNotBlank()) {
                                add("ملاحظة: ${item.itemNote}")
                            }
                        }
                    val extraLayouts = extraTexts.map { layout(it, nameW, smallSize, Layout.Alignment.ALIGN_NORMAL) }
                    val contentH = titleL.height + extraLayouts.sumOf { it.height + (1f * scale).toInt() }
                    val numW = { w: Float -> w - 2 * pad }
                    Row(
                        title = titleL,
                        extras = extraLayouts,
                        qty = fitted(qty(item.quantity), numW(wQty), bodySize, 10f * scale, Layout.Alignment.ALIGN_CENTER),
                        price = fitted(plain(item.unitPrice), numW(wPrice), bodySize, 10f * scale, Layout.Alignment.ALIGN_CENTER),
                        total = fitted(plain(lineTotal), numW(wTotal), bodySize, 10f * scale, Layout.Alignment.ALIGN_CENTER),
                        height = maxOf(minRowH, contentH + pad * 1.2f),
                    )
                }

            val top = y
            val bottom = top + headH + rows.sumOf { it.height.toDouble() }.toFloat()

            clipped(left, top, right, bottom) {
                // رأس الجدول
                fillRect(left, top, right, top + headH, NAVY)

                fun headCell(
                    s: String,
                    l: Float,
                    w: Float,
                    align: Layout.Alignment,
                ) {
                    val hl = fitted(s, w - 2 * pad, bodySize, 10f * scale, align, WHITE)
                    drawLayout(hl, l + pad, top + (headH - hl.height) / 2f)
                }
                headCell("الصنف", xName, wName, Layout.Alignment.ALIGN_NORMAL)
                headCell("الكمية", xQty, wQty, Layout.Alignment.ALIGN_CENTER)
                headCell("السعر", xPrice, wPrice, Layout.Alignment.ALIGN_CENTER)
                headCell("القيمة", xTotal, xPrice - xTotal, Layout.Alignment.ALIGN_CENTER)

                // الصفوف: تظليل متبادل + خطوط أفقية
                var ry = top + headH
                rows.forEachIndexed { i, row ->
                    if (i % 2 == 1) fillRect(left, ry, right, ry + row.height, STRIPE)
                    var ty = ry + (row.height - (row.title.height + row.extras.sumOf { it.height + (1f * scale).toInt() })) / 2f
                    drawLayout(row.title, xName + pad, ty)
                    ty += row.title.height
                    row.extras.forEach { e ->
                        ty += 1f * scale
                        drawLayout(e, xName + pad, ty)
                        ty += e.height
                    }
                    drawLayout(row.qty, xQty + pad, ry + (row.height - row.qty.height) / 2f)
                    drawLayout(row.price, xPrice + pad, ry + (row.height - row.price.height) / 2f)
                    drawLayout(row.total, xTotal + pad, ry + (row.height - row.total.height) / 2f)
                    ry += row.height
                    if (i < rows.lastIndex) hLine(left, right, ry)
                }
                // الأعمدة (خطوط رأسية متصلة من أول صف لآخر الجدول)
                val bodyTop = top + headH
                vLine(xName, bodyTop, bottom)
                vLine(xQty, bodyTop, bottom)
                vLine(xPrice, bodyTop, bottom)
            }
            roundBorder(left, top, right, bottom)
            y = bottom + gap * 1.5f
        }

        // ---------- 4) الإجماليات والحسابات + جملة الشكر ----------
        run {
            class TotalRow(
                val label: String,
                val value: String,
                val highlight: Boolean = false,
            )

            val totals =
                buildList {
                    if (settings.showDiscountRow) add(TotalRow("الخصم:", money(order.discountAmount)))
                    if (settings.showTaxRow) receiptTaxLines(order, items, "الضريبة:").forEach { add(TotalRow(it.label, money(it.amount))) }
                    if (order.deliveryFee > 0L) add(TotalRow("التوصيل:", money(order.deliveryFee)))
                    add(TotalRow("الإجمالي:", money(order.totalAmount), highlight = true))
                }

            val hasThanks = settings.footerMessage.isNotBlank()
            val boxW = if (hasThanks) inner * 0.60f else inner
            val boxL = right - boxW
            val rowH = 30f * scale
            val hiH = 38f * scale

            val top = y
            val heights = totals.map { if (it.highlight) hiH else rowH }
            val bottom = top + headH + heights.sum()

            clipped(boxL, top, right, bottom) {
                headerBar(boxL, top, right, "الإجماليات والحسابات")
                var ry = top + headH
                totals.forEachIndexed { i, t ->
                    val h = heights[i]
                    if (t.highlight) {
                        fillRect(boxL, ry, right, ry + h, HILITE)
                        canvas.drawLine(boxL, ry, right, ry, borderPaint)
                        canvas.drawLine(boxL, ry + h, right, ry + h, borderPaint)
                    }
                    val size = if (t.highlight) 18f * scale else bodySize
                    val labelW = boxW * 0.42f
                    val ll = fitted(t.label, labelW - pad, size, 10f * scale, Layout.Alignment.ALIGN_NORMAL)
                    drawLayout(ll, right - pad - (labelW - pad), ry + (h - ll.height) / 2f)
                    val valueW = boxW - labelW - 2 * pad
                    val vl = fitted(t.value, valueW, size, 10f * scale, Layout.Alignment.ALIGN_OPPOSITE)
                    drawLayout(vl, boxL + pad, ry + (h - vl.height) / 2f)
                    ry += h
                    if (i < totals.lastIndex && !t.highlight && !totals[i + 1].highlight) hLine(boxL, right, ry)
                }
            }
            roundBorder(boxL, top, right, bottom)

            if (hasThanks) {
                val thanksR = boxL - gap * 1.5f
                val thanksW = thanksR - left
                if (thanksW > 40f * scale) {
                    val tl = layout(settings.footerMessage, thanksW - 2 * pad, 16f * scale, Layout.Alignment.ALIGN_CENTER)
                    drawLayout(tl, left + pad, top + (bottom - top - tl.height) / 2f)
                    vLine(thanksR + gap * 0.75f, top + headH * 0.25f, bottom - headH * 0.25f)
                }
            }
            y = bottom + gap
        }

        // ---------- 5) الفوتر (ملاحظة + بيانات المحل) ----------
        val bottomLines =
            buildList {
                if (settings.footerNote.isNotBlank()) add(settings.footerNote)
                if (settings.address.isNotBlank()) add(settings.address)
                if (settings.phone.isNotBlank()) add("هاتف: ${settings.phone}")
                if (settings.taxNumber.isNotBlank()) add("الرقم الضريبي: ${settings.taxNumber}")
            }
        if (bottomLines.isNotEmpty()) {
            y += gap * 0.5f
            hLine(left + inner * 0.1f, right - inner * 0.1f, y)
            y += gap
            val l = layout(bottomLines.joinToString("\n"), inner, 12.5f * scale, Layout.Alignment.ALIGN_CENTER)
            drawLayout(l, left, y)
            y += l.height
        }
        val barcodeArea = ReceiptBarcode.Area(left, y, inner, scale, gap)
        return (y + ReceiptBarcode.draw(settings.receiptShowBarcode, canvas, order.orderNumber, barcodeArea) + margin * 2).toInt()
    }

    /** أوامر الطباعة الكاملة للفاتورة المرسومة: تهيئة + درج النقدية + الصورة + تغذية + قص. */
    fun buildPrintBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        cashierName: String,
    ): ByteArray {
        val bmp = render(order, items, settings, cashierName)
        val raster =
            try {
                RasterEncoder.toRasterBytes(bmp, settings.rasterMode, settings.rasterThreshold)
            } finally {
                bmp.recycle()
            }
        val out = ByteArrayOutputStream()
        for (copy in 1..settings.copiesCount.coerceAtLeast(1)) {
            out.write(byteArrayOf(0x1B, 0x40)) // ESC @
            out.write(byteArrayOf(0x1B, 0x61, 0x01)) // وسط
            if (settings.openCashDrawer &&
                (order.cashPaid > 0L || order.paymentMethod.contains("نقد", true) || order.paymentMethod.contains("CASH", true))
            ) {
                out.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()))
            }
            out.write(raster)
            out.write(byteArrayOf(0x1B, 0x64, 0x04)) // تغذية 4 أسطر
            if (settings.autoCutPaper) out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        }
        return out.toByteArray()
    }
}
