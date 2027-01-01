package ch.cluf.armarium.core

/**
 * Geometry of the A4 wardrobe inventory PDF, in points (1/72 inch; the
 * PdfDocument canvas is 595 × 842 for A4). Shared by the pure layout/pagination
 * and the Android canvas renderer so page-break math always matches drawing.
 */
object InventoryPdfMetrics {
    const val PAGE_WIDTH = 595f
    const val PAGE_HEIGHT = 842f
    /** 18 mm printing margin. */
    const val MARGIN = 51f
    const val CONTENT_LEFT = MARGIN
    const val CONTENT_RIGHT = PAGE_WIDTH - MARGIN
    const val CONTENT_WIDTH = CONTENT_RIGHT - CONTENT_LEFT
    const val TABLE_BOTTOM = 786f

    // Page 1 brand header card
    const val HEADER_TOP = 51f
    const val HEADER_HEIGHT = 112f
    const val HEADER_BOTTOM = HEADER_TOP + HEADER_HEIGHT
    const val HEADER_PADDING = 24f
    const val HEADER_TITLE_BASELINE = HEADER_TOP + 52f
    const val HEADER_RULE_Y = HEADER_TOP + 70f
    const val HEADER_SUBTITLE_BASELINE = HEADER_TOP + 96f

    // Page 1 summary cards
    const val CARDS_TOP = 177f
    const val CARD_HEIGHT = 62f
    const val CARD_GAP = 10f
    const val CARD_OWNED_WIDTH = 80f
    const val CARD_LOCATIONS_WIDTH = 112f
    const val CARD_PURCHASE_WIDTH = 135.5f
    const val CARD_ASKING_WIDTH = 135.5f
    const val CARD_RADIUS = 5f

    // Table header bars and content start
    const val TABLE_HEADER_HEIGHT = 20f
    const val FIRST_TABLE_HEADER_TOP = 253f
    const val FIRST_TABLE_TOP = FIRST_TABLE_HEADER_TOP + TABLE_HEADER_HEIGHT
    const val FIRST_TABLE_HEIGHT = TABLE_BOTTOM - FIRST_TABLE_TOP
    const val NEXT_HEADER_BASELINE = 66f
    const val NEXT_RULE_Y = 74f
    const val NEXT_TABLE_HEADER_TOP = 84f
    const val NEXT_TABLE_TOP = NEXT_TABLE_HEADER_TOP + TABLE_HEADER_HEIGHT
    const val NEXT_TABLE_HEIGHT = TABLE_BOTTOM - NEXT_TABLE_TOP

    // Columns (points from the left page edge)
    const val COL_ITEM_X = 61f
    const val COL_ITEM_WIDTH = 200f
    const val COL_QTY_RIGHT = 297f
    const val QTY_COLUMN_WIDTH = 30f
    const val COL_PURCHASE_RIGHT = 422f
    const val PURCHASE_COLUMN_WIDTH = 120f
    const val COL_ASKING_RIGHT = 536f
    const val ASKING_COLUMN_WIDTH = 112f
    const val ZONE_DOT_X = 63f
    const val ZONE_NAME_X = 72f
    const val SUBTOTAL_LABEL_X = 72f

    // Flow block heights
    const val WARDROBE_HEADER_HEIGHT = 20f
    const val ZONE_HEADER_HEIGHT = 15f
    const val DATA_ROW_HEIGHT = 26f
    const val SUBTOTAL_ROW_HEIGHT = 17f
    const val TOTAL_ROW_HEIGHT = 22f
    const val NOTE_HEIGHT = 14f
    const val TOTAL_BLOCK_HEIGHT = TOTAL_ROW_HEIGHT + NOTE_HEIGHT

    // Empty state box
    const val EMPTY_BOX_TOP = FIRST_TABLE_TOP
    const val EMPTY_BOX_HEIGHT = 120f

    // Footer
    const val FOOTER_RULE_Y = 798f
    const val FOOTER_BASELINE = 811f
}

