package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsTest {

    private val now = LocalDate.of(2027, 1, 1)

    private fun summary(
        id: Long,
        name: String = "Item $id",
        category: Category = Category.OTHER,
        status: ItemStatus = ItemStatus.OWNED,
        quantity: Int = 1,
        compartmentId: Long? = null,
        purchaseDate: String? = null,
        purchasePrice: Double? = null,
        purchaseCurrency: String? = null,
        askingPrice: Double? = null,
        askingCurrency: String? = null,
        saleDate: String? = null,
        salePrice: Double? = null,
        saleCurrency: String? = null,
        saleChannel: String? = null,
        wearCount: Int = 0,
        lastWornOn: String? = null,
    ): ItemSummary = testSummary(
        item = testItem(
            id = id,
            name = name,
            category = category,
            status = status,
            quantity = quantity,
            compartmentId = compartmentId,
            purchaseDate = purchaseDate,
            purchasePrice = purchasePrice,
            purchaseCurrency = purchaseCurrency,
            askingPrice = askingPrice,
            askingCurrency = askingCurrency,
            saleDate = saleDate,
            salePrice = salePrice,
            saleCurrency = saleCurrency,
            saleChannel = saleChannel,
        ),
        wearCount = wearCount,
        lastWornOn = lastWornOn,
    )

    private fun stats(
        items: List<ItemSummary>,
        wearCountByItem: Map<Long, Int> = emptyMap(),
        lastWornByItem: Map<Long, String?> = emptyMap(),
        sales: List<SaleRecord> = emptyList(),
        wardrobeCount: Int = 0,
        compartmentCount: Int = 0,
        totalWearCount: Int = 0,
    ): DashboardStats = Stats.dashboardStats(
        items = items,
        wearCountByItem = wearCountByItem,
        lastWornByItem = lastWornByItem,
        sales = sales,
        wardrobeCount = wardrobeCount,
        compartmentCount = compartmentCount,
        totalWearCount = totalWearCount,
        now = now,
    )

    @Test
    fun `counts and quantities split active and disposed items`() {
        val items = listOf(
            summary(1, name = "Pull", quantity = 1, status = ItemStatus.OWNED),
            summary(2, name = "Chaussettes", quantity = 3, compartmentId = 10, status = ItemStatus.OWNED),
            summary(3, name = "Jean", quantity = 1, status = ItemStatus.FOR_SALE),
            summary(4, name = "Chemise", quantity = 1, status = ItemStatus.SOLD),
            summary(5, name = "Bonnet", quantity = 1, status = ItemStatus.GIFTED),
            summary(6, name = "Gant", quantity = 1, status = ItemStatus.LOST),
            summary(7, name = "T-shirt usé", quantity = 2, status = ItemStatus.DISCARDED),
        )
        val result = stats(
            items = items,
            wardrobeCount = 2,
            compartmentCount = 5,
            totalWearCount = 42,
        )
        assertEquals(7, result.itemCount)
        assertEquals(5, result.ownedQuantity) // 1 + 3 + 1
        assertEquals(2, result.ownedCount)
        assertEquals(1, result.forSaleCount)
        assertEquals(1, result.soldCount)
        assertEquals(1, result.giftedCount)
        assertEquals(1, result.lostCount)
        assertEquals(1, result.discardedCount)
        assertEquals(2, result.wardrobeCount)
        assertEquals(5, result.compartmentCount)
        assertEquals(2, result.unplacedCount) // pull 1 + jean 1
        assertEquals(42, result.totalWearCount)
    }

    @Test
    fun `totals by currency follow purchase asking and sold rules`() {
        val items = listOf(
            summary(1, status = ItemStatus.OWNED, purchasePrice = 40.0, purchaseCurrency = "CHF", askingPrice = 20.0, askingCurrency = "CHF"),
            summary(2, status = ItemStatus.OWNED, purchasePrice = 15.0, purchaseCurrency = "EUR"),
            summary(3, status = ItemStatus.FOR_SALE, purchasePrice = 80.0, purchaseCurrency = "EUR", askingPrice = 50.0, askingCurrency = "EUR"),
            summary(4, status = ItemStatus.SOLD, purchasePrice = 30.0, purchaseCurrency = "CHF", askingPrice = 35.0, askingCurrency = "CHF", salePrice = 25.0, saleCurrency = "CHF"),
            summary(5, status = ItemStatus.GIFTED, purchasePrice = 10.0, purchaseCurrency = "USD", askingPrice = 5.0, askingCurrency = "USD", salePrice = 7.0, saleCurrency = "USD"),
            summary(6, status = ItemStatus.SOLD, salePrice = null),
        )
        val totals = stats(items).totalsByCurrency
        assertEquals(3, totals.size)
        assertEquals(listOf("CHF", "EUR", "USD"), totals.map { it.currency })
        assertEquals(70.0, totals[0].purchaseTotal, 1e-9)
        assertEquals(20.0, totals[0].askingTotal, 1e-9)
        assertEquals(25.0, totals[0].soldTotal, 1e-9)
        assertEquals(95.0, totals[1].purchaseTotal, 1e-9)
        assertEquals(50.0, totals[1].askingTotal, 1e-9)
        assertEquals(0.0, totals[1].soldTotal, 1e-9)
        assertEquals(10.0, totals[2].purchaseTotal, 1e-9)
        assertEquals(0.0, totals[2].askingTotal, 1e-9)
        assertEquals(0.0, totals[2].soldTotal, 1e-9)
    }

    @Test
    fun `totals fall back to default currency when a price has no currency`() {
        val items = listOf(
            summary(1, status = ItemStatus.OWNED, purchasePrice = 10.0, askingPrice = 5.0),
            summary(2, status = ItemStatus.SOLD, salePrice = 3.0),
        )
        val totals = stats(items).totalsByCurrency
        assertEquals(1, totals.size)
        assertEquals("CHF", totals[0].currency)
        assertEquals(10.0, totals[0].purchaseTotal, 1e-9)
        assertEquals(5.0, totals[0].askingTotal, 1e-9)
        assertEquals(3.0, totals[0].soldTotal, 1e-9)
    }

    @Test
    fun `byCategory sums quantities of active items sorted by count then enum order`() {
        val items = listOf(
            summary(1, category = Category.T_SHIRT, quantity = 3, status = ItemStatus.OWNED),
            summary(2, category = Category.SOCKS, quantity = 3, status = ItemStatus.FOR_SALE),
            summary(3, category = Category.SWEATER, quantity = 1, status = ItemStatus.OWNED),
            summary(4, category = Category.JEANS, quantity = 1, status = ItemStatus.FOR_SALE),
            summary(5, category = Category.SHIRT, quantity = 4, status = ItemStatus.SOLD),
            summary(6, category = Category.COAT, quantity = 2, status = ItemStatus.GIFTED),
        )
        val byCategory = stats(items).byCategory
        assertEquals(
            listOf(
                CategoryCount(Category.T_SHIRT, 3),
                CategoryCount(Category.SOCKS, 3),
                CategoryCount(Category.SWEATER, 1),
                CategoryCount(Category.JEANS, 1),
            ),
            byCategory,
        )
    }

    @Test
    fun `sales are limited to sold items sorted by sale date descending then name`() {
        val sales = listOf(
            SaleRecord(testItem(id = 4, name = "Beau", status = ItemStatus.SOLD), 10.0, "CHF", "2026-05-01", null),
            SaleRecord(testItem(id = 1, name = "Chemise", status = ItemStatus.SOLD), 15.0, "CHF", "2026-05-01", "Vinted"),
            SaleRecord(testItem(id = 2, name = "Manteau", status = ItemStatus.SOLD), 60.0, "CHF", "2026-08-01", "WhatsApp"),
            SaleRecord(testItem(id = 3, name = "Alpha", status = ItemStatus.SOLD), null, null, null, null),
            SaleRecord(testItem(id = 5, name = "Pull", status = ItemStatus.OWNED), 99.0, "CHF", "2026-09-01", null),
        )
        val result = stats(emptyList(), sales = sales).sales
        assertEquals(listOf("Manteau", "Beau", "Chemise", "Alpha"), result.map { it.item.name })
        assertEquals(4, result.size)
        assertNull(result.last().saleDate)
    }

    @Test
    fun `mostWorn keeps the top five active items with at least one wear`() {
        val items = listOf(
            summary(1, name = "Alpha"),
            summary(2, name = "Beta"),
            summary(3, name = "Gamma", status = ItemStatus.FOR_SALE),
            summary(4, name = "Delta"),
            summary(5, name = "Epsilon"),
            summary(6, name = "Zeta"),
            summary(7, name = "Vendu", status = ItemStatus.SOLD),
        )
        val wearCounts = mapOf(1L to 2, 2L to 2, 3L to 5, 4L to 1, 5L to 0, 6L to 3, 7L to 9)
        val mostWorn = stats(items, wearCountByItem = wearCounts).mostWorn
        assertEquals(
            listOf("Gamma", "Zeta", "Alpha", "Beta", "Delta"),
            mostWorn.map { it.item.name },
        )
    }

    @Test
    fun `notWornForYear applies the cutoff and purchase date rules`() {
        val items = listOf(
            summary(1, name = "Gants", lastWornOn = null, purchaseDate = "2025-06-01"),
            summary(2, name = "Nouveau", lastWornOn = null, purchaseDate = null),
            summary(3, name = "Veste", lastWornOn = null, purchaseDate = "2026-01-01"),
            summary(4, name = "Récent", lastWornOn = null, purchaseDate = "2026-02-01"),
            summary(5, name = "Pantalon", status = ItemStatus.FOR_SALE, lastWornOn = "2025-05-01"),
            summary(6, name = "Pull", lastWornOn = "2025-12-31"),
            summary(7, name = "T-shirt", lastWornOn = "2026-01-01"),
            summary(8, name = "Jean", lastWornOn = "2026-01-02"),
            summary(9, name = "Vendu", status = ItemStatus.SOLD, lastWornOn = "2024-01-01"),
            summary(10, name = "Donné", status = ItemStatus.GIFTED, lastWornOn = "2024-01-01"),
        )
        val notWorn = stats(items).notWornForYear
        assertEquals(
            listOf("Gants", "Nouveau", "Veste", "Pantalon", "Pull", "T-shirt"),
            notWorn.map { it.item.name },
        )
    }

    @Test
    fun `wear maps override summary values when provided`() {
        val first = summary(1, name = "Pull")
        val second = summary(2, name = "Chemise", wearCount = 5, lastWornOn = "2025-06-01")
        val result = stats(
            items = listOf(first, second),
            wearCountByItem = mapOf(1L to 4, 2L to 0),
            lastWornByItem = mapOf(1L to "2025-06-01", 2L to "2026-12-01"),
        )
        assertEquals(listOf("Pull"), result.mostWorn.map { it.item.name })
        assertEquals(listOf("Pull"), result.notWornForYear.map { it.item.name })
    }

    @Test
    fun `empty input returns zeroed dashboard`() {
        val result = stats(emptyList())
        assertEquals(0, result.itemCount)
        assertEquals(0, result.ownedQuantity)
        assertEquals(0, result.ownedCount)
        assertEquals(0, result.unplacedCount)
        assertEquals(0, result.totalWearCount)
        assertTrue(result.totalsByCurrency.isEmpty())
        assertTrue(result.byCategory.isEmpty())
        assertTrue(result.sales.isEmpty())
        assertTrue(result.mostWorn.isEmpty())
        assertTrue(result.notWornForYear.isEmpty())
    }
}
