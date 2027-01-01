package ch.cluf.armarium.data.backup

import ch.cluf.armarium.core.Category
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemStatus
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Pure JSON codec for the backup schema v1 (`manifest.json` and `data.json`).
 * Only local entity data is written: no SQLite ids, no sync metadata, no
 * preferences. References between entities use uuids.
 */
object BackupJson {

    const val FORMAT = "armarium-backup"
    const val VERSION = 1

    // -----------------------------------------------------------------------
    // Encoding
    // -----------------------------------------------------------------------

    fun encode(snapshot: BackupSnapshot): String {
        val root = JSONObject()
        root.put("wardrobes", JSONArray().apply { snapshot.wardrobes.forEach { put(wardrobeJson(it)) } })
        root.put("compartments", JSONArray().apply { snapshot.compartments.forEach { put(compartmentJson(it)) } })
        root.put("items", JSONArray().apply { snapshot.items.forEach { put(itemJson(it)) } })
        root.put("itemPhotos", JSONArray().apply { snapshot.itemPhotos.forEach { put(itemPhotoJson(it)) } })
        root.put("wears", JSONArray().apply { snapshot.wears.forEach { put(wearJson(it)) } })
        return root.toString()
    }

    fun encodeManifest(manifest: BackupManifest): String {
        val counts = JSONObject().apply {
            put("wardrobes", manifest.counts.wardrobes)
            put("compartments", manifest.counts.compartments)
            put("items", manifest.counts.items)
            put("itemPhotos", manifest.counts.itemPhotos)
            put("wears", manifest.counts.wears)
        }
        return JSONObject().apply {
            put("format", manifest.format)
            put("version", manifest.version)
            put("appVersion", manifest.appVersion)
            put("createdAt", manifest.createdAt)
            put("counts", counts)
        }.toString()
    }

    private fun wardrobeJson(wardrobe: BackupWardrobe): JSONObject = JSONObject().apply {
        put("uuid", wardrobe.uuid)
        put("name", wardrobe.name)
        putStringOrNull("location", wardrobe.location)
        put("sortOrder", wardrobe.sortOrder)
        put("createdAt", wardrobe.createdAt)
        put("updatedAt", wardrobe.updatedAt)
    }

    private fun compartmentJson(compartment: BackupCompartment): JSONObject = JSONObject().apply {
        put("uuid", compartment.uuid)
        put("wardrobeUuid", compartment.wardrobeUuid)
        put("name", compartment.name)
        put("kind", compartment.kind.wire)
        put("sortOrder", compartment.sortOrder)
        put("createdAt", compartment.createdAt)
        put("updatedAt", compartment.updatedAt)
    }

    private fun itemJson(item: BackupItem): JSONObject = JSONObject().apply {
        put("uuid", item.uuid)
        put("name", item.name)
        put("category", item.category.wire)
        putStringOrNull("brand", item.brand)
        putStringOrNull("size", item.size)
        putStringOrNull("color", item.color)
        putStringOrNull("material", item.material)
        put("condition", item.condition.wire)
        put("seasons", item.seasons)
        putStringOrNull("care", item.care)
        putStringOrNull("notes", item.notes)
        put("quantity", item.quantity)
        putStringOrNull("compartmentUuid", item.compartmentUuid)
        put("status", item.status.wire)
        putStringOrNull("purchaseDate", item.purchaseDate)
        putDoubleOrNull("purchasePrice", item.purchasePrice)
        putStringOrNull("purchaseCurrency", item.purchaseCurrency)
        putStringOrNull("purchasePlace", item.purchasePlace)
        putDoubleOrNull("askingPrice", item.askingPrice)
        putStringOrNull("askingCurrency", item.askingCurrency)
        putStringOrNull("saleDate", item.saleDate)
        putDoubleOrNull("salePrice", item.salePrice)
        putStringOrNull("saleCurrency", item.saleCurrency)
        putStringOrNull("saleChannel", item.saleChannel)
        put("createdAt", item.createdAt)
        put("updatedAt", item.updatedAt)
    }

