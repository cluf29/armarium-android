package ch.cluf.armarium.data.db

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import ch.cluf.armarium.core.Category
import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.Item
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemPhoto
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.data.model.Wear

internal inline fun <T> SQLiteDatabase.queryList(
    sql: String,
    args: Array<String>? = null,
    map: (Cursor) -> T,
): List<T> {
    val cursor = rawQuery(sql, args)
    cursor.use { c ->
        val result = ArrayList<T>(c.count)
        while (c.moveToNext()) result.add(map(c))
        return result
    }
}

internal inline fun <T> SQLiteDatabase.queryFirst(
    sql: String,
    args: Array<String>? = null,
    map: (Cursor) -> T,
): T? {
    val cursor = rawQuery(sql, args)
    cursor.use { c ->
        return if (c.moveToFirst()) map(c) else null
    }
}

internal fun SQLiteDatabase.count(table: String, selection: String? = null, args: Array<String>? = null): Int {
    val where = if (selection.isNullOrBlank()) "" else " WHERE $selection"
    val cursor = rawQuery("SELECT COUNT(*) FROM $table$where", args)
    cursor.use { c ->
        return if (c.moveToFirst()) c.getInt(0) else 0
    }
}

internal fun Cursor.toWardrobe(): Wardrobe = Wardrobe(
    id = getLong(getColumnIndexOrThrow("id")),
    uuid = getString(getColumnIndexOrThrow("uuid")),
    serverId = longOrNull("server_id"),
    version = getLong(getColumnIndexOrThrow("version")),
    deleted = (intOrNull("deleted") ?: 0) != 0,
    name = getString(getColumnIndexOrThrow("name")),
    location = stringOrNull("location"),
    sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
    createdAt = getString(getColumnIndexOrThrow("created_at")),
    updatedAt = getString(getColumnIndexOrThrow("updated_at")),
)

internal fun Cursor.toCompartment(): Compartment {
    val kindWire = getString(getColumnIndexOrThrow("kind"))
    val kind = CompartmentKind.fromWire(kindWire) ?: error("Invalid compartment kind '$kindWire'")
    return Compartment(
        id = getLong(getColumnIndexOrThrow("id")),
        uuid = getString(getColumnIndexOrThrow("uuid")),
        serverId = longOrNull("server_id"),
        version = getLong(getColumnIndexOrThrow("version")),
        deleted = (intOrNull("deleted") ?: 0) != 0,
        wardrobeId = getLong(getColumnIndexOrThrow("wardrobe_id")),
        name = getString(getColumnIndexOrThrow("name")),
        kind = kind,
        sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
        createdAt = getString(getColumnIndexOrThrow("created_at")),
        updatedAt = getString(getColumnIndexOrThrow("updated_at")),
    )
}

internal fun Cursor.toItem(): Item {
    val categoryWire = getString(getColumnIndexOrThrow("category"))
    val category = Category.fromWire(categoryWire) ?: error("Invalid item category '$categoryWire'")
    val conditionWire = getString(getColumnIndexOrThrow("condition"))
    val condition = ItemCondition.fromWire(conditionWire) ?: error("Invalid item condition '$conditionWire'")
    val statusWire = getString(getColumnIndexOrThrow("status"))
    val status = ItemStatus.fromWire(statusWire) ?: error("Invalid item status '$statusWire'")
    return Item(
        id = getLong(getColumnIndexOrThrow("id")),
        uuid = getString(getColumnIndexOrThrow("uuid")),
        serverId = longOrNull("server_id"),
        version = getLong(getColumnIndexOrThrow("version")),
        deleted = (intOrNull("deleted") ?: 0) != 0,
        name = getString(getColumnIndexOrThrow("name")),
        category = category,
        brand = stringOrNull("brand"),
        size = stringOrNull("size"),
        color = stringOrNull("color"),
        material = stringOrNull("material"),
        condition = condition,
        seasons = getInt(getColumnIndexOrThrow("seasons")),
        care = stringOrNull("care"),
        notes = stringOrNull("notes"),
        quantity = getInt(getColumnIndexOrThrow("quantity")),
        compartmentId = longOrNull("compartment_id"),
        status = status,
        purchaseDate = stringOrNull("purchase_date"),
        purchasePrice = doubleOrNull("purchase_price"),
        purchaseCurrency = stringOrNull("purchase_currency"),
        purchasePlace = stringOrNull("purchase_place"),
        askingPrice = doubleOrNull("asking_price"),
        askingCurrency = stringOrNull("asking_currency"),
        saleDate = stringOrNull("sale_date"),
        salePrice = doubleOrNull("sale_price"),
        saleCurrency = stringOrNull("sale_currency"),
        saleChannel = stringOrNull("sale_channel"),
        createdAt = getString(getColumnIndexOrThrow("created_at")),
        updatedAt = getString(getColumnIndexOrThrow("updated_at")),
    )
}

internal fun Cursor.toItemPhoto(): ItemPhoto = ItemPhoto(
    id = getLong(getColumnIndexOrThrow("id")),
    uuid = getString(getColumnIndexOrThrow("uuid")),
    serverId = longOrNull("server_id"),
    version = getLong(getColumnIndexOrThrow("version")),
    deleted = (intOrNull("deleted") ?: 0) != 0,
    itemId = getLong(getColumnIndexOrThrow("item_id")),
    fileName = getString(getColumnIndexOrThrow("file_name")),
    sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
    createdAt = getString(getColumnIndexOrThrow("created_at")),
)

internal fun Cursor.toWear(): Wear = Wear(
    id = getLong(getColumnIndexOrThrow("id")),
    uuid = getString(getColumnIndexOrThrow("uuid")),
    serverId = longOrNull("server_id"),
    version = getLong(getColumnIndexOrThrow("version")),
    deleted = (intOrNull("deleted") ?: 0) != 0,
    itemId = getLong(getColumnIndexOrThrow("item_id")),
    wornOn = getString(getColumnIndexOrThrow("worn_on")),
    createdAt = getString(getColumnIndexOrThrow("created_at")),
)
