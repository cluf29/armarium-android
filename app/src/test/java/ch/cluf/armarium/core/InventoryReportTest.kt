package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.CompartmentWithCount
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.data.model.WardrobeTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InventoryReportTest {

    private val date = LocalDate.of(2027, 1, 1)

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
        name: String = "Item $id",
        category: Category = Category.SHIRT,
        brand: String? = "Zara",
        size: String? = "M",
        condition: ItemCondition = ItemCondition.GOOD,
        status: ItemStatus = ItemStatus.OWNED,
        quantity: Int = 1,
        compartmentId: Long? = null,
        purchasePrice: Double? = null,
        purchaseCurrency: String? = null,
        askingPrice: Double? = null,
        askingCurrency: String? = null,
    ): ItemSummary = testSummary(
        item = testItem(
            id = id,
            name = name,
            category = category,
            brand = brand,
            size = size,
            condition = condition,
            status = status,
            quantity = quantity,
            compartmentId = compartmentId,
            purchasePrice = purchasePrice,
            purchaseCurrency = purchaseCurrency,
            askingPrice = askingPrice,
            askingCurrency = askingCurrency,
        ),
    )

    @Test
    fun `groups by wardrobe then zone in tree order and sorts rows by name`() {
        val wardrobeA = tree(1, "Armoire A", listOf(10L to "Penderie", 11L to "Étagère 1"))
        val wardrobeB = tree(2, "Armoire B", listOf(20L to "Tiroir 1"))
        val items = listOf(
            item(1, name = "Pantalon", compartmentId = 10),
            item(2, name = "Chemise", compartmentId = 10),
            item(3, name = "Pull", compartmentId = 11, quantity = 2),
            item(4, name = "Manteau", compartmentId = 20),
        )

        val report = InventoryReport.build(items, listOf(wardrobeA, wardrobeB), date)

        assertEquals(date, report.generatedOn)
        assertFalse(report.isEmpty)
        assertEquals(listOf("Armoire A", "Armoire B"), report.wardrobes.map { it.name })
        val a = report.wardrobes[0]
        assertEquals(listOf("Penderie", "Étagère 1"), a.zones.map { it.name })
        assertEquals(listOf("Chemise", "Pantalon"), a.zones[0].rows.map { it.name })
        assertEquals(2, a.zones[0].quantity)
        assertEquals(2, a.zones[1].quantity)
        assertEquals(4, a.quantity)
        assertEquals(listOf("Manteau"), report.wardrobes[1].zones.single().rows.map { it.name })
        assertEquals(5, report.ownedQuantity)
        assertNull(report.unplaced)
        assertEquals(2, report.wardrobeCount)
        assertEquals(3, report.zoneCount)
    }

    @Test
    fun `only owned and for sale items are included`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Possédé", status = ItemStatus.OWNED, quantity = 2, compartmentId = 10, purchasePrice = 10.0, purchaseCurrency = "CHF"),
            item(2, name = "À vendre", status = ItemStatus.FOR_SALE, quantity = 3, compartmentId = 10, purchasePrice = 20.0, purchaseCurrency = "CHF", askingPrice = 30.0, askingCurrency = "EUR"),
            item(3, name = "Vendu", status = ItemStatus.SOLD, quantity = 1, compartmentId = 10, purchasePrice = 100.0, purchaseCurrency = "CHF"),
            item(4, name = "Donné", status = ItemStatus.GIFTED, purchasePrice = 50.0, purchaseCurrency = "CHF"),
            item(5, name = "Perdu", status = ItemStatus.LOST, purchasePrice = 40.0, purchaseCurrency = "CHF"),
            item(6, name = "Jeté", status = ItemStatus.DISCARDED, purchasePrice = 30.0, purchaseCurrency = "CHF"),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        val rows = report.wardrobes.single().zones.single().rows
        assertEquals(listOf("À vendre", "Possédé"), rows.map { it.name })
        assertEquals(5, report.ownedQuantity)
        assertEquals(listOf(CurrencyAmount("CHF", 30.0)), report.purchaseTotals)
        assertEquals(listOf(CurrencyAmount("EUR", 30.0)), report.askingTotals)
    }

    @Test
    fun `missing prices leave row values empty and are excluded from totals`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Avec prix", compartmentId = 10, purchasePrice = 12.5, purchaseCurrency = "CHF", askingPrice = 20.0, askingCurrency = "CHF"),
            item(2, name = "Sans prix", compartmentId = 10),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        val rows = report.wardrobes.single().zones.single().rows
        assertEquals(2, rows.size)
        val priced = rows.single { it.name == "Avec prix" }
        assertEquals(12.5, priced.purchasePrice!!, 0.0)
        assertEquals("CHF", priced.purchaseCurrency)
        assertEquals(20.0, priced.askingPrice!!, 0.0)
        assertEquals("CHF", priced.askingCurrency)
        val unpriced = rows.single { it.name == "Sans prix" }
        assertNull(unpriced.purchasePrice)
        assertNull(unpriced.purchaseCurrency)
        assertNull(unpriced.askingPrice)
        assertNull(unpriced.askingCurrency)
        assertEquals(listOf(CurrencyAmount("CHF", 12.5)), report.purchaseTotals)
        assertEquals(listOf(CurrencyAmount("CHF", 20.0)), report.askingTotals)
        assertTrue(report.hasKnownPurchaseValue)
        assertTrue(report.hasKnownAskingValue)
        assertEquals(2, report.ownedQuantity)
    }

    @Test
    fun `no recorded price yields no totals`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Pull", compartmentId = 10),
            item(2, name = "Chemise", compartmentId = 10),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        assertFalse(report.isEmpty)
        assertFalse(report.hasKnownPurchaseValue)
        assertFalse(report.hasKnownAskingValue)
        assertTrue(report.purchaseTotals.isEmpty())
        assertTrue(report.askingTotals.isEmpty())
        val zone = report.wardrobes.single().zones.single()
        assertTrue(zone.purchaseTotals.isEmpty())
        assertTrue(zone.askingTotals.isEmpty())
        assertEquals(2, zone.quantity)
    }

    @Test
    fun `totals are grouped by currency and missing currency defaults to CHF`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Un", compartmentId = 10, purchasePrice = 10.0, purchaseCurrency = null, askingPrice = 7.0, askingCurrency = null),
            item(2, name = "Deux", compartmentId = 10, purchasePrice = 20.0, purchaseCurrency = " eur ", askingPrice = 3.0, askingCurrency = "usd"),
            item(3, name = "Trois", compartmentId = 10, purchasePrice = 5.0, purchaseCurrency = "chf"),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        val rows = report.wardrobes.single().zones.single().rows
        assertEquals("CHF", rows.single { it.name == "Un" }.purchaseCurrency)
        assertEquals("EUR", rows.single { it.name == "Deux" }.purchaseCurrency)
        assertEquals("CHF", rows.single { it.name == "Trois" }.purchaseCurrency)
        assertEquals(
            listOf(CurrencyAmount("CHF", 15.0), CurrencyAmount("EUR", 20.0)),
            report.purchaseTotals,
        )
        assertEquals(
            listOf(CurrencyAmount("CHF", 7.0), CurrencyAmount("USD", 3.0)),
            report.askingTotals,
        )
    }

    @Test
    fun `zone subtotals are per currency and overall totals merge every group`() {
        val wardrobeA = tree(1, "Armoire A", listOf(10L to "Penderie", 11L to "Étagère"))
        val wardrobeB = tree(2, "Armoire B", listOf(20L to "Tiroir"))
        val items = listOf(
            item(1, name = "Pull", compartmentId = 10, purchasePrice = 40.0, purchaseCurrency = "CHF", askingPrice = 25.0, askingCurrency = "CHF"),
            item(2, name = "Chemise", compartmentId = 11, purchasePrice = 50.0, purchaseCurrency = "CHF", askingPrice = 30.0, askingCurrency = "EUR"),
            item(3, name = "Manteau", compartmentId = 20, purchasePrice = 100.0, purchaseCurrency = "EUR"),
            item(4, name = "Écharpe", compartmentId = null, purchasePrice = 10.0, purchaseCurrency = "CHF", askingPrice = 5.0, askingCurrency = "CHF"),
        )

        val report = InventoryReport.build(items, listOf(wardrobeA, wardrobeB), date)

        val zonesA = report.wardrobes[0].zones
        assertEquals(listOf(CurrencyAmount("CHF", 40.0)), zonesA[0].purchaseTotals)
        assertEquals(listOf(CurrencyAmount("CHF", 25.0)), zonesA[0].askingTotals)
        assertEquals(listOf(CurrencyAmount("CHF", 50.0)), zonesA[1].purchaseTotals)
        assertEquals(listOf(CurrencyAmount("EUR", 30.0)), zonesA[1].askingTotals)
        assertEquals(listOf(CurrencyAmount("EUR", 100.0)), report.wardrobes[1].zones.single().purchaseTotals)

        val unplaced = report.unplaced!!
        assertNull(unplaced.name)
        assertEquals(listOf(CurrencyAmount("CHF", 10.0)), unplaced.purchaseTotals)
        assertEquals(listOf(CurrencyAmount("CHF", 5.0)), unplaced.askingTotals)

        assertEquals(
            listOf(CurrencyAmount("CHF", 100.0), CurrencyAmount("EUR", 100.0)),
            report.purchaseTotals,
        )
        assertEquals(
            listOf(CurrencyAmount("CHF", 30.0), CurrencyAmount("EUR", 30.0)),
            report.askingTotals,
        )
    }

    @Test
    fun `items without a known compartment land in the unplaced group`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Rangé", compartmentId = 10),
            item(2, name = "Zéro", compartmentId = null),
            item(3, name = "Alpha", compartmentId = 999),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        val unplaced = report.unplaced!!
        assertNull(unplaced.name)
        assertEquals(listOf("Alpha", "Zéro"), unplaced.rows.map { it.name })
        assertEquals(2, unplaced.quantity)
        assertEquals(1, report.wardrobes.single().zones.single().rows.size)
        assertEquals(3, report.ownedQuantity)
    }

    @Test
    fun `empty zones and wardrobes are omitted but counts follow the tree`() {
        val wardrobeA = tree(1, "Armoire A", listOf(10L to "Vide", 11L to "Occupée"))
        val wardrobeB = tree(2, "Armoire B", listOf(20L to "Vide aussi"))
        val items = listOf(item(1, name = "Pull", compartmentId = 11))

        val report = InventoryReport.build(items, listOf(wardrobeA, wardrobeB), date)

        assertEquals(2, report.wardrobeCount)
        assertEquals(3, report.zoneCount)
        assertEquals(listOf("Armoire A"), report.wardrobes.map { it.name })
        assertEquals(listOf("Occupée"), report.wardrobes.single().zones.map { it.name })
    }

    @Test
    fun `rows keep every display field`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(
                id = 7,
                name = "Pull gris",
                category = Category.SWEATER,
                brand = "Zara",
                size = "M",
                condition = ItemCondition.GREAT,
                quantity = 2,
                compartmentId = 10,
                purchasePrice = 49.9,
                purchaseCurrency = "CHF",
                askingPrice = 25.0,
                askingCurrency = "EUR",
            ),
        )

        val row = InventoryReport.build(items, listOf(wardrobe), date)
            .wardrobes.single().zones.single().rows.single()

        assertEquals(7L, row.itemId)
        assertEquals("Pull gris", row.name)
        assertEquals(Category.SWEATER, row.category)
        assertEquals("Zara", row.brand)
        assertEquals("M", row.size)
        assertEquals(ItemCondition.GREAT, row.condition)
        assertEquals(2, row.quantity)
        assertEquals(49.9, row.purchasePrice!!, 0.0)
        assertEquals("CHF", row.purchaseCurrency)
        assertEquals(25.0, row.askingPrice!!, 0.0)
        assertEquals("EUR", row.askingCurrency)
    }

    @Test
    fun `empty input produces an empty report`() {
        val report = InventoryReport.build(emptyList(), listOf(tree(1, "Armoire", listOf(10L to "Zone"))), date)

        assertTrue(report.isEmpty)
        assertEquals(0, report.ownedQuantity)
        assertTrue(report.wardrobes.isEmpty())
        assertNull(report.unplaced)
        assertTrue(report.purchaseTotals.isEmpty())
        assertTrue(report.askingTotals.isEmpty())
        assertFalse(report.hasKnownPurchaseValue)
        assertFalse(report.hasKnownAskingValue)
        assertEquals(1, report.wardrobeCount)
        assertEquals(1, report.zoneCount)
    }

    @Test
    fun `only non-owned items produce an empty report`() {
        val wardrobe = tree(1, "Armoire", listOf(10L to "Zone"))
        val items = listOf(
            item(1, name = "Vendu", status = ItemStatus.SOLD, compartmentId = 10, purchasePrice = 100.0, purchaseCurrency = "CHF"),
            item(2, name = "Donné", status = ItemStatus.GIFTED, purchasePrice = 50.0, purchaseCurrency = "CHF"),
            item(3, name = "Perdu", status = ItemStatus.LOST),
            item(4, name = "Jeté", status = ItemStatus.DISCARDED),
        )

        val report = InventoryReport.build(items, listOf(wardrobe), date)

        assertTrue(report.isEmpty)
        assertEquals(0, report.ownedQuantity)
        assertTrue(report.wardrobes.isEmpty())
        assertNull(report.unplaced)
        assertTrue(report.purchaseTotals.isEmpty())
        assertTrue(report.askingTotals.isEmpty())
    }
}