    private fun itemPhotoJson(photo: BackupItemPhoto): JSONObject = JSONObject().apply {
        put("uuid", photo.uuid)
        put("itemUuid", photo.itemUuid)
        put("fileName", photo.fileName)
        put("sortOrder", photo.sortOrder)
        put("createdAt", photo.createdAt)
    }

    private fun wearJson(wear: BackupWear): JSONObject = JSONObject().apply {
        put("uuid", wear.uuid)
        put("itemUuid", wear.itemUuid)
        put("wornOn", wear.wornOn)
        put("createdAt", wear.createdAt)
    }

    private fun JSONObject.putStringOrNull(key: String, value: String?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.putDoubleOrNull(key: String, value: Double?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    // -----------------------------------------------------------------------
    // Decoding
    // -----------------------------------------------------------------------

    fun decode(json: String): BackupSnapshot = try {
        decodeRoot(JSONObject(json))
    } catch (e: BackupException) {
        throw e
    } catch (e: JSONException) {
        throw BackupException(BackupErrorReason.CORRUPT_JSON, e.message)
    } catch (e: IllegalArgumentException) {
        throw BackupException(BackupErrorReason.INVALID_DATA, e.message)
    }

    fun decodeManifest(json: String): BackupManifest = try {
        decodeManifestRoot(JSONObject(json))
    } catch (e: BackupException) {
        throw e
    } catch (e: JSONException) {
        throw BackupException(BackupErrorReason.CORRUPT_JSON, e.message)
    } catch (e: IllegalArgumentException) {
        throw BackupException(BackupErrorReason.INVALID_DATA, e.message)
    }

    private fun decodeRoot(root: JSONObject): BackupSnapshot = BackupSnapshot(
        wardrobes = root.requireArray("wardrobes").objects().map(::decodeWardrobe),
        compartments = root.requireArray("compartments").objects().map(::decodeCompartment),
        items = root.requireArray("items").objects().map(::decodeItem),
        itemPhotos = root.requireArray("itemPhotos").objects().map(::decodeItemPhoto),
        wears = root.requireArray("wears").objects().map(::decodeWear),
    )

    private fun decodeManifestRoot(root: JSONObject): BackupManifest {
        val format = root.requireString("format")
        if (format != FORMAT) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "unsupported format '$format'")
        }
        val version = root.requireInt("version")
        if (version != VERSION) {
            throw BackupException(BackupErrorReason.UNSUPPORTED_SCHEMA, version.toString())
        }
        val appVersion = root.requireString("appVersion")
        val createdAt = root.requireString("createdAt")
        val counts = root.requireObject("counts")
        return BackupManifest(
            format = format,
            version = version,
            appVersion = appVersion,
            createdAt = createdAt,
            counts = BackupCounts(
                wardrobes = counts.requireNonNegativeInt("wardrobes"),
                compartments = counts.requireNonNegativeInt("compartments"),
                items = counts.requireNonNegativeInt("items"),
                itemPhotos = counts.requireNonNegativeInt("itemPhotos"),
                wears = counts.requireNonNegativeInt("wears"),
            ),
        )
    }

    private fun decodeWardrobe(obj: JSONObject): BackupWardrobe = BackupWardrobe(
        uuid = obj.requireString("uuid"),
        name = obj.requireString("name"),
        location = obj.optNullableString("location"),
        sortOrder = obj.requireInt("sortOrder"),
        createdAt = obj.requireString("createdAt"),
        updatedAt = obj.requireString("updatedAt"),
    )

    private fun decodeCompartment(obj: JSONObject): BackupCompartment {
        val kindWire = obj.requireString("kind")
        val kind = CompartmentKind.fromWire(kindWire)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid compartment kind '$kindWire'")
        return BackupCompartment(
            uuid = obj.requireString("uuid"),
            wardrobeUuid = obj.requireString("wardrobeUuid"),
            name = obj.requireString("name"),
            kind = kind,
            sortOrder = obj.requireInt("sortOrder"),
            createdAt = obj.requireString("createdAt"),
            updatedAt = obj.requireString("updatedAt"),
        )
    }

