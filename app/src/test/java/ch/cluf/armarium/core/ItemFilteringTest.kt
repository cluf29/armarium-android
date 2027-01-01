package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemFilteringTest {

    private val pull = testSummary(
        item = testItem(
            id = 1,
            name = "Pull gris",
            category = Category.SWEATER,
            brand = "Zara",
            size = "M",
            color = "Gris",
            material = "Coton",
            seasons = Seasons.SPRING or Seasons.AUTUMN,
            care = "Lavage 30°",
            compartmentId = 10,
            status = ItemStatus.OWNED,
            purchasePrice = 40.0,
            purchaseCurrency = "CHF",
            askingPrice = 20.0,
            askingCurrency = "CHF",
            createdAt = "2027-01-02T10:00:00+00:00",
        ),
        compartmentName = "Étagère 1",
        wardrobeId = 100,
        wardrobeName = "Ma garde-robe",
        wearCount = 3,
        lastWornOn = "2026-12-01",
    )
    private val jeans = testSummary(
        item = testItem(
            id = 2,
            name = "Jean noir",
            category = Category.JEANS,
            brand = "Levi's",
            size = "32/32",
            color = "Noir",
            material = "Denim",
            seasons = Seasons.SUMMER or Seasons.WINTER,
            notes = "Acheté en solde",
            compartmentId = null,
            status = ItemStatus.FOR_SALE,
            purchasePrice = 80.0,
            purchaseCurrency = "EUR",
            askingPrice = 50.0,
            askingCurrency = "EUR",
            createdAt = "2027-01-03T10:00:00+00:00",
        ),
        wearCount = 0,
        lastWornOn = null,
    )
    private val shirt = testSummary(
        item = testItem(
            id = 3,
            name = "Chemise blanche",
            category = Category.SHIRT,
            brand = null,
            size = "L",
            color = "Blanc",
            material = null,
            seasons = Seasons.ALL,
            compartmentId = null,
            status = ItemStatus.SOLD,
            saleDate = "2026-06-15",
            salePrice = 15.0,
            saleCurrency = "CHF",
            saleChannel = "Vinted",
            createdAt = "2027-01-01T10:00:00+00:00",
        ),
        wearCount = 5,
        lastWornOn = "2026-06-15",
    )
    private val sneakers = testSummary(
        item = testItem(
            id = 4,
            name = "Baskets été",
            category = Category.SNEAKERS,
            brand = "Nike",
            size = "42",
            color = "Blanc",
            material = "Cuir",
            seasons = Seasons.SPRING or Seasons.SUMMER,
            compartmentId = 20,
            status = ItemStatus.OWNED,
            purchasePrice = 120.0,
            purchaseCurrency = "CHF",
            createdAt = "2027-01-04T10:00:00+00:00",
        ),
        compartmentName = "Penderie",
        wardrobeId = 100,
        wardrobeName = "Ma garde-robe",
        wearCount = 1,
        lastWornOn = "2026-11-20",
    )
    private val all = listOf(pull, jeans, shirt, sneakers)

    private fun ids(items: List<ItemSummary>): List<Long> = items.map { it.item.id }

    @Test
    fun `filter by status and category`() {
        assertEquals(listOf(1L, 4L), ids(ItemFiltering.applyFilter(all, ItemFilter(status = ItemStatus.OWNED))))
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(status = ItemStatus.FOR_SALE))))
        assertEquals(listOf(3L), ids(ItemFiltering.applyFilter(all, ItemFilter(category = Category.SHIRT))))
        assertEquals(
            emptyList<Long>(),
            ids(ItemFiltering.applyFilter(all, ItemFilter(category = Category.SHIRT, status = ItemStatus.OWNED))),
        )
    }

    @Test
    fun `filter by wardrobe and compartment`() {
        assertEquals(listOf(1L, 4L), ids(ItemFiltering.applyFilter(all, ItemFilter(wardrobeId = 100L))))
        assertEquals(emptyList<Long>(), ids(ItemFiltering.applyFilter(all, ItemFilter(wardrobeId = 200L))))
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(compartmentId = 10L))))
        assertEquals(listOf(4L), ids(ItemFiltering.applyFilter(all, ItemFilter(compartmentId = 20L))))
    }

    @Test
    fun `unplacedOnly keeps items without compartment`() {
        assertEquals(listOf(2L, 3L), ids(ItemFiltering.applyFilter(all, ItemFilter(unplacedOnly = true))))
    }

    @Test
    fun `seasonBit matches any item including that season`() {
        assertEquals(
            listOf(1L, 3L, 4L),
            ids(ItemFiltering.applyFilter(all, ItemFilter(seasonBit = Seasons.SPRING))),
        )
        assertEquals(
            listOf(2L, 3L),
            ids(ItemFiltering.applyFilter(all, ItemFilter(seasonBit = Seasons.WINTER))),
        )
        assertEquals(
            listOf(2L, 3L, 4L),
            ids(ItemFiltering.applyFilter(all, ItemFilter(seasonBit = Seasons.SUMMER))),
        )
    }

    @Test
    fun `brand filter is case and accent insensitive equality`() {
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(brand = " zara "))))
        assertEquals(emptyList<Long>(), ids(ItemFiltering.applyFilter(all, ItemFilter(brand = "zar"))))
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(brand = "LEVI'S"))))
        assertEquals(all, ItemFiltering.applyFilter(all, ItemFilter(brand = "  ")))
        val accented = testSummary(item = testItem(id = 9, name = "Chapeau", brand = "Édition"))
        assertEquals(
            listOf(9L),
            ids(ItemFiltering.applyFilter(listOf(accented), ItemFilter(brand = "edition"))),
        )
    }

    @Test
    fun `size filter is normalized contains`() {
        assertEquals(listOf(4L), ids(ItemFiltering.applyFilter(all, ItemFilter(size = "42"))))
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(size = "32"))))
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(size = "m"))))
        assertEquals(emptyList<Long>(), ids(ItemFiltering.applyFilter(all, ItemFilter(size = "XXL"))))
    }

    @Test
    fun `query tokens apply to all searchable fields with AND semantics`() {
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "gris zara"))))
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "noir levi"))))
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "coton"))))
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "lavage"))))
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "solde"))))
        assertEquals(listOf(3L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "vinted"))))
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "etagere"))))
        assertEquals(listOf(1L, 4L), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "garde-robe"))))
        assertEquals(emptyList<Long>(), ids(ItemFiltering.applyFilter(all, ItemFilter(query = "pull noir"))))
        assertEquals(all, ItemFiltering.applyFilter(all, ItemFilter(query = "   ")))
    }

    @Test
    fun `unwornBefore keeps active items not worn since the cutoff`() {
        val onion = testSummary(
            item = testItem(id = 5, name = "Onion", status = ItemStatus.OWNED),
        )
        // jeans: for_sale with lastWornOn null -> always included.
        assertEquals(listOf(2L), ids(ItemFiltering.applyFilter(all, ItemFilter(unwornBefore = "2026-01-01"))))
        // pull lastWornOn 2026-12-01 equals the cutoff -> included (inclusive).
        assertEquals(
            listOf(1L, 2L, 4L),
            ids(ItemFiltering.applyFilter(all, ItemFilter(unwornBefore = "2026-12-01"))),
        )
        // sold items are excluded even when worn long ago.
        assertEquals(
            listOf(1L, 2L, 4L),
            ids(ItemFiltering.applyFilter(all, ItemFilter(unwornBefore = "2027-01-01"))),
        )
        assertEquals(
            listOf(5L),
            ids(ItemFiltering.applyFilter(listOf(onion), ItemFilter(unwornBefore = "2027-01-01"))),
        )
    }

    @Test
    fun `filters combine together`() {
        val filter = ItemFilter(
            status = ItemStatus.OWNED,
            seasonBit = Seasons.SPRING,
            query = "pull",
            brand = "zara",
        )
        assertEquals(listOf(1L), ids(ItemFiltering.applyFilter(all, filter)))
        assertEquals(
            emptyList<Long>(),
            ids(ItemFiltering.applyFilter(all, filter.copy(size = "42"))),
        )
    }

    @Test
    fun `sort by name ignores case and accents`() {
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(ItemFiltering.applySort(all, ItemSort.NAME)))
        val accented = listOf(
            testSummary(item = testItem(id = 1, name = "Écharpe")),
            testSummary(item = testItem(id = 2, name = "Eclair")),
            testSummary(item = testItem(id = 3, name = "écharpe")),
        )
        // Normalized: "echarpe" (1), "eclair" (2), "echarpe" (3); h < l so
        // both accented variants come before "Eclair", tie broken by id.
        assertEquals(listOf(1L, 3L, 2L), ids(ItemFiltering.applySort(accented, ItemSort.NAME)))
    }

    @Test
    fun `sort recent orders by creation time then descending id`() {
        assertEquals(listOf(4L, 2L, 1L, 3L), ids(ItemFiltering.applySort(all, ItemSort.RECENT)))
        val tied = listOf(
            testSummary(item = testItem(id = 10, createdAt = "2027-01-05T10:00:00+00:00")),
            testSummary(item = testItem(id = 11, createdAt = "2027-01-05T10:00:00+00:00")),
        )
        assertEquals(listOf(11L, 10L), ids(ItemFiltering.applySort(tied, ItemSort.RECENT)))
        val offsets = listOf(
            testSummary(item = testItem(id = 1, createdAt = "2027-01-05T10:00:00+02:00")),
            testSummary(item = testItem(id = 2, createdAt = "2027-01-05T09:00:00+00:00")),
        )
        assertEquals(listOf(2L, 1L), ids(ItemFiltering.applySort(offsets, ItemSort.RECENT)))
    }

    @Test
    fun `sort by purchase price descending puts nulls last`() {
        assertEquals(
            listOf(4L, 2L, 1L, 3L),
            ids(ItemFiltering.applySort(all, ItemSort.PURCHASE_PRICE_DESC)),
        )
    }

    @Test
    fun `sort by asking price descending puts nulls last and uses name tie break`() {
        assertEquals(
            listOf(2L, 1L, 4L, 3L),
            ids(ItemFiltering.applySort(all, ItemSort.ASKING_PRICE_DESC)),
        )
    }

    @Test
    fun `sort by wear count uses name tie break`() {
        assertEquals(listOf(2L, 4L, 1L, 3L), ids(ItemFiltering.applySort(all, ItemSort.WORN_LEAST)))
        assertEquals(listOf(3L, 1L, 4L, 2L), ids(ItemFiltering.applySort(all, ItemSort.WORN_MOST)))
        val tied = listOf(
            testSummary(item = testItem(id = 1, name = "Zèbre"), wearCount = 2),
            testSummary(item = testItem(id = 2, name = "Abeille"), wearCount = 2),
        )
        assertEquals(listOf(2L, 1L), ids(ItemFiltering.applySort(tied, ItemSort.WORN_LEAST)))
        assertEquals(listOf(2L, 1L), ids(ItemFiltering.applySort(tied, ItemSort.WORN_MOST)))
    }

    @Test
    fun `filterAndSort combines filtering and sorting`() {
        val filter = ItemFilter(status = ItemStatus.OWNED, seasonBit = Seasons.SPRING)
        assertEquals(listOf(4L, 1L), ids(ItemFiltering.filterAndSort(all, filter, ItemSort.NAME)))
        assertEquals(
            listOf(1L, 4L),
            ids(ItemFiltering.filterAndSort(all, filter, ItemSort.ASKING_PRICE_DESC)),
        )
        assertTrue(ItemFiltering.filterAndSort(all).size == all.size)
    }

    @Test
    fun `top level wrappers delegate to ItemFiltering`() {
        assertEquals(listOf(2L, 3L), ids(applyFilter(all, ItemFilter(unplacedOnly = true))))
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(applySort(all, ItemSort.NAME)))
        assertEquals(listOf(3L), ids(filterAndSort(all, ItemFilter(category = Category.SHIRT), ItemSort.NAME)))
    }
}
