package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.model.WardrobeTree
import java.time.LocalDate

/** A total for one currency. */
data class CurrencyAmount(
    val currency: String,
    val amount: Double,
)

/**
 * One table line: an owned garment with its stored purchase and asking prices.
 * Prices are the record values (never multiplied by [quantity]), matching the
 * dashboard statistics.
 */
data class InventoryRow(
    val itemId: Long,
    val name: String,
    val category: Category,
    val brand: String?,
    val size: String?,
    val condition: ItemCondition,
    val quantity: Int,
    val purchasePrice: Double?,
    val purchaseCurrency: String?,
    val askingPrice: Double?,
    val askingCurrency: String?,
)

/** A zone of a wardrobe (or the trailing unplaced group when [name] is null). */
data class InventoryZone(
    val name: String?,
    val quantity: Int,
    val rows: List<InventoryRow>,
    val purchaseTotals: List<CurrencyAmount>,
    val askingTotals: List<CurrencyAmount>,
)

/** A wardrobe with its non-empty zones, in the user's wardrobe order. */
data class InventoryWardrobe(
    val name: String,
    val zones: List<InventoryZone>,
) {
    val quantity: Int get() = zones.sumOf { it.quantity }
}

/**
 * Pure wardrobe inventory model used by the insurance PDF export. Only items
 * currently owned (statuses `owned` and `for_sale`) are listed; sold, gifted,
 * lost and discarded items are excluded. Prices stay empty when not recorded
 * and only recorded prices are added to the per-currency totals.
 */
data class InventoryReport(
    val generatedOn: LocalDate,
    val wardrobes: List<InventoryWardrobe>,
    val unplaced: InventoryZone?,
    val ownedQuantity: Int,
    val wardrobeCount: Int,
    val zoneCount: Int,
    val purchaseTotals: List<CurrencyAmount>,
    val askingTotals: List<CurrencyAmount>,
) {
    val isEmpty: Boolean get() = ownedQuantity == 0
    val hasKnownPurchaseValue: Boolean get() = purchaseTotals.isNotEmpty()
    val hasKnownAskingValue: Boolean get() = askingTotals.isNotEmpty()

    companion object {
        /**
         * Builds the report from the item rows and the wardrobe tree. Wardrobes
         * and zones follow the tree order; items whose compartment is absent
         * from the tree (or unset) land in the trailing [unplaced] group.
         */
        fun build(
            items: List<ItemSummary>,
            wardrobes: List<WardrobeTree>,
            date: LocalDate = LocalDate.now(),
        ): InventoryReport {
            val active = items.filter {
                it.item.status == ItemStatus.OWNED || it.item.status == ItemStatus.FOR_SALE
            }
            val zoneCount = wardrobes.sumOf { tree -> tree.compartments.size }

            val treeCompartmentIds = HashSet<Long>()
            for (tree in wardrobes) {
                for (compartment in tree.compartments) {
                    treeCompartmentIds += compartment.compartment.id
                }
            }
            val byCompartment = LinkedHashMap<Long, MutableList<ItemSummary>>()
            val unplacedItems = ArrayList<ItemSummary>()
            for (summary in active) {
                val compartmentId = summary.item.compartmentId
                if (compartmentId != null && compartmentId in treeCompartmentIds) {
                    byCompartment.getOrPut(compartmentId) { ArrayList() } += summary
                } else {
                    unplacedItems += summary
                }
            }
            if (active.isEmpty()) {
                return InventoryReport(
                    generatedOn = date,
                    wardrobes = emptyList(),
                    unplaced = null,
                    ownedQuantity = 0,
                    wardrobeCount = wardrobes.size,
                    zoneCount = zoneCount,
                    purchaseTotals = emptyList(),
                    askingTotals = emptyList(),
                )
            }

            val reportWardrobes = wardrobes.mapNotNull { tree ->
                val zones = tree.compartments.mapNotNull { compartmentWithCount ->
                    val zoneItems = byCompartment[compartmentWithCount.compartment.id]
                        ?: return@mapNotNull null
                    buildZone(compartmentWithCount.compartment.name, zoneItems)
                }
                if (zones.isEmpty()) null else InventoryWardrobe(tree.wardrobe.name, zones)
            }
            val unplaced = if (unplacedItems.isEmpty()) null else buildZone(null, unplacedItems)

            val allZones = reportWardrobes.flatMap { it.zones } + listOfNotNull(unplaced)
            return InventoryReport(
                generatedOn = date,
                wardrobes = reportWardrobes,
                unplaced = unplaced,
                ownedQuantity = active.sumOf { it.item.quantity },
                wardrobeCount = wardrobes.size,
                zoneCount = zoneCount,
                purchaseTotals = mergeTotals(allZones.map { it.purchaseTotals }),
                askingTotals = mergeTotals(allZones.map { it.askingTotals }),
            )
        }

        private fun buildZone(name: String?, zoneItems: List<ItemSummary>): InventoryZone {
            val rows = zoneItems
                .map { summary -> toRow(summary) }
                .sortedWith(
                    compareBy<InventoryRow> { Search.normalize(it.name) }
                        .thenBy { it.itemId },
                )
            val purchase = sortedMapOf<String, Double>()
            val asking = sortedMapOf<String, Double>()
            for (row in rows) {
                row.purchasePrice?.let { price ->
                    val currency = row.purchaseCurrency ?: Currencies.DEFAULT
                    purchase[currency] = (purchase[currency] ?: 0.0) + price
                }
                row.askingPrice?.let { price ->
                    val currency = row.askingCurrency ?: Currencies.DEFAULT
                    asking[currency] = (asking[currency] ?: 0.0) + price
                }
            }
            return InventoryZone(
                name = name,
                quantity = rows.sumOf { it.quantity },
                rows = rows,
                purchaseTotals = toAmounts(purchase),
                askingTotals = toAmounts(asking),
            )
        }

        private fun toRow(summary: ItemSummary): InventoryRow {
            val item = summary.item
            val purchasePrice = item.purchasePrice
            val askingPrice = item.askingPrice
            return InventoryRow(
                itemId = item.id,
                name = item.name,
                category = item.category,
                brand = item.brand,
                size = item.size,
                condition = item.condition,
                quantity = item.quantity,
                purchasePrice = purchasePrice,
                purchaseCurrency = if (purchasePrice == null) {
                    null
                } else {
                    normalizeCurrency(item.purchaseCurrency)
                },
                askingPrice = askingPrice,
                askingCurrency = if (askingPrice == null) {
                    null
                } else {
                    normalizeCurrency(item.askingCurrency)
                },
            )
        }

        private fun mergeTotals(lists: List<List<CurrencyAmount>>): List<CurrencyAmount> {
            val merged = sortedMapOf<String, Double>()
            for (totals in lists) {
                for (total in totals) {
                    merged[total.currency] = (merged[total.currency] ?: 0.0) + total.amount
                }
            }
            return toAmounts(merged)
        }

        private fun toAmounts(map: Map<String, Double>): List<CurrencyAmount> =
            map.map { (currency, amount) -> CurrencyAmount(currency, amount) }

        private fun normalizeCurrency(value: String?): String =
            Currencies.normalize(value)?.takeIf { Currencies.isValid(it) } ?: Currencies.DEFAULT
    }
}
