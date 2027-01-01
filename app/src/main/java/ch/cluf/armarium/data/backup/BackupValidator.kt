package ch.cluf.armarium.data.backup

import ch.cluf.armarium.core.Currencies
import ch.cluf.armarium.core.Dates
import ch.cluf.armarium.core.Validation
import ch.cluf.armarium.core.ValidationException

/**
 * Structural, referential and field-level validation of a decoded backup.
 * Pure JVM logic, run before any database or photo mutation.
 */
object BackupValidator {

    const val MAX_WARDROBES = 100
    const val MAX_COMPARTMENTS = 5_000
    const val MAX_ITEMS = 200_000
    const val MAX_ITEM_PHOTOS = 500_000
    const val MAX_WEARS = 2_000_000
    const val MAX_PHOTO_PATH_LENGTH = 240

    private const val PHOTO_ROOT_PREFIX = "items/"

    fun validate(
        snapshot: BackupSnapshot,
        manifest: BackupManifest,
        actualPhotoPaths: List<String>? = null,
    ) {
        if (manifest.format != BackupJson.FORMAT) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "unsupported format '${manifest.format}'")
        }
        if (manifest.version != BackupJson.VERSION) {
            throw BackupException(BackupErrorReason.UNSUPPORTED_SCHEMA, manifest.version.toString())
        }
        if (manifest.appVersion.isBlank()) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "blank appVersion")
        }
        if (!Dates.isTimestamp(manifest.createdAt)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid createdAt '${manifest.createdAt}'")
        }
        checkLimits(snapshot)
        checkUuids(snapshot)
        checkFields(snapshot)
        checkReferences(snapshot)
        checkUniqueness(snapshot)
        val expected = snapshot.counts()
        if (expected != manifest.counts) {
            throw BackupException(
                BackupErrorReason.COUNTS_MISMATCH,
                "manifest ${manifest.counts} != data $expected",
            )
        }
        checkPhotos(snapshot, actualPhotoPaths)
    }

    private fun checkLimits(snapshot: BackupSnapshot) {
        checkLimit("wardrobes", snapshot.wardrobes.size, MAX_WARDROBES)
        checkLimit("compartments", snapshot.compartments.size, MAX_COMPARTMENTS)
        checkLimit("items", snapshot.items.size, MAX_ITEMS)
        checkLimit("itemPhotos", snapshot.itemPhotos.size, MAX_ITEM_PHOTOS)
        checkLimit("wears", snapshot.wears.size, MAX_WEARS)
    }

    private fun checkLimit(label: String, count: Int, max: Int) {
        if (count > max) {
            throw BackupException(BackupErrorReason.TOO_LARGE, "$label: $count > $max")
        }
    }

    private fun checkUuids(snapshot: BackupSnapshot) {
        checkUniqueUuids("wardrobe", snapshot.wardrobes.map { it.uuid })
        checkUniqueUuids("compartment", snapshot.compartments.map { it.uuid })
        checkUniqueUuids("item", snapshot.items.map { it.uuid })
        checkUniqueUuids("itemPhoto", snapshot.itemPhotos.map { it.uuid })
        checkUniqueUuids("wear", snapshot.wears.map { it.uuid })
    }

    private fun checkUniqueUuids(label: String, uuids: List<String>) {
        val seen = HashSet<String>()
        for (uuid in uuids) {
            if (uuid.isBlank()) {
                throw BackupException(BackupErrorReason.INVALID_DATA, "blank $label uuid")
            }
            if (!seen.add(uuid)) {
                throw BackupException(BackupErrorReason.INVALID_DATA, "duplicate $label uuid $uuid")
            }
        }
    }

    private fun checkFields(snapshot: BackupSnapshot) {
        for (wardrobe in snapshot.wardrobes) {
            validation {
                Validation.requireName(wardrobe.name, "wardrobe.name", Validation.SHORT_TEXT_MAX)
                Validation.optionalText(wardrobe.location, "wardrobe.location", Validation.SHORT_TEXT_MAX)
            }
            checkTimestamp(wardrobe.createdAt, "wardrobe ${wardrobe.uuid} createdAt")
            checkTimestamp(wardrobe.updatedAt, "wardrobe ${wardrobe.uuid} updatedAt")
        }
        for (compartment in snapshot.compartments) {
            validation {
                Validation.requireName(compartment.name, "compartment.name", Validation.SHORT_TEXT_MAX)
            }
            checkTimestamp(compartment.createdAt, "compartment ${compartment.uuid} createdAt")
            checkTimestamp(compartment.updatedAt, "compartment ${compartment.uuid} updatedAt")
        }
        for (item in snapshot.items) {
            validation {
                Validation.requireName(item.name, "item.name", Validation.NAME_MAX)
                Validation.checkLength(item.brand, "brand", Validation.SHORT_TEXT_MAX)
                Validation.checkLength(item.color, "color", Validation.SHORT_TEXT_MAX)
                Validation.checkLength(item.material, "material", Validation.SHORT_TEXT_MAX)
                Validation.checkLength(item.size, "size", Validation.SIZE_MAX)
                Validation.checkLength(item.care, "care", Validation.CARE_MAX)
                Validation.checkLength(item.notes, "notes", Validation.NOTES_MAX)
                Validation.checkLength(item.purchasePlace, "purchasePlace", Validation.SHORT_TEXT_MAX)
                Validation.checkLength(item.saleChannel, "saleChannel", Validation.SHORT_TEXT_MAX)
                Validation.checkQuantity(item.quantity)
                Validation.checkSeasons(item.seasons)
                Validation.checkPrice(item.purchasePrice, "purchasePrice")
                Validation.checkPrice(item.askingPrice, "askingPrice")
                Validation.checkPrice(item.salePrice, "salePrice")
            }
            checkDate(item.purchaseDate, "item ${item.uuid} purchaseDate")
            checkDate(item.saleDate, "item ${item.uuid} saleDate")
            checkCurrency(item.purchasePrice, item.purchaseCurrency, "item ${item.uuid} purchaseCurrency")
            checkCurrency(item.askingPrice, item.askingCurrency, "item ${item.uuid} askingCurrency")
            checkCurrency(item.salePrice, item.saleCurrency, "item ${item.uuid} saleCurrency")
            checkTimestamp(item.createdAt, "item ${item.uuid} createdAt")
            checkTimestamp(item.updatedAt, "item ${item.uuid} updatedAt")
        }
        for (photo in snapshot.itemPhotos) {
            checkTimestamp(photo.createdAt, "itemPhoto ${photo.uuid} createdAt")
        }
        for (wear in snapshot.wears) {
            if (!Dates.isValidDate(wear.wornOn)) {
                throw BackupException(BackupErrorReason.INVALID_DATA, "invalid wear ${wear.uuid} wornOn '${wear.wornOn}'")
            }
            checkTimestamp(wear.createdAt, "wear ${wear.uuid} createdAt")
        }
    }

    private fun checkReferences(snapshot: BackupSnapshot) {
        val wardrobeUuids = snapshot.wardrobes.mapTo(HashSet()) { it.uuid }
        val compartmentUuids = snapshot.compartments.mapTo(HashSet()) { it.uuid }
        val itemUuids = snapshot.items.mapTo(HashSet()) { it.uuid }

        for (compartment in snapshot.compartments) {
            if (compartment.wardrobeUuid !in wardrobeUuids) {
                broken("compartment ${compartment.uuid} -> wardrobe ${compartment.wardrobeUuid}")
            }
        }
        for (item in snapshot.items) {
            val compartmentUuid = item.compartmentUuid
            if (compartmentUuid != null && compartmentUuid !in compartmentUuids) {
                broken("item ${item.uuid} -> compartment $compartmentUuid")
            }
        }
        for (photo in snapshot.itemPhotos) {
            if (photo.itemUuid !in itemUuids) {
                broken("itemPhoto ${photo.uuid} -> item ${photo.itemUuid}")
            }
        }
        for (wear in snapshot.wears) {
            if (wear.itemUuid !in itemUuids) {
                broken("wear ${wear.uuid} -> item ${wear.itemUuid}")
            }
        }
    }

    private fun checkUniqueness(snapshot: BackupSnapshot) {
        val wearKeys = HashSet<Pair<String, String>>()
        for (wear in snapshot.wears) {
            if (!wearKeys.add(wear.itemUuid to wear.wornOn)) {
                throw BackupException(
                    BackupErrorReason.INVALID_DATA,
                    "duplicate wear ${wear.itemUuid} on ${wear.wornOn}",
                )
            }
        }
    }

    /** Declared photo paths (from `itemPhotos.fileName`) must match the zip entries exactly. */
    private fun checkPhotos(snapshot: BackupSnapshot, actual: List<String>?) {
        val declaredSet = HashSet<String>()
        for (photo in snapshot.itemPhotos) {
            val path = photo.fileName
            if (!isValidPhotoPath(path)) {
                throw BackupException(BackupErrorReason.INVALID_PHOTO, "invalid photo path '$path'")
            }
            if (!declaredSet.add(path)) {
                throw BackupException(BackupErrorReason.INVALID_PHOTO, "duplicate photo '$path'")
            }
        }
        if (actual != null) {
            val actualSet = HashSet<String>()
            for (path in actual) {
                if (!isValidPhotoPath(path)) {
                    throw BackupException(BackupErrorReason.INVALID_PHOTO, "invalid photo path '$path'")
                }
                if (!actualSet.add(path)) {
                    throw BackupException(BackupErrorReason.INVALID_PHOTO, "duplicate photo '$path'")
                }
            }
            if (actualSet != declaredSet) {
                val missing = declaredSet - actualSet
                val extra = actualSet - declaredSet
                throw BackupException(
                    BackupErrorReason.INVALID_PHOTO,
                    "photos mismatch (missing=$missing, extra=$extra)",
                )
            }
        }
    }

    /** A photo path is a safe relative JPEG path under `items/<itemUuid>/`. */
    fun isValidPhotoPath(path: String): Boolean {
        if (path.isBlank() || path.length > MAX_PHOTO_PATH_LENGTH) return false
        if (path.startsWith("/") || path.contains('\\') || path.contains('\u0000')) return false
        if (!path.startsWith(PHOTO_ROOT_PREFIX)) return false
        val segments = path.split('/')
        if (segments.size < 3) return false
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return false
        return true
    }

    private inline fun validation(block: () -> Unit) {
        try {
            block()
        } catch (e: ValidationException) {
            throw BackupException(BackupErrorReason.INVALID_DATA, e.message)
        }
    }

    private fun checkDate(value: String?, label: String) {
        if (value != null && !Dates.isValidDate(value)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $label '$value'")
        }
    }

    private fun checkTimestamp(value: String, label: String) {
        if (!Dates.isTimestamp(value)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $label '$value'")
        }
    }

    private fun checkCurrency(price: Double?, currency: String?, label: String) {
        if (currency != null && (!Currencies.isValid(currency) || currency != Currencies.normalize(currency))) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $label '$currency'")
        }
        if (price != null && currency == null) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "missing $label for amount")
        }
    }

    private fun broken(detail: String): Nothing =
        throw BackupException(BackupErrorReason.BROKEN_REFERENCE, detail)
}
