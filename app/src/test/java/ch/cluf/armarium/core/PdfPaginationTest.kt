package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.CompartmentWithCount
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.data.model.WardrobeTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PdfPaginationTest {

    private val date = LocalDate.of(2027, 1, 1)

    @Test
    fun `empty blocks yield no pages`() {
        val pages = PdfPagination.paginate(emptyList<FlowBlock<Int>>(), 100f, 100f)
        assertTrue(pages.isEmpty())
    }

    @Test
    fun `blocks fitting on the first page stay on one page`() {
        val blocks = listOf(FlowBlock("a", 20f), FlowBlock("b", 30f), FlowBlock("c", 10f))
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 60f, nextPageHeight = 100f)
        assertEquals(1, pages.size)
        assertEquals(listOf("a", "b", "c"), pages.single().map { it.value })
    }

    @Test
    fun `splits blocks across pages without exceeding page heights`() {
        val blocks = (1..10).map { FlowBlock(it, 20f) }
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 60f, nextPageHeight = 80f)

        assertEquals(3, pages.size)
        assertEquals(listOf(3, 4, 3), pages.map { it.size })
        assertEquals((1..10).toList(), pages.flatten().map { it.value })
        assertEquals(60f, pages[0].sumOf { it.height.toDouble() }.toFloat(), 0.001f)
        assertEquals(80f, pages[1].sumOf { it.height.toDouble() }.toFloat(), 0.001f)
        assertEquals(60f, pages[2].sumOf { it.height.toDouble() }.toFloat(), 0.001f)
    }

    @Test
    fun `uses next page height after the first break`() {
        val blocks = (1..6).map { FlowBlock(it, 25f) }
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 60f, nextPageHeight = 150f)
        // first page: 2 blocks (50), second page: everything else (100)
        assertEquals(2, pages.size)
        assertEquals(listOf(2, 4), pages.map { it.size })
    }

    @Test
    fun `keepWithNext chain moves to next page instead of being orphaned`() {
        val blocks = listOf(
            FlowBlock("row1", 30f),
            FlowBlock("row2", 30f),
            FlowBlock("row3", 30f),
            FlowBlock("header", 20f, keepWithNext = true),
            FlowBlock("row4", 16f),
        )
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 100f, nextPageHeight = 100f)

        assertEquals(2, pages.size)
        assertEquals(listOf("row1", "row2", "row3"), pages[0].map { it.value })
        assertEquals(listOf("header", "row4"), pages[1].map { it.value })
    }

    @Test
    fun `keepWithNext with chained headers keeps them with the following row`() {
        val blocks = listOf(
            FlowBlock("row1", 60f),
            FlowBlock("producer", 20f, keepWithNext = true),
            FlowBlock("wine", 15f, keepWithNext = true),
            FlowBlock("row2", 16f),
        )
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 100f, nextPageHeight = 100f)

        assertEquals(2, pages.size)
        assertEquals(listOf("producer", "wine", "row2"), pages[1].map { it.value })
    }

    @Test
    fun `chain fitting exactly at the bottom stays on the same page`() {
        val blocks = listOf(
            FlowBlock("row1", 70f),
            FlowBlock("header", 14f, keepWithNext = true),
            FlowBlock("row2", 16f),
        )
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 100f, nextPageHeight = 100f)

        assertEquals(1, pages.size)
        assertEquals(listOf("row1", "header", "row2"), pages.single().map { it.value })
    }

    @Test
    fun `block taller than a page is still placed without looping`() {
        val blocks = listOf(
            FlowBlock("small", 10f),
            FlowBlock("big", 150f),
            FlowBlock("after", 10f),
        )
        val pages = PdfPagination.paginate(blocks, firstPageHeight = 100f, nextPageHeight = 100f)

        assertEquals(3, pages.size)
        assertEquals(listOf("small"), pages[0].map { it.value })
        assertEquals(listOf("big"), pages[1].map { it.value })
        assertEquals(listOf("after"), pages[2].map { it.value })
    }

    private fun tree(
        id: Long,
        name: String,
        compartments: List<Pair<Long, String>>,
    ): WardrobeTree = WardrobeTree(
        wardrobe = Wardrobe(
            id = id,
            uuid = "wardrobe-$id",
            name = name,
            location = null,
            sortOrder = id.toInt(),
            createdAt = "2027-01-01T10:00:00+00:00",
            updatedAt = "2027-01-01T10:00:00+00:00",
        ),
        compartments = compartments.mapIndexed { index, (compartmentId, compartmentName) ->
            CompartmentWithCount(
                compartment = Compartment(
                    id = compartmentId,
                    uuid = "compartment-$compartmentId",
                    wardrobeId = id,
                    name = compartmentName,
                    kind = CompartmentKind.SHELF,
                    sortOrder = index,
                    createdAt = "2027-01-01T10:00:00+00:00",
                    updatedAt = "2027-01-01T10:00:00+00:00",
                ),
                itemCount = 0,
            )
        },
    )

    private fun item(
        id: Long,
        compartmentId: Long? = null,
        purchasePrice: Double? = 10.0,
        purchaseCurrency: String? = "CHF",
    ): ItemSummary = testSummary(
        item = testItem(
            id = id,
            name = "Vêtement %02d".format(id),
            compartmentId = compartmentId,
            purchasePrice = purchasePrice,
            purchaseCurrency = purchaseCurrency,
        ),
    )

    private fun reportWithItems(count: Int): InventoryReport = InventoryReport.build(
        items = (1..count).map { item(it.toLong(), compartmentId = 10) },
        wardrobes = listOf(tree(1, "Armoire", listOf(10L to "Penderie"))),
        date = date,
    )

    @Test
    fun `empty report flattens to no blocks and paginates to no pages`() {
        val report = InventoryReport.build(emptyList(), emptyList(), date)
        assertTrue(InventoryPdfLayout.flatten(report).isEmpty())
        assertTrue(InventoryPdfLayout.paginate(report).isEmpty())
    }

    @Test
    fun `layout keeps headers with rows and paginates long inventories`() {
        val report = reportWithItems(70)
        val blocks = InventoryPdfLayout.flatten(report)
        val pages = InventoryPdfLayout.paginate(report)

        assertTrue("expected several pages", pages.size > 1)

        assertEquals(InventoryTableItem.WardrobeHeader("Armoire", 70), blocks.first().value)
        assertTrue(blocks.first().keepWithNext)
        assertEquals(InventoryTableItem.ZoneHeader("Penderie"), blocks[1].value)
        assertTrue(blocks[1].keepWithNext)
        val dataBlocks = blocks.filter { it.value is InventoryTableItem.DataRow }
        assertEquals(70, dataBlocks.size)
        assertEquals(InventoryTableItem.Total(70, listOf(CurrencyAmount("CHF", 700.0)), emptyList()), blocks.last().value)

        // Zebra rows alternate across the whole report.
        val zebraFlags = dataBlocks.map { (it.value as InventoryTableItem.DataRow).zebra }
        assertEquals(false, zebraFlags.first())
        for (i in 1 until zebraFlags.size) {
            assertEquals(zebraFlags[i - 1], !zebraFlags[i])
        }

        // Every page respects its height budget, and no data row is lost or duplicated.
        pages.forEachIndexed { index, page ->
            val budget = if (index == 0) {
                InventoryPdfMetrics.FIRST_TABLE_HEIGHT
            } else {
                InventoryPdfMetrics.NEXT_TABLE_HEIGHT
            }
            val used = page.sumOf { it.height.toDouble() }.toFloat()
            assertTrue("page ${index + 1} overflows: $used > $budget", used <= budget + 0.01f)
        }
        val pagedRows = pages.flatten().filter { it.value is InventoryTableItem.DataRow }
        assertEquals(70, pagedRows.size)
        val totalBlocks = pages.flatten().filter { it.value is InventoryTableItem.Total }
        assertEquals(1, totalBlocks.size)
        assertTrue(pages.last().last().value is InventoryTableItem.Total)

        // The last row, its subtotal and the total block share the last page.
        val lastPage = pages.last()
        assertTrue(lastPage.size >= 3)
        assertTrue(lastPage[lastPage.lastIndex - 1].value is InventoryTableItem.ZoneSubtotal)
        assertTrue(lastPage[lastPage.lastIndex - 2].value is InventoryTableItem.DataRow)
    }

    @Test
    fun `each wardrobe header stays on the same page as its first zone and row`() {
        val wardrobes = (1..20).map { index ->
            tree(index.toLong(), "Armoire $index", listOf((index * 10L) to "Zone $index"))
        }
        val items = (1..20).map { index ->
            item(index.toLong(), compartmentId = index * 10L)
        }
        val report = InventoryReport.build(items, wardrobes, date)
        val pages = InventoryPdfLayout.paginate(report)
        assertTrue(pages.size > 1)

        // Every zone subtotal stays with its last row (never alone at the top of a page).
        for (page in pages) {
            page.forEachIndexed { index, block ->
                if (block.value is InventoryTableItem.ZoneSubtotal) {
                    assertTrue(
                        "zone subtotal orphaned at page top",
                        index > 0 && page[index - 1].value is InventoryTableItem.DataRow,
                    )
                }
            }
        }
        for (page in pages) {
            var index = 0
            while (index < page.size) {
                val value = page[index].value
                if (value is InventoryTableItem.WardrobeHeader) {
                    assertTrue(
                        "wardrobe header ${value.name} orphaned at page bottom",
                        index + 2 < page.size,
                    )
                    assertTrue(page[index + 1].value is InventoryTableItem.ZoneHeader)
                    assertTrue(page[index + 2].value is InventoryTableItem.DataRow)
                }
                index++
            }
        }
        val all = pages.flatten()
        assertEquals(20, all.count { it.value is InventoryTableItem.WardrobeHeader })
        assertEquals(20, all.count { it.value is InventoryTableItem.DataRow })
        assertEquals(20, all.count { it.value is InventoryTableItem.ZoneSubtotal })
    }

    @Test
    fun `total block is never orphaned at the top of a page`() {
        val report = reportWithItems(70)
        val pages = InventoryPdfLayout.paginate(report)
        assertTrue(pages.size > 1)
        for (page in pages) {
            val totalIndex = page.indexOfFirst { it.value is InventoryTableItem.Total }
            if (totalIndex >= 0) {
                assertTrue("total block orphaned", totalIndex > 0)
                assertTrue(page[totalIndex - 1].value is InventoryTableItem.ZoneSubtotal)
            }
        }
    }

    @Test
    fun `unplaced group uses an unplaced header and keeps its rows`() {
        val report = InventoryReport.build(
            items = listOf(
                item(1, compartmentId = 10),
                item(2, compartmentId = null),
                item(3, compartmentId = null),
            ),
            wardrobes = listOf(tree(1, "Armoire", listOf(10L to "Penderie"))),
            date = date,
        )
        val blocks = InventoryPdfLayout.flatten(report)
        val unplacedIndex = blocks.indexOfFirst { it.value is InventoryTableItem.UnplacedHeader }
        assertTrue(unplacedIndex >= 0)
        val header = blocks[unplacedIndex].value as InventoryTableItem.UnplacedHeader
        assertEquals(2, header.quantity)
        assertTrue(blocks[unplacedIndex].keepWithNext)
        assertTrue(blocks[unplacedIndex + 1].value is InventoryTableItem.DataRow)
        assertEquals(3, blocks.count { it.value is InventoryTableItem.DataRow })
        val pages = InventoryPdfLayout.paginate(report)
        assertEquals(1, pages.size)
        assertTrue(pages.single().last().value is InventoryTableItem.Total)
    }

    @Test
    fun `unplaced only report has no wardrobe header`() {
        val report = InventoryReport.build(
            items = listOf(item(1, compartmentId = null)),
            wardrobes = emptyList(),
            date = date,
        )
        val blocks = InventoryPdfLayout.flatten(report)
        assertNull(blocks.firstOrNull { it.value is InventoryTableItem.WardrobeHeader })
        assertTrue(blocks.first().value is InventoryTableItem.UnplacedHeader)
        assertTrue(blocks.last().value is InventoryTableItem.Total)
    }
}