    private fun decodeItem(obj: JSONObject): BackupItem {
        val categoryWire = obj.requireString("category")
        val category = Category.fromWire(categoryWire)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid category '$categoryWire'")
        val conditionWire = obj.requireString("condition")
        val condition = ItemCondition.fromWire(conditionWire)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid condition '$conditionWire'")
        val statusWire = obj.requireString("status")
        val status = ItemStatus.fromWire(statusWire)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid status '$statusWire'")
        return BackupItem(
            uuid = obj.requireString("uuid"),
            name = obj.requireString("name"),
            category = category,
            brand = obj.optNullableString("brand"),
            size = obj.optNullableString("size"),
            color = obj.optNullableString("color"),
            material = obj.optNullableString("material"),
            condition = condition,
            seasons = obj.requireInt("seasons"),
            care = obj.optNullableString("care"),
            notes = obj.optNullableString("notes"),
            quantity = obj.requireInt("quantity"),
            compartmentUuid = obj.optNullableString("compartmentUuid"),
            status = status,
            purchaseDate = obj.optNullableString("purchaseDate"),
            purchasePrice = obj.optNullableDouble("purchasePrice"),
            purchaseCurrency = obj.optNullableString("purchaseCurrency"),
            purchasePlace = obj.optNullableString("purchasePlace"),
            askingPrice = obj.optNullableDouble("askingPrice"),
            askingCurrency = obj.optNullableString("askingCurrency"),
            saleDate = obj.optNullableString("saleDate"),
            salePrice = obj.optNullableDouble("salePrice"),
            saleCurrency = obj.optNullableString("saleCurrency"),
            saleChannel = obj.optNullableString("saleChannel"),
            createdAt = obj.requireString("createdAt"),
            updatedAt = obj.requireString("updatedAt"),
        )
    }

    private fun decodeItemPhoto(obj: JSONObject): BackupItemPhoto = BackupItemPhoto(
        uuid = obj.requireString("uuid"),
        itemUuid = obj.requireString("itemUuid"),
        fileName = obj.requireString("fileName"),
        sortOrder = obj.requireInt("sortOrder"),
        createdAt = obj.requireString("createdAt"),
    )

    private fun decodeWear(obj: JSONObject): BackupWear = BackupWear(
        uuid = obj.requireString("uuid"),
        itemUuid = obj.requireString("itemUuid"),
        wornOn = obj.requireString("wornOn"),
        createdAt = obj.requireString("createdAt"),
    )

    // -----------------------------------------------------------------------
    // JSON helpers
    // -----------------------------------------------------------------------

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { index ->
        optJSONObject(index) ?: throw BackupException(
            BackupErrorReason.INVALID_DATA,
            "expected object at index $index",
        )
    }

    private fun JSONObject.requireObject(key: String): JSONObject {
        if (isNull(key)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "missing $key")
        }
        return optJSONObject(key)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
    }

    private fun JSONObject.requireArray(key: String): JSONArray {
        if (isNull(key)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "missing $key")
        }
        return optJSONArray(key)
            ?: throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
    }

    private fun JSONObject.requireString(key: String): String {
        if (isNull(key)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "missing $key")
        }
        val value = opt(key)
        if (value is String) return value
        throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
    }

    private fun JSONObject.requireInt(key: String): Int {
        if (isNull(key)) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "missing $key")
        }
        return try {
            getInt(key)
        } catch (e: JSONException) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
        }
    }

    private fun JSONObject.requireNonNegativeInt(key: String): Int {
        val value = requireInt(key)
        if (value < 0) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "negative $key")
        }
        return value
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        val value = opt(key)
        if (value is String) return value
        throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (isNull(key)) return null
        return try {
            getDouble(key)
        } catch (e: JSONException) {
            throw BackupException(BackupErrorReason.INVALID_DATA, "invalid $key")
        }
    }
}
