package com.moamen.pos.ui.screens.reports

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.withTranslation

internal object ReportBlocks {
    fun layoutText(
        text: String,
        width: Int,
        size: Float,
        bold: Boolean,
        align: Layout.Alignment,
        color: Int,
    ): StaticLayout {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                textSize = size
            }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()
    }

    private fun alignmentOf(align: ReportColumnAlign): Layout.Alignment =
        when (align) {
            ReportColumnAlign.START -> Layout.Alignment.ALIGN_NORMAL
            ReportColumnAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            ReportColumnAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        }

    fun build(
        table: ReportTable,
        meta: ReportExportMeta,
        contentWidth: Int,
        style: ReportPrintStyle,
        layoutMode: ReportThermalLayout,
    ): List<PrintBlock> {
        val builder = Builder(contentWidth, style, layoutMode)
        builder.header(table, meta)
        if (table.summary.isNotEmpty()) {
            builder.spacer()
            table.summary.forEach { builder.pair(it.label, it.value, bold = true) }
        }
        if (table.columns.isNotEmpty()) {
            builder.spacer()
            builder.table(table)
        } else if (table.summary.isEmpty() && table.chart == null) {
            builder.spacer()
            builder.centered(table.emptyMessage)
        }
        table.chart?.let { chart ->
            builder.spacer()
            builder.sectionTitle("بيانات الرسم البياني")
            builder.table(ReportExporter.chartTable(chart))
        }
        if (table.notes.isNotEmpty()) {
            builder.spacer()
            builder.notes(table.notes)
        }
        return builder.blocks
    }

    private class Builder(
        private val width: Int,
        private val s: ReportPrintStyle,
        private val mode: ReportThermalLayout,
    ) {
        val blocks = mutableListOf<PrintBlock>()

        private val gapPx: Int = s.gap.toInt().coerceAtLeast(2)
        private val padPx: Int = s.pad.toInt().coerceAtLeast(2)
        private val linePaint =
            Paint().apply {
                color = s.ink
                strokeWidth = s.line
                style = Paint.Style.STROKE
            }
        private val hairPaint =
            Paint().apply {
                color = s.muted
                strokeWidth = (s.line / 2f).coerceAtLeast(1f)
                style = Paint.Style.STROKE
            }
        private val fillPaint = Paint().apply { style = Paint.Style.FILL }

        private fun add(
            height: Int,
            kind: PrintBlock.Kind = PrintBlock.Kind.PLAIN,
            draw: (Canvas) -> Unit,
        ) {
            blocks.add(PrintBlock(height, kind, draw))
        }

        private fun drawAt(
            canvas: Canvas,
            layout: StaticLayout,
            x: Float,
            y: Float,
        ) {
            canvas.withTranslation(x, y) {
                layout.draw(this)
            }
        }

        fun spacer() {
            add(gapPx) { }
        }

        fun header(
            table: ReportTable,
            meta: ReportExportMeta,
        ) {
            val lines = mutableListOf<Triple<String, Float, Boolean>>()
            lines.add(Triple(meta.storeName, s.title, true))
            if (meta.branchName.isNotBlank()) lines.add(Triple(meta.branchName, s.sub, false))
            if (meta.taxNumber.isNotBlank()) lines.add(Triple("الرقم الضريبي: " + meta.taxNumber, s.small, false))
            lines.add(Triple(table.title, s.sub + 1f, true))
            lines.add(Triple(meta.periodText, s.small, false))
            meta.paramLines.forEach { lines.add(Triple(it, s.small, true)) }
            lines.add(Triple("تاريخ الإصدار: " + meta.generatedAt, s.small, false))
            val layouts =
                lines.map { (text, size, bold) ->
                    layoutText(text, width, size, bold, Layout.Alignment.ALIGN_CENTER, s.ink)
                }
            val ruleH = s.line.toInt().coerceAtLeast(1) + gapPx
            val total = layouts.sumOf { it.height } + gapPx * layouts.size + ruleH
            add(total) { canvas ->
                var y = 0f
                layouts.forEach { layout ->
                    drawAt(canvas, layout, 0f, y)
                    y += layout.height + gapPx
                }
                canvas.drawLine(0f, y, width.toFloat(), y, linePaint)
            }
        }

        fun sectionTitle(text: String) {
            val layout = layoutText(text, width, s.sub, true, Layout.Alignment.ALIGN_NORMAL, s.ink)
            add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
        }

        fun centered(text: String) {
            val layout = layoutText(text, width, s.body, false, Layout.Alignment.ALIGN_CENTER, s.muted)
            add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
        }

        /** سطر اسم/قيمة: الاسم يمين الصفحة والقيمة يسارها. */
        fun pair(
            label: String,
            value: String,
            bold: Boolean,
        ) {
            val valueW = (width * 0.38f).toInt()
            val labelW = width - valueW - gapPx
            val labelLayout = layoutText(label, labelW, s.body, bold, Layout.Alignment.ALIGN_NORMAL, s.ink)
            val valueLayout = layoutText(value, valueW, s.body, true, Layout.Alignment.ALIGN_OPPOSITE, s.ink)
            val h = maxOf(labelLayout.height, valueLayout.height) + padPx
            add(h) { canvas ->
                drawAt(canvas, labelLayout, (width - labelW).toFloat(), 0f)
                drawAt(canvas, valueLayout, 0f, 0f)
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), hairPaint)
            }
        }

        fun notes(notes: List<String>) {
            sectionTitle("ملاحظات")
            notes.forEach { note ->
                val layout = layoutText("- " + note, width, s.small, false, Layout.Alignment.ALIGN_NORMAL, s.ink)
                add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
            }
        }

        fun table(table: ReportTable) {
            if (table.columns.isEmpty()) return
            if (mode == ReportThermalLayout.TABLE) {
                tableHeader(table.columns)
                if (table.rows.isEmpty()) centered(table.emptyMessage)
                table.rows.forEach { tableRow(table.columns, it, header = false) }
                table.totals?.let { tableRow(table.columns, it.copy(isEmphasized = true), header = false) }
            } else {
                if (table.rows.isEmpty()) centered(table.emptyMessage)
                table.rows.forEach { stackedRow(table.columns, it) }
                table.totals?.let { stackedRow(table.columns, it.copy(isEmphasized = true)) }
            }
        }

        private fun columnWidths(columns: List<ReportColumn>): List<Int> {
            val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.1f)
            return columns.map { column -> (width * column.weight / totalWeight).toInt().coerceAtLeast(20) }
        }

        private fun tableHeader(columns: List<ReportColumn>) {
            tableRow(
                columns,
                ReportTableRow(cells = columns.map { it.title }, isEmphasized = true),
                header = true,
            )
        }

        private fun tableRow(
            columns: List<ReportColumn>,
            row: ReportTableRow,
            header: Boolean,
        ) {
            val widths = columnWidths(columns)
            val cellPad = (padPx / 2).coerceAtLeast(1)
            val layouts =
                columns.mapIndexed { index, column ->
                    layoutText(
                        row.cells
                            .getOrNull(index)
                            .orEmpty()
                            .ifEmpty { " " },
                        widths[index] - 2 * cellPad,
                        if (header) s.small else s.body,
                        row.isEmphasized,
                        alignmentOf(column.align),
                        s.ink,
                    )
                }
            val h = (layouts.maxOfOrNull { it.height } ?: 0) + padPx * 2
            val kind = if (header) PrintBlock.Kind.TABLE_HEADER else PrintBlock.Kind.TABLE_ROW
            add(h, kind) { canvas ->
                if (s.shade != null && (header || row.isEmphasized)) {
                    fillPaint.color = s.shade
                    canvas.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fillPaint)
                }
                var right = width
                layouts.forEachIndexed { index, layout ->
                    val x = (right - widths[index] + cellPad).toFloat()
                    drawAt(canvas, layout, x, padPx.toFloat())
                    right -= widths[index]
                }
                if (header || row.isEmphasized) {
                    canvas.drawLine(0f, 0f, width.toFloat(), 0f, linePaint)
                }
                val paint = if (header) linePaint else hairPaint
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), paint)
            }
        }

        /** بطاقة لكل صف: أول خلية عنوانًا ثم «اسم العمود: القيمة» للباقي (الخلايا الفارغة تُهمل). */
        private fun stackedRow(
            columns: List<ReportColumn>,
            row: ReportTableRow,
        ) {
            val titleLayout =
                layoutText(
                    row.cells
                        .getOrNull(0)
                        .orEmpty()
                        .ifEmpty { " " },
                    width,
                    s.body,
                    true,
                    Layout.Alignment.ALIGN_NORMAL,
                    s.ink,
                )
            val valueW = (width * 0.40f).toInt()
            val labelW = width - valueW - gapPx
            val pairs =
                (1 until columns.size).mapNotNull { index ->
                    val value = row.cells.getOrNull(index).orEmpty()
                    if (value.isBlank()) null else Pair(columns[index].title, value)
                }
            val pairLayouts =
                pairs.map { (label, value) ->
                    Pair(
                        layoutText(label, labelW, s.small, false, Layout.Alignment.ALIGN_NORMAL, s.muted),
                        layoutText(value, valueW, s.small + 1f, true, Layout.Alignment.ALIGN_OPPOSITE, s.ink),
                    )
                }
            val h = titleLayout.height + pairLayouts.sumOf { maxOf(it.first.height, it.second.height) } + padPx * 2
            add(h, PrintBlock.Kind.PLAIN) { canvas ->
                if (s.shade != null && row.isEmphasized) {
                    fillPaint.color = s.shade
                    canvas.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fillPaint)
                }
                var y = padPx.toFloat() / 2f
                drawAt(canvas, titleLayout, 0f, y)
                y += titleLayout.height
                pairLayouts.forEach { (labelLayout, valueLayout) ->
                    drawAt(canvas, labelLayout, (width - labelW).toFloat(), y)
                    drawAt(canvas, valueLayout, 0f, y)
                    y += maxOf(labelLayout.height, valueLayout.height)
                }
                val paint = if (row.isEmphasized) linePaint else hairPaint
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), paint)
            }
        }
    }
}
