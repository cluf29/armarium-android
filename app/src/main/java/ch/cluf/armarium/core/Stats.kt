package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.Item
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import java.time.LocalDate

data class CurrencyTotals(
    val currency: String,
    val purchaseTotal: Double,
    val askingTotal: Double,
    val soldTotal: Double,
)

data class CategoryCount(val category: Category, val count: Int)

data class SaleRecord(
    val item: Item,
    val salePrice: Double?,
    val saleCurrency: String?,
    val saleDate: String?,
    val saleChannel: String?,
)

data class DashboardStats(
    val itemCount: Int,              // number of records (all statuses)
    val ownedQuantity: Int,          // SUM(quantity) of owned + for_sale
    val ownedCount: Int,             // records with status owned
    val forSaleCount: Int,           // records with status for_sale
    val soldCount: Int,
    val giftedCount: Int,
    val lostCount: Int,
    val discardedCount: Int,
    val wardrobeCount: Int,
    val compartmentCount: Int,
    val unplacedCount: Int,          // SUM(quantity) of owned + for_sale without compartment
    val totalsByCurrency: List<CurrencyTotals>,   // sorted alphabetically by currency
    val byCategory: List<CategoryCount>,          // owned + for_sale, SUM(quantity), descending then enum order
    val sales: List<SaleRecord>,                  // status sold, saleDate DESC (nulls last) then name
    val mostWorn: List<ItemSummary>,              // owned + for_sale, wearCount > 0, top 5 (wearCount DESC, name)
    val notWornForYear: List<ItemSummary>,        // owned + for_sale, see rule below
    val totalWearCount: Int,                      // total wear rows
)

/** Pure dashboard statistics; the repository assembles the inputs. */
object Stats {
    private class Totals {
        var purchase: Double = 0.0
        var asking: Double = 0.0
        var sold: Double = 0.0
    }

    fun dashboardStats(
        items: List<ItemSummary>,
        wearCountByItem: Map<Long, Int>,
        lastWornByItem: Map<Long, String?>,
        sales: List<SaleRecord>,
        wardrobeCount: Int,
        compartmentCount: Int,
        totalWearCount: Int,
        now: LocalDate,
    ): DashboardStats {
        val active = items.filter {
            it.item.status == ItemStatus.OWNED || it.item.status == ItemStatus.FOR_SALE
        }
        val ownedQuantity = active.sumOf { it.item.quantity }
        val unplacedCount = active.filter { it.item.compartmentId == null }.sumOf { it.item.quantity }

        val totals = sortedMapOf<String, Totals>()
        for (summary in items) {
            val item = summary.item
            val purchasePrice = item.purchasePrice
            if (purchasePrice != null) {
                val currency = item.purchaseCurrency ?: Currencies.DEFAULT
                totals.getOrPut(currency) { Totals() }.purchase += purchasePrice
            }
            if (item.status == ItemStatus.OWNED || item.status == ItemStatus.FOR_SALE) {
                val askingPrice = item.askingPrice
                if (askingPrice != null) {
                    val currency = item.askingCurrency ?: Currencies.DEFAULT
                    totals.getOrPut(currency) { Totals() }.asking += askingPrice
                }
            }
            if (item.status == ItemStatus.SOLD) {
                val salePrice = item.salePrice
                if (salePrice != null) {
                    val currency = item.saleCurrency ?: Currencies.DEFAULT
                    totals.getOrPut(currency) { Totals() }.sold += salePrice
                }
            }
        }
        val totalsByCurrency = totals.map { (currency, value) ->
            CurrencyTotals(
                currency = currency,
                purchaseTotal = value.purchase,
                askingTotal = value.asking,
                soldTotal = value.sold,
            )
        }

        val categorySums = IntArray(Category.entries.size)
        for (summary in active) {
            categorySums[summary.item.category.ordinal] += summary.item.quantity
        }
        val byCategory = Category.entries
            .mapNotNull { category ->
                val count = categorySums[category.ordinal]
                if (count > 0) CategoryCount(category, count) else null
            }
            .sortedWith(compareByDescending<CategoryCount> { it.count }.thenBy { it.category.ordinal })

        val sortedSales = sales
            .filter { it.item.status == ItemStatus.SOLD }
            .sortedWith(
                Comparator<SaleRecord> { a, b ->
                    val dateA = a.saleDate
                    val dateB = b.saleDate
                    when {
                        dateA == null && dateB == null -> 0
                        dateA == null -> 1
                        dateB == null -> -1
                        else -> dateB.compareTo(dateA)
                    }
                }
                    .thenBy { Search.normalize(it.item.name) }
                    .thenBy { it.item.id },
            )

        val mostWorn = active
            .map { it to wearCountOf(it, wearCountByItem) }
            .filter { (_, count) -> count > 0 }
            .sortedWith(
                compareByDescending<Pair<ItemSummary, Int>> { it.second }
                    .thenBy { Search.normalize(it.first.item.name) }
                    .thenBy { it.first.item.id },
            )
            .take(5)
            .map { it.first }

        val cutoff = Dates.minusMonths(now, 12).toString()
        val notWornForYear = active
            .filter { summary ->
                val lastWornOn = lastWornOf(summary, lastWornByItem)
                if (lastWornOn == null) {
                    val purchaseDate = summary.item.purchaseDate
                    purchaseDate == null || purchaseDate <= cutoff
                } else {
                    lastWornOn <= cutoff
                }
            }
            .sortedWith(
                Comparator<ItemSummary> { a, b ->
                    val lastA = lastWornOf(a, lastWornByItem)
                    val lastB = lastWornOf(b, lastWornByItem)
                    when {
                        lastA == null && lastB == null -> 0
                        lastA == null -> -1
                        lastB == null -> 1
                        else -> lastA.compareTo(lastB)
                    }
                }
                    .thenBy { Search.normalize(it.item.name) }
                    .thenBy { it.item.id },
            )

        return DashboardStats(
            itemCount = items.size,
            ownedQuantity = ownedQuantity,
            ownedCount = items.count { it.item.status == ItemStatus.OWNED },
            forSaleCount = items.count { it.item.status == ItemStatus.FOR_SALE },
            soldCount = items.count { it.item.status == ItemStatus.SOLD },
            giftedCount = items.count { it.item.status == ItemStatus.GIFTED },
            lostCount = items.count { it.item.status == ItemStatus.LOST },
            discardedCount = items.count { it.item.status == ItemStatus.DISCARDED },
            wardrobeCount = wardrobeCount,
            compartmentCount = compartmentCount,
            unplacedCount = unplacedCount,
            totalsByCurrency = totalsByCurrency,
            byCategory = byCategory,
            sales = sortedSales,
            mostWorn = mostWorn,
            notWornForYear = notWornForYear,
            totalWearCount = totalWearCount,
        )
    }

    private fun wearCountOf(summary: ItemSummary, wearCountByItem: Map<Long, Int>): Int =
        wearCountByItem[summary.item.id] ?: summary.wearCount

    private fun lastWornOf(summary: ItemSummary, lastWornByItem: Map<Long, String?>): String? =
        if (lastWornByItem.containsKey(summary.item.id)) {
            lastWornByItem[summary.item.id]
        } else {
            summary.lastWornOn
        }
}