/** A drawable block of the inventory table. */
sealed interface InventoryTableItem {
    data class WardrobeHeader(val name: String, val quantity: Int) : InventoryTableItem
    data class UnplacedHeader(val quantity: Int) : InventoryTableItem
    data class ZoneHeader(val name: String) : InventoryTableItem
    data class DataRow(val row: InventoryRow, val zebra: Boolean) : InventoryTableItem
    data class ZoneSubtotal(
        val purchaseTotals: List<CurrencyAmount>,
        val askingTotals: List<CurrencyAmount>,
    ) : InventoryTableItem
    data class Total(
        val ownedQuantity: Int,
        val purchaseTotals: List<CurrencyAmount>,
        val askingTotals: List<CurrencyAmount>,
    ) : InventoryTableItem
}

/** Flattens an [InventoryReport] into paginated table blocks. Pure Kotlin. */
object InventoryPdfLayout {
    fun flatten(report: InventoryReport): List<FlowBlock<InventoryTableItem>> {
        if (report.isEmpty) return emptyList()
        val blocks = ArrayList<FlowBlock<InventoryTableItem>>()
        var rowIndex = 0

        fun addZone(
            header: InventoryTableItem,
            headerHeight: Float,
            zone: InventoryZone,
        ) {
            blocks += FlowBlock(value = header, height = headerHeight, keepWithNext = true)
            var lastRowBlock = -1
            for (row in zone.rows) {
                blocks += FlowBlock(
                    value = InventoryTableItem.DataRow(row = row, zebra = rowIndex % 2 == 1),
                    height = InventoryPdfMetrics.DATA_ROW_HEIGHT,
                )
                lastRowBlock = blocks.lastIndex
                rowIndex++
            }
            if (lastRowBlock >= 0) {
                // Keep the last row of the zone with its subtotal.
                blocks[lastRowBlock] = blocks[lastRowBlock].copy(keepWithNext = true)
            }
            blocks += FlowBlock(
                value = InventoryTableItem.ZoneSubtotal(zone.purchaseTotals, zone.askingTotals),
                height = InventoryPdfMetrics.SUBTOTAL_ROW_HEIGHT,
            )
        }

        for (wardrobe in report.wardrobes) {
            blocks += FlowBlock(
                value = InventoryTableItem.WardrobeHeader(wardrobe.name, wardrobe.quantity),
                height = InventoryPdfMetrics.WARDROBE_HEADER_HEIGHT,
                keepWithNext = true,
            )
            for (zone in wardrobe.zones) {
                addZone(
                    header = InventoryTableItem.ZoneHeader(zone.name.orEmpty()),
                    headerHeight = InventoryPdfMetrics.ZONE_HEADER_HEIGHT,
                    zone = zone,
                )
            }
        }
        report.unplaced?.let { zone ->
            addZone(
                header = InventoryTableItem.UnplacedHeader(zone.quantity),
                headerHeight = InventoryPdfMetrics.WARDROBE_HEADER_HEIGHT,
                zone = zone,
            )
        }
        if (blocks.isNotEmpty()) {
            // Keep the last subtotal with the total block so the total is never alone at the top of a page.
            blocks[blocks.lastIndex] = blocks[blocks.lastIndex].copy(keepWithNext = true)
        }
        blocks += FlowBlock(
            value = InventoryTableItem.Total(
                ownedQuantity = report.ownedQuantity,
                purchaseTotals = report.purchaseTotals,
                askingTotals = report.askingTotals,
            ),
            height = InventoryPdfMetrics.TOTAL_BLOCK_HEIGHT,
        )
        return blocks
    }

    fun paginate(report: InventoryReport): List<List<FlowBlock<InventoryTableItem>>> =
        PdfPagination.paginate(
            blocks = flatten(report),
            firstPageHeight = InventoryPdfMetrics.FIRST_TABLE_HEIGHT,
            nextPageHeight = InventoryPdfMetrics.NEXT_TABLE_HEIGHT,
        )
}
