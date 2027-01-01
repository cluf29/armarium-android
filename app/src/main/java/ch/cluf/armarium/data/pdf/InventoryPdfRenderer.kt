package ch.cluf.armarium.data.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import ch.cluf.armarium.core.CurrencyAmount
import ch.cluf.armarium.core.FlowBlock
import ch.cluf.armarium.core.InventoryPdfLayout
import ch.cluf.armarium.core.InventoryPdfMetrics
import ch.cluf.armarium.core.InventoryReport
import ch.cluf.armarium.core.InventoryRow
import ch.cluf.armarium.core.InventoryTableItem
import ch.cluf.armarium.ui.format.Formatters
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Renders an [InventoryReport] as a branded A4 PDF using only the platform
 * [PdfDocument] and [Canvas] (no third-party dependency, no network).
 *
 * Pages are planned by [InventoryPdfLayout] before drawing so "Page X / Y" is
 * exact; all coordinates come from [InventoryPdfMetrics].
 */
object InventoryPdfRenderer {
    private const val BRAND = "Armarium"

    // Armarium palette (deep teal and sand, readable in grayscale too).
    private val TEAL = Color.rgb(31, 79, 95)
    private val SAND = Color.rgb(190, 160, 111)
    private val SAND_TINT = Color.rgb(237, 224, 204)
    private val CREAM_BG = Color.rgb(250, 246, 238)
    private val INK = Color.rgb(25, 28, 29)
    private val MUTED = Color.rgb(63, 72, 75)
    private val RULE = Color.rgb(200, 192, 176)
    private val CARD_BORDER = Color.rgb(221, 209, 189)
    private val LIGHT_TEXT = Color.rgb(250, 248, 243)
    private val HEADER_MUTED = Color.rgb(219, 228, 230)

