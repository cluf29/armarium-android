package ch.cluf.armarium.data.backup

import ch.cluf.armarium.core.Category
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemStatus

/** Entity counters stored in the backup manifest. */
data class BackupCounts(
    val wardrobes: Int,
    val compartments: Int,
    val items: Int,
    val itemPhotos: Int,
    val wears: Int,
) {
    val totalEntities: Int
        get() = wardrobes + compartments + items + itemPhotos + wears
}

data class BackupManifest(
    val format: String,
    val version: Int,
    val appVersion: String,
    val createdAt: String,
    val counts: BackupCounts,
)

/**
 * Backup entities (schema v1). Local SQLite ids are never serialized:
 * references between entities use uuids only.
 */
data class BackupWardrobe(
    val uuid: String,
    val name: String,
    val location: String?,
    val sortOrder: Int,
    val createdAt: String,
    val updatedAt: String,
)

data class BackupCompartment(
    val uuid: String,
    val wardrobeUuid: String,
    val name: String,
    val kind: CompartmentKind,
    val sortOrder: Int,
    val createdAt: String,
    val updatedAt: String,
)

data class BackupItem(
    val uuid: String,
    val name: String,
    val category: Category,
    val brand: String?,
    val size: String?,
    val color: String?,
    val material: String?,
    val condition: ItemCondition,
    val seasons: Int,
    val care: String?,
    val notes: String?,
    val quantity: Int,
    val compartmentUuid: String?,
    val status: ItemStatus,
    val purchaseDate: String?,
    val purchasePrice: Double?,
    val purchaseCurrency: String?,
    val purchasePlace: String?,
    val askingPrice: Double?,
    val askingCurrency: String?,
    val saleDate: String?,
    val salePrice: Double?,
    val saleCurrency: String?,
    val saleChannel: String?,
    val createdAt: String,
    val updatedAt: String,
)

data class BackupItemPhoto(
    val uuid: String,
    val itemUuid: String,
    val fileName: String,
    val sortOrder: Int,
    val createdAt: String,
)

data class BackupWear(
    val uuid: String,
    val itemUuid: String,
    val wornOn: String,
    val createdAt: String,
)

/** Complete local snapshot serialized in `data.json`. */
data class BackupSnapshot(
    val wardrobes: List<BackupWardrobe> = emptyList(),
    val compartments: List<BackupCompartment> = emptyList(),
    val items: List<BackupItem> = emptyList(),
    val itemPhotos: List<BackupItemPhoto> = emptyList(),
    val wears: List<BackupWear> = emptyList(),
) {
    fun counts(): BackupCounts = BackupCounts(
        wardrobes = wardrobes.size,
        compartments = compartments.size,
        items = items.size,
        itemPhotos = itemPhotos.size,
        wears = wears.size,
    )
}

enum class BackupErrorReason {
    NOT_A_ZIP,
    MISSING_MANIFEST,
    MISSING_DATA,
    UNSUPPORTED_SCHEMA,
    CORRUPT_JSON,
    INVALID_DATA,
    BROKEN_REFERENCE,
    COUNTS_MISMATCH,
    TOO_LARGE,
    INVALID_PHOTO,
}

/** Validation or archive failure; [reason] lets the UI map a localized message. */
class BackupException(
    val reason: BackupErrorReason,
    val detail: String? = null,
) : Exception(if (detail == null) reason.name else "${reason.name}: $detail")
