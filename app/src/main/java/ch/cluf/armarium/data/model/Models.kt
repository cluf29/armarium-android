package ch.cluf.armarium.data.model

import ch.cluf.armarium.core.Category
import ch.cluf.armarium.core.Seasons

/**
 * Local entity models. Every table row carries the sync-ready metadata
 * columns:
 *  - [id]: local SQLite primary key (never serialized in backups)
 *  - [uuid]: client-generated UUID v4, stable across devices and sync
 *  - [serverId]: server row id once known (always null in v1)
 *  - [version]: last server sync sequence number (0 = local only)
 *  - [deleted]: tombstone flag reserved for sync (always false in v1)
 */

enum class CompartmentKind(val wire: String) {
    HANGING("hanging"),
    SHELF("shelf"),
    DRAWER("drawer"),
    BOX("box"),
    OTHER("other");

    companion object {
        val ALL: List<CompartmentKind> = entries.toList()
        fun fromWire(value: String?): CompartmentKind? = entries.firstOrNull { it.wire == value }
    }
}

enum class ItemCondition(val wire: String) {
    NEW("new"),
    GREAT("great"),
    GOOD("good"),
    FAIR("fair"),
    TO_REPAIR("to_repair");

    companion object {
        val ALL: List<ItemCondition> = entries.toList()
        fun fromWire(value: String?): ItemCondition? = entries.firstOrNull { it.wire == value }
    }
}

enum class ItemStatus(val wire: String) {
    OWNED("owned"),
    FOR_SALE("for_sale"),
    SOLD("sold"),
    GIFTED("gifted"),
    LOST("lost"),
    DISCARDED("discarded");

    companion object {
        val ALL: List<ItemStatus> = entries.toList()
        fun fromWire(value: String?): ItemStatus? = entries.firstOrNull { it.wire == value }
    }
}

// ---------------------------------------------------------------------------
// Entities
// ---------------------------------------------------------------------------

data class Wardrobe(
    val id: Long, val uuid: String, val serverId: Long? = null, val version: Long = 0,
    val deleted: Boolean = false,
    val name: String, val location: String?, val sortOrder: Int,
    val createdAt: String, val updatedAt: String,
)

data class Compartment(
    val id: Long, val uuid: String, val serverId: Long? = null, val version: Long = 0,
    val deleted: Boolean = false,
    val wardrobeId: Long, val name: String, val kind: CompartmentKind, val sortOrder: Int,
    val createdAt: String, val updatedAt: String,
)

data class Item(
    val id: Long, val uuid: String, val serverId: Long? = null, val version: Long = 0,
    val deleted: Boolean = false,
    val name: String, val category: Category,
    val brand: String?, val size: String?, val color: String?, val material: String?,
    val condition: ItemCondition, val seasons: Int, val care: String?, val notes: String?,
    val quantity: Int, val compartmentId: Long?, val status: ItemStatus,
    val purchaseDate: String?, val purchasePrice: Double?, val purchaseCurrency: String?,
    val purchasePlace: String?,
    val askingPrice: Double?, val askingCurrency: String?,
    val saleDate: String?, val salePrice: Double?, val saleCurrency: String?, val saleChannel: String?,
    val createdAt: String, val updatedAt: String,
)

data class ItemPhoto(
    val id: Long, val uuid: String, val serverId: Long? = null, val version: Long = 0,
    val deleted: Boolean = false,
    val itemId: Long, val fileName: String, val sortOrder: Int, val createdAt: String,
)

data class Wear(
    val id: Long, val uuid: String, val serverId: Long? = null, val version: Long = 0,
    val deleted: Boolean = false,
    val itemId: Long, val wornOn: String, val createdAt: String,
)

// ---------------------------------------------------------------------------
// Inputs for repository writes
// ---------------------------------------------------------------------------

data class WardrobeInput(val name: String, val location: String? = null)

data class CompartmentInput(
    val name: String? = null,                  // blank => localized default name
    val kind: CompartmentKind = CompartmentKind.SHELF,
)

data class ItemInput(
    val name: String, val category: Category,
    val brand: String? = null, val size: String? = null, val color: String? = null,
    val material: String? = null, val condition: ItemCondition = ItemCondition.GOOD,
    val seasons: Int = Seasons.ALL, val care: String? = null, val notes: String? = null,
    val quantity: Int = 1, val compartmentId: Long? = null, val status: ItemStatus = ItemStatus.OWNED,
    val purchaseDate: String? = null, val purchasePrice: Double? = null,
    val purchaseCurrency: String? = null, val purchasePlace: String? = null,
    val askingPrice: Double? = null, val askingCurrency: String? = null,
    val saleDate: String? = null, val salePrice: Double? = null,
    val saleCurrency: String? = null, val saleChannel: String? = null,
)

// ---------------------------------------------------------------------------
// Denormalized views for the UI
// ---------------------------------------------------------------------------

data class ItemSummary(                      // list row
    val item: Item,
    val coverPhoto: String?,                   // relative path of the first photo (sort_order), else null
    val compartmentName: String?, val wardrobeId: Long?, val wardrobeName: String?,
    val wearCount: Int, val lastWornOn: String?,
)

data class ItemDetail(
    val item: Item,
    val photos: List<ItemPhoto>,               // sort_order ASC, id ASC
    val compartment: Compartment?, val wardrobe: Wardrobe?,
    val wearCount: Int, val lastWornOn: String?,
    val wears: List<Wear>,                     // worn_on DESC, id DESC
    val costPerWear: Double?,                  // purchasePrice / wearCount when both known, else null
)

data class CompartmentWithCount(val compartment: Compartment, val itemCount: Int) // itemCount = SUM(quantity)

data class WardrobeTree(val wardrobe: Wardrobe, val compartments: List<CompartmentWithCount>)