    fun write(
        report: InventoryReport,
        labels: InventoryPdfLabels,
        locale: Locale,
        output: File,
    ) {
        val plannedPages = if (report.isEmpty) emptyList() else InventoryPdfLayout.paginate(report)
        val pages = plannedPages.ifEmpty { listOf(emptyList()) }
        val painter = Painter(report, labels, locale)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, blocks ->
                val pageInfo = PdfDocument.PageInfo.Builder(
                    InventoryPdfMetrics.PAGE_WIDTH.toInt(),
                    InventoryPdfMetrics.PAGE_HEIGHT.toInt(),
                    index + 1,
                ).create()
                val page = document.startPage(pageInfo)
                painter.drawPage(page.canvas, index, pages.size, blocks)
                document.finishPage(page)
            }
            output.parentFile?.let { parent -> if (!parent.exists()) parent.mkdirs() }
            FileOutputStream(output).use { out -> document.writeTo(out) }
        } finally {
            document.close()
        }
    }

    private class Painter(
        private val report: InventoryReport,
        private val labels: InventoryPdfLabels,
        private val locale: Locale,
    ) {
        private val dateText = Formatters.formatLocalDate(report.generatedOn, locale)

        private val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        private val sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        private val sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        private val sansMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        fun drawPage(
            canvas: Canvas,
            pageIndex: Int,
            pageCount: Int,
            blocks: List<FlowBlock<InventoryTableItem>>,
        ) {
            if (pageIndex == 0) {
                drawBrandHeader(canvas)
                drawSummaryCards(canvas)
                if (report.isEmpty) {
                    drawEmptyState(canvas)
                } else {
                    drawTableHeader(canvas, InventoryPdfMetrics.FIRST_TABLE_HEADER_TOP)
                    drawBlocks(canvas, blocks, InventoryPdfMetrics.FIRST_TABLE_TOP)
                }
            } else {
                drawContinuationHeader(canvas)
                drawTableHeader(canvas, InventoryPdfMetrics.NEXT_TABLE_HEADER_TOP)
                drawBlocks(canvas, blocks, InventoryPdfMetrics.NEXT_TABLE_TOP)
            }
            drawFooter(canvas, pageIndex, pageCount)
        }

        private fun drawBrandHeader(canvas: Canvas) {
            val m = InventoryPdfMetrics
            val card = RectF(m.CONTENT_LEFT, m.HEADER_TOP, m.CONTENT_RIGHT, m.HEADER_BOTTOM)
            canvas.drawRoundRect(card, 10f, 10f, fill(TEAL))

            val titlePaint = textPaint(31f, LIGHT_TEXT, serifBold).apply { letterSpacing = 0.01f }
            canvas.drawText(BRAND, m.CONTENT_LEFT + m.HEADER_PADDING, m.HEADER_TITLE_BASELINE, titlePaint)

            val datePaint = textPaint(10f, HEADER_MUTED, sans, Paint.Align.RIGHT)
            canvas.drawText(
                dateText,
                m.CONTENT_RIGHT - m.HEADER_PADDING,
                m.HEADER_TITLE_BASELINE - 1f,
                datePaint,
            )

            val rulePaint = strokePaint(1.2f, SAND)
            canvas.drawLine(
                m.CONTENT_LEFT + m.HEADER_PADDING,
                m.HEADER_RULE_Y,
                m.CONTENT_RIGHT - m.HEADER_PADDING,
                m.HEADER_RULE_Y,
                rulePaint,
            )

            val subtitlePaint = textPaint(13f, LIGHT_TEXT, sansMedium).apply { letterSpacing = 0.03f }
            drawEllipsized(
                canvas,
                labels.documentTitle,
                m.CONTENT_LEFT + m.HEADER_PADDING,
                m.HEADER_SUBTITLE_BASELINE,
                subtitlePaint,
                m.CONTENT_WIDTH - 2f * m.HEADER_PADDING,
                Paint.Align.LEFT,
            )
        }

        private fun drawSummaryCards(canvas: Canvas) {
            val m = InventoryPdfMetrics
            val locationsValue = String.format(
                locale,
                labels.locationsValuePattern,
                report.wardrobeCount,
                report.zoneCount,
            )
            val cards = listOf(
                Triple(labels.owned, report.ownedQuantity.toString(), m.CARD_OWNED_WIDTH),
                Triple(labels.locations, locationsValue, m.CARD_LOCATIONS_WIDTH),
                Triple(labels.purchaseValue, formatAmounts(report.purchaseTotals), m.CARD_PURCHASE_WIDTH),
                Triple(labels.askingValue, formatAmounts(report.askingTotals), m.CARD_ASKING_WIDTH),
            )
            val top = m.CARDS_TOP
            val bottom = top + m.CARD_HEIGHT
            var x = m.CONTENT_LEFT
            for ((label, value, width) in cards) {
                val rect = RectF(x, top, x + width, bottom)
                canvas.drawRoundRect(rect, m.CARD_RADIUS, m.CARD_RADIUS, fill(CREAM_BG))
                canvas.drawRoundRect(rect, m.CARD_RADIUS, m.CARD_RADIUS, strokePaint(0.6f, CARD_BORDER))
                canvas.drawRoundRect(
                    RectF(x + 10f, top + 9f, x + 22f, top + 10.6f),
                    0.8f,
                    0.8f,
                    fill(SAND),
                )
                val maxWidth = width - 20f
                val labelPaint = textPaint(6.6f, MUTED, sansBold).apply { letterSpacing = 0.06f }
                drawEllipsized(
                    canvas,
                    label.uppercase(locale),
                    x + 10f,
                    top + 26f,
                    labelPaint,
                    maxWidth,
                    Paint.Align.LEFT,
                )
                val valuePaint = textPaint(18f, TEAL, sansBold)
                drawFittedText(
                    canvas,
                    value,
                    x + 10f,
                    top + 49f,
                    valuePaint,
                    maxWidth,
                    minSize = 7.5f,
                    align = Paint.Align.LEFT,
                )
                x += width + m.CARD_GAP
            }
        }

        private fun drawContinuationHeader(canvas: Canvas) {
            val m = InventoryPdfMetrics
            val brandPaint = textPaint(14f, TEAL, serifBold)
            canvas.drawText(BRAND, m.CONTENT_LEFT, m.NEXT_HEADER_BASELINE, brandPaint)
            val brandWidth = brandPaint.measureText(BRAND)
            val titleX = m.CONTENT_LEFT + brandWidth + 10f
            val titlePaint = textPaint(8.5f, MUTED, sansMedium).apply { letterSpacing = 0.04f }
            drawEllipsized(
                canvas,
                labels.documentTitle.uppercase(locale),
                titleX,
                m.NEXT_HEADER_BASELINE - 1f,
                titlePaint,
                m.CONTENT_RIGHT - 90f - titleX,
                Paint.Align.LEFT,
            )
            val datePaint = textPaint(8.5f, MUTED, sans, Paint.Align.RIGHT)
            canvas.drawText(dateText, m.CONTENT_RIGHT, m.NEXT_HEADER_BASELINE, datePaint)
            canvas.drawLine(
                m.CONTENT_LEFT,
                m.NEXT_RULE_Y,
                m.CONTENT_RIGHT,
                m.NEXT_RULE_Y,
                strokePaint(0.8f, SAND),
            )
        }

        private fun drawTableHeader(canvas: Canvas, top: Float) {
            val m = InventoryPdfMetrics
            val rect = RectF(m.CONTENT_LEFT, top, m.CONTENT_RIGHT, top + m.TABLE_HEADER_HEIGHT)
            canvas.drawRoundRect(rect, 3f, 3f, fill(TEAL))
            val headerPaint = textPaint(7.4f, LIGHT_TEXT, sansBold).apply { letterSpacing = 0.07f }
            val baseline = top + 13f
            drawEllipsized(
                canvas,
                labels.colItem.uppercase(locale),
                m.COL_ITEM_X,
                baseline,
                headerPaint,
                m.COL_ITEM_WIDTH,
                Paint.Align.LEFT,
            )
            drawEllipsized(
                canvas,
                labels.colQty.uppercase(locale),
                m.COL_QTY_RIGHT,
                baseline,
                headerPaint,
                m.QTY_COLUMN_WIDTH,
                Paint.Align.RIGHT,
            )
            drawEllipsized(
                canvas,
                labels.colPurchase.uppercase(locale),
                m.COL_PURCHASE_RIGHT,
                baseline,
                headerPaint,
                m.PURCHASE_COLUMN_WIDTH,
                Paint.Align.RIGHT,
            )
            drawEllipsized(
                canvas,
                labels.colAsking.uppercase(locale),
                m.COL_ASKING_RIGHT,
                baseline,
                headerPaint,
                m.ASKING_COLUMN_WIDTH,
                Paint.Align.RIGHT,
            )
        }

        private fun drawBlocks(
            canvas: Canvas,
            blocks: List<FlowBlock<InventoryTableItem>>,
            startY: Float,
        ) {
            var y = startY
            for (block in blocks) {
                when (val item = block.value) {
                    is InventoryTableItem.WardrobeHeader -> drawGroupHeader(canvas, item.name, item.quantity, y)
                    is InventoryTableItem.UnplacedHeader -> drawGroupHeader(canvas, labels.unplaced, item.quantity, y)
                    is InventoryTableItem.ZoneHeader -> drawZoneHeader(canvas, item, y)
                    is InventoryTableItem.DataRow -> drawDataRow(canvas, item, y)
                    is InventoryTableItem.ZoneSubtotal -> drawZoneSubtotal(canvas, item, y)
                    is InventoryTableItem.Total -> drawTotal(canvas, item, y)
                }
                y += block.height
            }
        }

        private fun drawGroupHeader(
            canvas: Canvas,
            title: String,
            quantity: Int,
            y: Float,
        ) {
            val m = InventoryPdfMetrics
            val height = m.WARDROBE_HEADER_HEIGHT
            canvas.drawRect(m.CONTENT_LEFT, y, m.CONTENT_RIGHT, y + height, fill(SAND_TINT))
            canvas.drawRect(m.CONTENT_LEFT, y, m.CONTENT_LEFT + 2.5f, y + height, fill(TEAL))
            val baseline = y + 13.6f
            val namePaint = textPaint(9.8f, TEAL, sansBold)
            drawEllipsized(
                canvas,
                title,
                m.COL_ITEM_X,
                baseline,
                namePaint,
                m.COL_QTY_RIGHT - 26f - m.COL_ITEM_X,
                Paint.Align.LEFT,
            )
            val countPaint = textPaint(9f, TEAL, sansBold, Paint.Align.RIGHT)
            canvas.drawText(quantity.toString(), m.COL_QTY_RIGHT, baseline, countPaint)
        }

        private fun drawZoneHeader(canvas: Canvas, item: InventoryTableItem.ZoneHeader, y: Float) {
            val m = InventoryPdfMetrics
            val height = m.ZONE_HEADER_HEIGHT
            canvas.drawCircle(m.ZONE_DOT_X, y + height / 2f, 2.4f, fill(SAND))
            val namePaint = textPaint(9.5f, INK, sansBold)
            drawEllipsized(
                canvas,
                item.name,
                m.ZONE_NAME_X,
                y + 10.7f,
                namePaint,
                m.CONTENT_RIGHT - 8f - m.ZONE_NAME_X,
                Paint.Align.LEFT,
            )
        }

        private fun drawDataRow(canvas: Canvas, item: InventoryTableItem.DataRow, y: Float) {
            val m = InventoryPdfMetrics
            val height = m.DATA_ROW_HEIGHT
            if (item.zebra) {
                canvas.drawRect(m.CONTENT_LEFT, y, m.CONTENT_RIGHT, y + height, fill(CREAM_BG))
            }
            val row = item.row
            val baseline = y + 10.8f
            drawEllipsized(
                canvas,
                row.name,
                m.COL_ITEM_X,
                baseline,
                textPaint(9.4f, INK, sansBold),
                m.COL_ITEM_WIDTH,
                Paint.Align.LEFT,
            )
            drawEllipsized(
                canvas,
                rowDetails(row),
                m.COL_ITEM_X,
                y + 21.6f,
                textPaint(7.8f, MUTED, sans),
                m.COL_ITEM_WIDTH,
                Paint.Align.LEFT,
            )
            canvas.drawText(
                row.quantity.toString(),
                m.COL_QTY_RIGHT,
                baseline,
                textPaint(9f, INK, sans, Paint.Align.RIGHT),
            )
            Formatters.formatPriceGrouped(row.purchasePrice, row.purchaseCurrency)?.let { text ->
                drawEllipsized(
                    canvas,
                    text,
                    m.COL_PURCHASE_RIGHT,
                    baseline,
                    textPaint(9f, INK, sans, Paint.Align.RIGHT),
                    m.PURCHASE_COLUMN_WIDTH,
                    Paint.Align.RIGHT,
                )
            }
            Formatters.formatPriceGrouped(row.askingPrice, row.askingCurrency)?.let { text ->
                drawEllipsized(
                    canvas,
                    text,
                    m.COL_ASKING_RIGHT,
                    baseline,
                    textPaint(9f, INK, sans, Paint.Align.RIGHT),
                    m.ASKING_COLUMN_WIDTH,
                    Paint.Align.RIGHT,
                )
            }
        }

        private fun rowDetails(row: InventoryRow): String {
            val parts = ArrayList<String>()
            parts += labels.categoryNames[row.category] ?: row.category.wire
            row.brand?.takeIf { it.isNotBlank() }?.let { parts += it }
            row.size?.takeIf { it.isNotBlank() }?.let { size ->
                parts += String.format(locale, labels.sizePrefix, size)
            }
            parts += labels.conditionNames[row.condition] ?: row.condition.wire
            return parts.joinToString(" · ")
        }

        private fun drawZoneSubtotal(canvas: Canvas, item: InventoryTableItem.ZoneSubtotal, y: Float) {
            val m = InventoryPdfMetrics
            val height = m.SUBTOTAL_ROW_HEIGHT
            canvas.drawRect(m.CONTENT_LEFT, y, m.CONTENT_RIGHT, y + height, fill(CREAM_BG))
            canvas.drawLine(m.CONTENT_LEFT, y, m.CONTENT_RIGHT, y, strokePaint(0.4f, RULE))
            val baseline = y + 11.4f
            canvas.drawText(
                labels.subtotal,
                m.SUBTOTAL_LABEL_X,
                baseline,
                textPaint(8.2f, MUTED, sansMedium),
            )
            drawFittedText(
                canvas,
                formatAmounts(item.purchaseTotals),
                m.COL_PURCHASE_RIGHT,
                baseline,
                textPaint(8.4f, TEAL, sansBold, Paint.Align.RIGHT),
                m.PURCHASE_COLUMN_WIDTH,
                minSize = 6.8f,
                align = Paint.Align.RIGHT,
            )
            drawFittedText(
                canvas,
                formatAmounts(item.askingTotals),
                m.COL_ASKING_RIGHT,
                baseline,
                textPaint(8.4f, TEAL, sansBold, Paint.Align.RIGHT),
                m.ASKING_COLUMN_WIDTH,
                minSize = 6.8f,
                align = Paint.Align.RIGHT,
            )
        }

        private fun drawTotal(canvas: Canvas, item: InventoryTableItem.Total, y: Float) {
            val m = InventoryPdfMetrics
            canvas.drawRect(m.CONTENT_LEFT, y, m.CONTENT_RIGHT, y + m.TOTAL_ROW_HEIGHT, fill(CREAM_BG))
            canvas.drawLine(
                m.CONTENT_LEFT,
                y + 0.6f,
                m.CONTENT_RIGHT,
                y + 0.6f,
                strokePaint(1.2f, TEAL),
            )
            val baseline = y + 15f
            val totalPaint = textPaint(9.5f, TEAL, sansBold)
            canvas.drawText(labels.total, m.SUBTOTAL_LABEL_X, baseline, totalPaint)
            canvas.drawText(
                item.ownedQuantity.toString(),
                m.COL_QTY_RIGHT,
                baseline,
                textPaint(9.5f, TEAL, sansBold, Paint.Align.RIGHT),
            )
            drawFittedText(
                canvas,
                formatAmounts(item.purchaseTotals),
                m.COL_PURCHASE_RIGHT,
                baseline,
                textPaint(9.5f, TEAL, sansBold, Paint.Align.RIGHT),
                m.PURCHASE_COLUMN_WIDTH,
                minSize = 7f,
                align = Paint.Align.RIGHT,
            )
            drawFittedText(
                canvas,
                formatAmounts(item.askingTotals),
                m.COL_ASKING_RIGHT,
                baseline,
                textPaint(9.5f, TEAL, sansBold, Paint.Align.RIGHT),
                m.ASKING_COLUMN_WIDTH,
                minSize = 7f,
                align = Paint.Align.RIGHT,
            )
            canvas.drawLine(
                m.CONTENT_LEFT,
                y + m.TOTAL_ROW_HEIGHT,
                m.CONTENT_RIGHT,
                y + m.TOTAL_ROW_HEIGHT,
                strokePaint(0.6f, SAND),
            )
            drawEllipsized(
                canvas,
                labels.valueNote,
                m.SUBTOTAL_LABEL_X,
                y + m.TOTAL_ROW_HEIGHT + 10.5f,
                textPaint(7.8f, MUTED, sans),
                m.CONTENT_RIGHT - m.SUBTOTAL_LABEL_X,
                Paint.Align.LEFT,
            )
        }

        private fun drawEmptyState(canvas: Canvas) {
            val m = InventoryPdfMetrics
            val top = m.EMPTY_BOX_TOP
            val rect = RectF(m.CONTENT_LEFT, top, m.CONTENT_RIGHT, top + m.EMPTY_BOX_HEIGHT)
            canvas.drawRoundRect(rect, 8f, 8f, fill(CREAM_BG))
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint(0.6f, CARD_BORDER))
            val centerX = m.CONTENT_LEFT + m.CONTENT_WIDTH / 2f
            canvas.drawLine(centerX - 14f, top + 28f, centerX + 14f, top + 28f, strokePaint(1.2f, SAND))
            canvas.drawText(
                labels.emptyTitle,
                centerX,
                top + 56f,
                textPaint(12f, TEAL, sansBold, Paint.Align.CENTER),
            )
            drawEllipsized(
                canvas,
                labels.emptyBody,
                centerX,
                top + 78f,
                textPaint(9f, MUTED, sans, Paint.Align.CENTER),
                m.CONTENT_WIDTH - 48f,
                Paint.Align.CENTER,
            )
        }

        private fun drawFooter(canvas: Canvas, pageIndex: Int, pageCount: Int) {
            val m = InventoryPdfMetrics
            canvas.drawLine(
                m.CONTENT_LEFT,
                m.FOOTER_RULE_Y,
                m.CONTENT_RIGHT,
                m.FOOTER_RULE_Y,
                strokePaint(0.5f, RULE),
            )
            val footerText = String.format(locale, labels.footerPattern, dateText)
            drawEllipsized(
                canvas,
                footerText,
                m.CONTENT_LEFT,
                m.FOOTER_BASELINE,
                textPaint(7.5f, MUTED, sans),
                m.CONTENT_WIDTH - 68f,
                Paint.Align.LEFT,
            )
            val pageText = String.format(locale, labels.pagePattern, pageIndex + 1, pageCount)
            canvas.drawText(
                pageText,
                m.CONTENT_RIGHT,
                m.FOOTER_BASELINE,
                textPaint(7.5f, MUTED, sans, Paint.Align.RIGHT),
            )
        }

        private fun formatAmounts(totals: List<CurrencyAmount>): String =
            if (totals.isEmpty()) {
                Formatters.NO_VALUE
            } else {
                totals.joinToString(" · ") { total ->
                    Formatters.formatPriceGrouped(total.amount, total.currency) ?: Formatters.NO_VALUE
                }
            }

        private fun fill(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }

        private fun strokePaint(width: Float, color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            this.color = color
        }

        private fun textPaint(
            size: Float,
            color: Int,
            typeface: Typeface,
            align: Paint.Align = Paint.Align.LEFT,
        ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            this.typeface = typeface
            textAlign = align
        }

        private fun drawEllipsized(
            canvas: Canvas,
            text: String,
            x: Float,
            baseline: Float,
            paint: Paint,
            maxWidth: Float,
            align: Paint.Align,
        ) {
            if (text.isEmpty() || maxWidth <= 0f) return
            val fitted = ellipsize(text, paint, maxWidth)
            paint.textAlign = align
            canvas.drawText(fitted, x, baseline, paint)
        }

        private fun drawFittedText(
            canvas: Canvas,
            text: String,
            x: Float,
            baseline: Float,
            paint: Paint,
            maxWidth: Float,
            minSize: Float,
            align: Paint.Align,
        ) {
            if (text.isEmpty() || maxWidth <= 0f) return
            val startSize = paint.textSize
            var size = startSize
            while (size > minSize && paint.measureText(text) > maxWidth) {
                size = maxOf(minSize, size - 0.5f)
                paint.textSize = size
            }
            val fitted = ellipsize(text, paint, maxWidth)
            paint.textAlign = align
            canvas.drawText(fitted, x, baseline, paint)
            paint.textSize = startSize
        }

        private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
            if (maxWidth <= 0f) return ""
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            val ellipsisWidth = paint.measureText(ellipsis)
            if (ellipsisWidth > maxWidth) return ""
            var low = 0
            var high = text.length
            while (low < high) {
                val mid = (low + high + 1) / 2
                val width = paint.measureText(text, 0, mid) + ellipsisWidth
                if (width <= maxWidth) low = mid else high = mid - 1
            }
            return text.substring(0, low).trimEnd() + ellipsis
        }
    }
}
