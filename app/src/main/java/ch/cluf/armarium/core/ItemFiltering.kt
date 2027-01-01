package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary

/**
 * Filter criteria for the item list. A null field means "no constraint".
 * [unwornBefore] keeps active items (`owned` / `for_sale`) never worn since
 * the given cutoff date.
 */
data class ItemFilter(
    val status: ItemStatus? = null,
    val category: Category? = null,
    val wardrobeId: Long? = null,
    val compartmentId: Long? = null,
    val unplacedOnly: Boolean = false,
    val seasonBit: Int? = null,               // 1|2|4|8; (seasons & bit) != 0
    val brand: String? = null,                // case/accent-insensitive equality
    val size: String? = null,                 // "contains", case/accent-insensitive
    val query: String? = null,                // AND tokens over name, brand, color, material, notes, care, size, sale channel, compartment, wardrobe
    val unwornBefore: String? = null,         // cutoff YYYY-MM-DD: status owned|for_sale and (lastWornOn == null || lastWornOn <= cutoff)
)

enum class ItemSort {
    NAME,
    RECENT,
    PURCHASE_PRICE_DESC,
    ASKING_PRICE_DESC,
    WORN_LEAST,
    WORN_MOST,
}

/** Pure filtering and sorting over denormalized item summaries. */
object ItemFiltering {
    fun matches(summary: ItemSummary, filter: ItemFilter): Boolean {
        val item = summary.item
        if (filter.status != null && item.status != filter.status) return false
        if (filter.category != null && item.category != filter.category) return false
        if (filter.wardrobeId != null && summary.wardrobeId != filter.wardrobeId) return false
        if (filter.compartmentId != null && item.compartmentId != filter.compartmentId) return false
        if (filter.unplacedOnly && item.compartmentId != null) return false
        val seasonBit = filter.seasonBit
        if (seasonBit != null && !Seasons.includes(item.seasons, seasonBit)) return false
        val brand = filter.brand?.trim().orEmpty()
        if (brand.isNotEmpty() &&
            Search.normalize(item.brand.orEmpty()) != Search.normalize(brand)
        ) return false
        val size = filter.size?.trim().orEmpty()
        if (size.isNotEmpty()) {
            val needle = Search.normalize(size)
            if (!Search.normalize(item.size.orEmpty()).contains(needle)) return false
        }
        val tokens = filter.query?.let { Search.tokenize(it) }.orEmpty()
        if (tokens.isNotEmpty()) {
            val haystack = listOf(
                item.name,
                item.brand,
                item.color,
                item.material,
                item.notes,
                item.care,
                item.size,
                item.saleChannel,
                summary.compartmentName,
                summary.wardrobeName,
            )
            if (!Search.matchesAll(haystack, tokens)) return false
        }
        val cutoff = filter.unwornBefore?.trim()?.takeIf { it.isNotEmpty() }
        if (cutoff != null) {
            if (item.status != ItemStatus.OWNED && item.status != ItemStatus.FOR_SALE) return false
            val lastWornOn = summary.lastWornOn
            if (lastWornOn != null && lastWornOn > cutoff) return false
        }
        return true
    }

    fun applyFilter(items: List<ItemSummary>, filter: ItemFilter): List<ItemSummary> =
        items.filter { matches(it, filter) }

    fun applySort(items: List<ItemSummary>, sort: ItemSort): List<ItemSummary> {
        val comparator: Comparator<ItemSummary> = when (sort) {
            ItemSort.NAME -> compareBy<ItemSummary> { Search.normalize(it.item.name) }
                .thenBy { it.item.id }

            ItemSort.RECENT -> Comparator<ItemSummary> { a, b ->
                val ca = Dates.parseTimestamp(a.item.createdAt)?.toEpochMilli() ?: Long.MIN_VALUE
                val cb = Dates.parseTimestamp(b.item.createdAt)?.toEpochMilli() ?: Long.MIN_VALUE
                cb.compareTo(ca)
            }.thenByDescending { it.item.id }

            ItemSort.PURCHASE_PRICE_DESC ->
                Comparator<ItemSummary> { a, b ->
                    compareNullableDesc(a.item.purchasePrice, b.item.purchasePrice)
                }
                    .thenBy { Search.normalize(it.item.name) }
                    .thenBy { it.item.id }

            ItemSort.ASKING_PRICE_DESC ->
                Comparator<ItemSummary> { a, b ->
                    compareNullableDesc(a.item.askingPrice, b.item.askingPrice)
                }
                    .thenBy { Search.normalize(it.item.name) }
                    .thenBy { it.item.id }

            ItemSort.WORN_LEAST -> compareBy<ItemSummary> { it.wearCount }
                .thenBy { Search.normalize(it.item.name) }
                .thenBy { it.item.id }

            ItemSort.WORN_MOST -> compareByDescending<ItemSummary> { it.wearCount }
                .thenBy { Search.normalize(it.item.name) }
                .thenBy { it.item.id }
        }
        return items.sortedWith(comparator)
    }

    fun filterAndSort(
        items: List<ItemSummary>,
        filter: ItemFilter = ItemFilter(),
        sort: ItemSort = ItemSort.RECENT,
    ): List<ItemSummary> = applySort(applyFilter(items, filter), sort)

    /** Descending comparison where null values always come last. */
    private fun compareNullableDesc(a: Double?, b: Double?): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> b.compareTo(a)
    }
}

/** Top-level convenience wrappers (contract §5). */
fun applyFilter(items: List<ItemSummary>, filter: ItemFilter): List<ItemSummary> =
    ItemFiltering.applyFilter(items, filter)

fun applySort(items: List<ItemSummary>, sort: ItemSort): List<ItemSummary> =
    ItemFiltering.applySort(items, sort)

fun filterAndSort(
    items: List<ItemSummary>,
    filter: ItemFilter = ItemFilter(),
    sort: ItemSort = ItemSort.RECENT,
): List<ItemSummary> = ItemFiltering.filterAndSort(items, filter, sort)
