package ch.cluf.armarium.data.repo

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import ch.cluf.armarium.core.CleanItem
import ch.cluf.armarium.core.CleanWardrobe
import ch.cluf.armarium.core.Currencies
import ch.cluf.armarium.core.DashboardStats
import ch.cluf.armarium.core.Dates
import ch.cluf.armarium.core.DefaultLabels
import ch.cluf.armarium.core.ItemFilter
import ch.cluf.armarium.core.ItemFiltering
import ch.cluf.armarium.core.ItemSort
import ch.cluf.armarium.core.NotFoundException
import ch.cluf.armarium.core.SaleRecord
import ch.cluf.armarium.core.Stats
import ch.cluf.armarium.core.Validation
import ch.cluf.armarium.core.ValidationException
import ch.cluf.armarium.data.db.ArmariumDb
import ch.cluf.armarium.data.db.count
import ch.cluf.armarium.data.db.putNullable
import ch.cluf.armarium.data.db.queryFirst
import ch.cluf.armarium.data.db.queryList
import ch.cluf.armarium.data.db.toCompartment
import ch.cluf.armarium.data.db.toItem
import ch.cluf.armarium.data.db.toItemPhoto
import ch.cluf.armarium.data.db.toWardrobe
import ch.cluf.armarium.data.db.toWear
import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.CompartmentInput
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.CompartmentWithCount
import ch.cluf.armarium.data.model.Item
import ch.cluf.armarium.data.model.ItemDetail
import ch.cluf.armarium.data.model.ItemInput
import ch.cluf.armarium.data.model.ItemPhoto
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.data.model.WardrobeInput
import ch.cluf.armarium.data.model.WardrobeTree
import ch.cluf.armarium.data.model.Wear
import ch.cluf.armarium.data.photo.PhotoStore
import ch.cluf.armarium.settings.AppPrefs
import java.time.LocalDate
import java.util.UUID

/**
 * Single entry point for all local data operations. Every method is
 * synchronous and performs blocking SQLite/disk I/O: call it from a
 * background dispatcher (e.g. `withContext(Dispatchers.IO)`).
 */
class ArmariumRepository(
    private val db: ArmariumDb,
    private val prefs: AppPrefs,
    private val photoStore: PhotoStore,
    private val defaultLabels: DefaultLabels,
) {

    // =======================================================================
    // Wardrobes and compartments
    // =======================================================================

    /** All wardrobes, ordered by `sort_order` then id. */
    fun listWardrobes(): List<Wardrobe> = loadWardrobes(db.readableDatabase)

    fun getWardrobe(id: Long): Wardrobe? = loadWardrobe(db.readableDatabase, id)

    fun createWardrobe(input: WardrobeInput): Wardrobe {
        val clean = Validation.cleanWardrobe(input)
        return db.transaction { sql ->
            val existing = loadWardrobes(sql)
            if (existing.size >= Validation.MAX_WARDROBES) {
                throw ValidationException(
                    "An app may contain at most ${Validation.MAX_WARDROBES} wardrobes",
                )
            }
            val sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            insertWardrobe(sql, clean, sortOrder)
        }
    }

    fun updateWardrobe(id: Long, input: WardrobeInput): Wardrobe {
        val clean = Validation.cleanWardrobe(input)
        return db.transaction { sql ->
            loadWardrobe(sql, id) ?: throw NotFoundException("Wardrobe $id not found")
            val values = ContentValues().apply {
                put("name", clean.name)
                putNullable("location", clean.location)
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_WARDROBE, values, "id = ?", arrayOf(id.toString()))
            loadWardrobe(sql, id) ?: throw NotFoundException("Wardrobe $id not found")
        }
    }

    /**
     * Deletes [id] and its compartments. Items placed in those compartments
     * become unplaced (status unchanged). Returns the number of items moved.
     */
    fun deleteWardrobe(id: Long): Int = db.transaction { sql ->
        loadWardrobe(sql, id) ?: throw NotFoundException("Wardrobe $id not found")
        val moved = sql.queryFirst(
            "SELECT COUNT(*) FROM ${ArmariumDb.TABLE_ITEM} " +
                "WHERE deleted = 0 AND compartment_id IN " +
                "(SELECT id FROM ${ArmariumDb.TABLE_COMPARTMENT} WHERE wardrobe_id = ?)",
            arrayOf(id.toString()),
        ) { it.getInt(0) } ?: 0
        val values = ContentValues().apply {
            putNull("compartment_id")
            put("updated_at", Dates.nowTimestamp())
        }
        sql.update(
            ArmariumDb.TABLE_ITEM,
            values,
            "compartment_id IN (SELECT id FROM ${ArmariumDb.TABLE_COMPARTMENT} WHERE wardrobe_id = ?)",
            arrayOf(id.toString()),
        )
        sql.delete(ArmariumDb.TABLE_WARDROBE, "id = ?", arrayOf(id.toString()))
        moved
    }

    /** Sets wardrobe order from [wardrobeIds], which must list every wardrobe exactly once. */
    fun reorderWardrobes(wardrobeIds: List<Long>) {
        db.transaction { sql ->
            val existing = loadWardrobes(sql)
            val existingIds = existing.map { it.id }.toSet()
            if (wardrobeIds.size != existing.size || wardrobeIds.toSet() != existingIds) {
                throw ValidationException("wardrobeIds must contain every wardrobe id exactly once")
            }
            wardrobeIds.forEachIndexed { index, wardrobeId ->
                val values = ContentValues().apply { put("sort_order", index) }
                sql.update(ArmariumDb.TABLE_WARDROBE, values, "id = ?", arrayOf(wardrobeId.toString()))
            }
        }
    }

    fun listCompartments(wardrobeId: Long): List<Compartment> = loadCompartments(db.readableDatabase, wardrobeId)

    fun getCompartment(id: Long): Compartment? = loadCompartment(db.readableDatabase, id)

    /**
     * Creates a compartment in [wardrobeId]. A blank [CompartmentInput.name]
     * resolves to the localized default label for the kind, numbered by
     * existing compartments of that kind.
     */
    fun createCompartment(wardrobeId: Long, input: CompartmentInput): Compartment {
        val clean = Validation.cleanCompartment(input)
        return db.transaction { sql ->
            loadWardrobe(sql, wardrobeId) ?: throw NotFoundException("Wardrobe $wardrobeId not found")
            val existing = loadCompartments(sql, wardrobeId)
            if (existing.size >= Validation.MAX_COMPARTMENTS_PER_WARDROBE) {
                throw ValidationException(
                    "A wardrobe may contain at most ${Validation.MAX_COMPARTMENTS_PER_WARDROBE} compartments",
                )
            }
            val name = clean.name ?: defaultLabels.compartmentName(
                clean.kind,
                existing.count { it.kind == clean.kind } + 1,
            )
            val sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            insertCompartment(sql, wardrobeId, name, clean.kind, sortOrder)
        }
    }

    fun updateCompartment(id: Long, input: CompartmentInput): Compartment {
        val clean = Validation.cleanCompartment(input)
        return db.transaction { sql ->
            val existing = loadCompartment(sql, id) ?: throw NotFoundException("Compartment $id not found")
            val name = clean.name ?: run {
                val sameKind = loadCompartments(sql, existing.wardrobeId)
                    .count { it.id != id && it.kind == clean.kind }
                defaultLabels.compartmentName(clean.kind, sameKind + 1)
            }
            val values = ContentValues().apply {
                put("name", name)
                put("kind", clean.kind.wire)
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_COMPARTMENT, values, "id = ?", arrayOf(id.toString()))
            loadCompartment(sql, id) ?: throw NotFoundException("Compartment $id not found")
        }
    }

    /** Deletes a compartment; items placed in it become unplaced. Returns moved item count. */
    fun deleteCompartment(id: Long): Int = db.transaction { sql ->
        loadCompartment(sql, id) ?: throw NotFoundException("Compartment $id not found")
        val moved = sql.queryFirst(
            "SELECT COUNT(*) FROM ${ArmariumDb.TABLE_ITEM} WHERE deleted = 0 AND compartment_id = ?",
            arrayOf(id.toString()),
        ) { it.getInt(0) } ?: 0
        val values = ContentValues().apply {
            putNull("compartment_id")
            put("updated_at", Dates.nowTimestamp())
        }
        sql.update(ArmariumDb.TABLE_ITEM, values, "compartment_id = ?", arrayOf(id.toString()))
        sql.delete(ArmariumDb.TABLE_COMPARTMENT, "id = ?", arrayOf(id.toString()))
        moved
    }

    /** Sets compartment order for [wardrobeId]; must list every compartment exactly once. */
    fun reorderCompartments(wardrobeId: Long, compartmentIds: List<Long>) {
        db.transaction { sql ->
            val existing = loadCompartments(sql, wardrobeId)
            val existingIds = existing.map { it.id }.toSet()
            if (compartmentIds.size != existing.size || compartmentIds.toSet() != existingIds) {
                throw ValidationException(
                    "compartmentIds must contain every compartment id exactly once",
                )
            }
            compartmentIds.forEachIndexed { index, compartmentId ->
                val values = ContentValues().apply { put("sort_order", index) }
                sql.update(ArmariumDb.TABLE_COMPARTMENT, values, "id = ?", arrayOf(compartmentId.toString()))
            }
        }
    }

    /** All wardrobes with compartments and item quantity counters. */
    fun getWardrobeTree(): List<WardrobeTree> {
        val sql = db.readableDatabase
        val wardrobes = loadWardrobes(sql)
        val counts = sql.queryList(
            "SELECT compartment_id, COALESCE(SUM(quantity), 0) FROM ${ArmariumDb.TABLE_ITEM} " +
                "WHERE deleted = 0 AND compartment_id IS NOT NULL GROUP BY compartment_id",
        ) { cursor ->
            cursor.getLong(0) to cursor.getInt(1)
        }.toMap()
        return wardrobes.map { wardrobe ->
            val compartments = loadCompartments(sql, wardrobe.id).map { compartment ->
                CompartmentWithCount(compartment, counts[compartment.id] ?: 0)
            }
            WardrobeTree(wardrobe, compartments)
        }
    }

    /** Number of non-deleted item records without a compartment. */
    fun countUnplacedItems(): Int = db.readableDatabase.count(
        ArmariumDb.TABLE_ITEM,
        "deleted = 0 AND compartment_id IS NULL",
    )

    // =======================================================================
    // Items
    // =======================================================================

    fun createItem(input: ItemInput): Item {
        val clean = Validation.cleanItem(input, prefs.defaultCurrency)
        return db.transaction { sql ->
            requireCompartmentIfSet(sql, clean.compartmentId)
            val now = Dates.nowTimestamp()
            val values = itemValues(clean).apply {
                put("uuid", newUuid())
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("created_at", now)
                put("updated_at", now)
            }
            val id = sql.insertOrThrow(ArmariumDb.TABLE_ITEM, null, values)
            loadItem(sql, id) ?: throw NotFoundException("Item $id not found")
        }
    }

    /** Full replacement of every mutable field of [itemId]. */
    fun updateItem(itemId: Long, input: ItemInput): Item {
        val clean = Validation.cleanItem(input, prefs.defaultCurrency)
        return db.transaction { sql ->
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            requireCompartmentIfSet(sql, clean.compartmentId)
            val values = itemValues(clean).apply {
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_ITEM, values, "id = ?", arrayOf(itemId.toString()))
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        }
    }

    /** Deletes an item, its photo rows and files, and its wear journal. */
    fun deleteItem(itemId: Long) {
        val item = db.transaction { sql ->
            val existing = loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            sql.delete(ArmariumDb.TABLE_ITEM, "id = ?", arrayOf(itemId.toString()))
            existing
        }
        photoStore.deleteDir(photoStore.itemPhotoDir(item.uuid))
    }

    fun getItem(itemId: Long): Item? = loadItem(db.readableDatabase, itemId)

    fun getItemDetail(itemId: Long): ItemDetail? = loadItemDetail(db.readableDatabase, itemId)

    fun listItems(
        filter: ItemFilter = ItemFilter(),
        sort: ItemSort = ItemSort.RECENT,
    ): List<ItemSummary> = ItemFiltering.filterAndSort(loadItemSummaries(db.readableDatabase), filter, sort)

    // =======================================================================
    // Status changes
    // =======================================================================

    fun setForSale(itemId: Long, askingPrice: Double, currency: String? = null): Item {
        Validation.checkPrice(askingPrice, "askingPrice")
        val askingCurrency = Validation.resolveCurrency(askingPrice, currency, prefs.defaultCurrency)
            ?: throw ValidationException("askingCurrency is required")
        return db.transaction { sql ->
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            val values = ContentValues().apply {
                put("asking_price", askingPrice)
                putNullable("asking_currency", askingCurrency)
                put("status", ItemStatus.FOR_SALE.wire)
                putNull("sale_date")
                putNull("sale_price")
                putNull("sale_currency")
                putNull("sale_channel")
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_ITEM, values, "id = ?", arrayOf(itemId.toString()))
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        }
    }

    fun markSold(
        itemId: Long,
        salePrice: Double? = null,
        saleDate: String? = null,
        saleChannel: String? = null,
        currency: String? = null,
    ): Item {
        Validation.checkPrice(salePrice, "salePrice")
        val channel = Validation.optionalText(saleChannel, "saleChannel", Validation.SHORT_TEXT_MAX)
        val requestedDate = Dates.requireDateOrNull(saleDate, "saleDate")
        return db.transaction { sql ->
            val item = loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            val resolvedDate = requestedDate ?: Dates.today()
            val saleCurrency = if (salePrice != null) {
                val chosen = Currencies.normalize(currency)
                    ?: Currencies.normalize(item.askingCurrency)
                    ?: Currencies.normalize(prefs.defaultCurrency)
                Currencies.resolveOrDefault(chosen)
            } else {
                null
            }
            val values = ContentValues().apply {
                put("status", ItemStatus.SOLD.wire)
                put("sale_date", resolvedDate)
                putNullable("sale_price", salePrice)
                putNullable("sale_currency", saleCurrency)
                putNullable("sale_channel", channel)
                putNull("compartment_id")
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_ITEM, values, "id = ?", arrayOf(itemId.toString()))
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        }
    }

    fun markGifted(itemId: Long, date: String? = null): Item = markDisposed(itemId, ItemStatus.GIFTED, date)

    fun markLost(itemId: Long, date: String? = null): Item = markDisposed(itemId, ItemStatus.LOST, date)

    fun markDiscarded(itemId: Long, date: String? = null): Item = markDisposed(itemId, ItemStatus.DISCARDED, date)

    private fun markDisposed(itemId: Long, status: ItemStatus, date: String?): Item {
        val requestedDate = Dates.requireDateOrNull(date, "date")
        return db.transaction { sql ->
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            val values = ContentValues().apply {
                put("status", status.wire)
                put("sale_date", requestedDate ?: Dates.today())
                putNull("compartment_id")
                put("updated_at", Dates.nowTimestamp())
            }
            sql.update(ArmariumDb.TABLE_ITEM, values, "id = ?", arrayOf(itemId.toString()))
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        }
    }

    /** Back to `owned`, clearing all sale fields; the compartment stays unplaced. */
    fun restoreOwned(itemId: Long): Item = db.transaction { sql ->
        loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        val values = ContentValues().apply {
            put("status", ItemStatus.OWNED.wire)
            putNull("sale_date")
            putNull("sale_price")
            putNull("sale_currency")
            putNull("sale_channel")
            put("updated_at", Dates.nowTimestamp())
        }
        sql.update(ArmariumDb.TABLE_ITEM, values, "id = ?", arrayOf(itemId.toString()))
        loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
    }

    // =======================================================================
    // Wear journal
    // =======================================================================

    /** Marks the item worn on [date] (default today). Idempotent per day. */
    fun markWorn(itemId: Long, date: String? = null): ItemDetail {
        val today = Dates.today()
        val wornOn = Dates.requireDateOrNull(date, "wornOn") ?: today
        Validation.checkWornOn(wornOn, today)
        return db.transaction { sql ->
            val item = loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            val values = ContentValues().apply {
                put("uuid", newUuid())
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("item_id", item.id)
                put("worn_on", wornOn)
                put("created_at", Dates.nowTimestamp())
            }
            sql.insertWithOnConflict(ArmariumDb.TABLE_WEAR, null, values, SQLiteDatabase.CONFLICT_IGNORE)
            loadItemDetail(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
        }
    }

    /** Removes the wear record of [wornOn]; true when a row was deleted. */
    fun unmarkWorn(itemId: Long, wornOn: String): Boolean {
        val validated = Validation.checkWornOn(wornOn, Dates.today())
        return db.transaction { sql ->
            sql.delete(
                ArmariumDb.TABLE_WEAR,
                "item_id = ? AND worn_on = ?",
                arrayOf(itemId.toString(), validated),
            ) > 0
        }
    }

    /** Wear journal of [itemId], most recent first. */
    fun listWears(itemId: Long): List<Wear> = loadWears(db.readableDatabase, itemId)

    // =======================================================================
    // Photos
    // =======================================================================

    /** Imports a photo from a content [uri]; at most 10 photos per item. */
    fun addItemPhoto(itemId: Long, uri: Uri): ItemPhoto =
        addItemPhotoInternal(itemId) { relativePath -> photoStore.importFromUri(uri, relativePath) }

    /** Imports a photo from raw image bytes; at most 10 photos per item. */
    fun addItemPhotoBytes(itemId: Long, bytes: ByteArray): ItemPhoto =
        addItemPhotoInternal(itemId) { relativePath -> photoStore.importFromBytes(bytes, relativePath) }

    private fun addItemPhotoInternal(itemId: Long, importPhoto: (String) -> Unit): ItemPhoto {
        val item = loadItem(db.readableDatabase, itemId)
            ?: throw NotFoundException("Item $itemId not found")
        if (loadItemPhotos(db.readableDatabase, itemId).size >= Validation.MAX_PHOTOS_PER_ITEM) {
            throw ValidationException(
                "An item may have at most ${Validation.MAX_PHOTOS_PER_ITEM} photos",
            )
        }
        val photoUuid = newUuid()
        val path = photoStore.itemPhotoPath(item.uuid, photoUuid)
        importPhoto(path)
        return try {
            db.transaction { sql ->
                val current = loadItemPhotos(sql, itemId)
                if (current.size >= Validation.MAX_PHOTOS_PER_ITEM) {
                    throw ValidationException(
                        "An item may have at most ${Validation.MAX_PHOTOS_PER_ITEM} photos",
                    )
                }
                val sortOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
                val values = ContentValues().apply {
                    put("uuid", photoUuid)
                    putNull("server_id")
                    put("version", 0L)
                    put("deleted", 0)
                    put("item_id", item.id)
                    put("file_name", path)
                    put("sort_order", sortOrder)
                    put("created_at", Dates.nowTimestamp())
                }
                val id = sql.insertOrThrow(ArmariumDb.TABLE_ITEM_PHOTO, null, values)
                loadItemPhoto(sql, id) ?: throw NotFoundException("Photo $id not found")
            }
        } catch (t: Throwable) {
            photoStore.delete(path)
            throw t
        }
    }

    /** Deletes a photo row and its stored file. */
    fun deleteItemPhoto(photoId: Long) {
        val photo = db.transaction { sql ->
            val existing = loadItemPhoto(sql, photoId) ?: throw NotFoundException("Photo $photoId not found")
            sql.delete(ArmariumDb.TABLE_ITEM_PHOTO, "id = ?", arrayOf(photoId.toString()))
            existing
        }
        photoStore.delete(photo.fileName)
    }

    /** Sets photo order; [photoIds] must list every photo of the item exactly once. */
    fun reorderItemPhotos(itemId: Long, photoIds: List<Long>) {
        db.transaction { sql ->
            loadItem(sql, itemId) ?: throw NotFoundException("Item $itemId not found")
            val existing = loadItemPhotos(sql, itemId)
            val existingIds = existing.map { it.id }.toSet()
            if (photoIds.size != existing.size || photoIds.toSet() != existingIds) {
                throw ValidationException("photoIds must contain every photo id exactly once")
            }
            photoIds.forEachIndexed { index, photoId ->
                val values = ContentValues().apply { put("sort_order", index) }
                sql.update(ArmariumDb.TABLE_ITEM_PHOTO, values, "id = ?", arrayOf(photoId.toString()))
            }
        }
    }

    // =======================================================================
    // Statistics and first launch
    // =======================================================================

    fun dashboardStats(now: LocalDate = LocalDate.now()): DashboardStats {
        val sql = db.readableDatabase
        val summaries = loadItemSummaries(sql)
        val wearCountByItem = summaries.associate { it.item.id to it.wearCount }
        val lastWornByItem = summaries.associate { it.item.id to it.lastWornOn }
        val sales = summaries.map { it.item }
            .filter { it.status == ItemStatus.SOLD }
            .map { item ->
                SaleRecord(
                    item = item,
                    salePrice = item.salePrice,
                    saleCurrency = item.saleCurrency,
                    saleDate = item.saleDate,
                    saleChannel = item.saleChannel,
                )
            }
        return Stats.dashboardStats(
            items = summaries,
            wearCountByItem = wearCountByItem,
            lastWornByItem = lastWornByItem,
            sales = sales,
            wardrobeCount = sql.count(ArmariumDb.TABLE_WARDROBE, "deleted = 0"),
            compartmentCount = sql.count(ArmariumDb.TABLE_COMPARTMENT, "deleted = 0"),
            totalWearCount = sql.count(ArmariumDb.TABLE_WEAR, "deleted = 0"),
            now = now,
        )
    }

    /** True when at least one wardrobe, compartment, item, photo or wear exists. */
    fun hasLocalData(): Boolean {
        val sql = db.readableDatabase
        for (table in listOf(
            ArmariumDb.TABLE_WARDROBE,
            ArmariumDb.TABLE_COMPARTMENT,
            ArmariumDb.TABLE_ITEM,
            ArmariumDb.TABLE_ITEM_PHOTO,
            ArmariumDb.TABLE_WEAR,
        )) {
            val exists = sql.queryFirst("SELECT EXISTS(SELECT 1 FROM $table WHERE deleted = 0 LIMIT 1)") {
                it.getInt(0)
            } ?: 0
            if (exists != 0) return true
        }
        return false
    }

    /**
     * Idempotent first-launch seed: returns the first wardrobe when one
     * exists, otherwise creates the default wardrobe with a hanging area and
     * a shelf.
     */
    fun seedDefaultWardrobe(): Wardrobe = db.transaction { sql ->
        val existing = loadWardrobes(sql)
        if (existing.isNotEmpty()) return@transaction existing.first()
        val clean = Validation.cleanWardrobe(WardrobeInput(name = defaultLabels.defaultWardrobeName))
        val wardrobe = insertWardrobe(sql, clean, sortOrder = 0)
        insertCompartment(
            sql,
            wardrobe.id,
            defaultLabels.compartmentName(CompartmentKind.HANGING, 1),
            CompartmentKind.HANGING,
            0,
        )
        insertCompartment(
            sql,
            wardrobe.id,
            defaultLabels.compartmentName(CompartmentKind.SHELF, 1),
            CompartmentKind.SHELF,
            1,
        )
        wardrobe
    }

    // =======================================================================
    // Private helpers
    // =======================================================================

    private fun newUuid(): String = UUID.randomUUID().toString()

    private fun requireCompartmentIfSet(sql: SQLiteDatabase, compartmentId: Long?) {
        if (compartmentId == null) return
        if (loadCompartment(sql, compartmentId) == null) {
            throw NotFoundException("Compartment $compartmentId not found")
        }
    }

    private fun insertWardrobe(sql: SQLiteDatabase, clean: CleanWardrobe, sortOrder: Int): Wardrobe {
        val now = Dates.nowTimestamp()
        val values = ContentValues().apply {
            put("uuid", newUuid())
            putNull("server_id")
            put("version", 0L)
            put("deleted", 0)
            put("name", clean.name)
            putNullable("location", clean.location)
            put("sort_order", sortOrder)
            put("created_at", now)
            put("updated_at", now)
        }
        val id = sql.insertOrThrow(ArmariumDb.TABLE_WARDROBE, null, values)
        return loadWardrobe(sql, id) ?: throw NotFoundException("Wardrobe $id not found")
    }

    private fun insertCompartment(
        sql: SQLiteDatabase,
        wardrobeId: Long,
        name: String,
        kind: CompartmentKind,
        sortOrder: Int,
    ): Compartment {
        val now = Dates.nowTimestamp()
        val values = ContentValues().apply {
            put("uuid", newUuid())
            putNull("server_id")
            put("version", 0L)
            put("deleted", 0)
            put("wardrobe_id", wardrobeId)
            put("name", name)
            put("kind", kind.wire)
            put("sort_order", sortOrder)
            put("created_at", now)
            put("updated_at", now)
        }
        val id = sql.insertOrThrow(ArmariumDb.TABLE_COMPARTMENT, null, values)
        return loadCompartment(sql, id) ?: throw NotFoundException("Compartment $id not found")
    }

    private fun itemValues(clean: CleanItem): ContentValues = ContentValues().apply {
        put("name", clean.name)
        put("category", clean.category.wire)
        putNullable("brand", clean.brand)
        putNullable("size", clean.size)
        putNullable("color", clean.color)
        putNullable("material", clean.material)
        put("condition", clean.condition.wire)
        put("seasons", clean.seasons)
        putNullable("care", clean.care)
        putNullable("notes", clean.notes)
        put("quantity", clean.quantity)
        putNullable("compartment_id", clean.compartmentId)
        put("status", clean.status.wire)
        putNullable("purchase_date", clean.purchaseDate)
        putNullable("purchase_price", clean.purchasePrice)
        putNullable("purchase_currency", clean.purchaseCurrency)
        putNullable("purchase_place", clean.purchasePlace)
        putNullable("asking_price", clean.askingPrice)
        putNullable("asking_currency", clean.askingCurrency)
        putNullable("sale_date", clean.saleDate)
        putNullable("sale_price", clean.salePrice)
        putNullable("sale_currency", clean.saleCurrency)
        putNullable("sale_channel", clean.saleChannel)
    }

    private fun loadWardrobes(sql: SQLiteDatabase): List<Wardrobe> = sql.queryList(
        "SELECT * FROM ${ArmariumDb.TABLE_WARDROBE} WHERE deleted = 0 ORDER BY sort_order ASC, id ASC",
    ) { it.toWardrobe() }

    private fun loadWardrobe(sql: SQLiteDatabase, id: Long): Wardrobe? = sql.queryFirst(
        "SELECT * FROM ${ArmariumDb.TABLE_WARDROBE} WHERE deleted = 0 AND id = ?",
        arrayOf(id.toString()),
    ) { it.toWardrobe() }

    private fun loadCompartments(sql: SQLiteDatabase, wardrobeId: Long): List<Compartment> = sql.queryList(
        "SELECT * FROM ${ArmariumDb.TABLE_COMPARTMENT} WHERE deleted = 0 AND wardrobe_id = ? " +
            "ORDER BY sort_order ASC, id ASC",
        arrayOf(wardrobeId.toString()),
    ) { it.toCompartment() }

    private fun loadCompartment(sql: SQLiteDatabase, id: Long): Compartment? = sql.queryFirst(
        "SELECT * FROM ${ArmariumDb.TABLE_COMPARTMENT} WHERE deleted = 0 AND id = ?",
        arrayOf(id.toString()),
    ) { it.toCompartment() }

    private fun loadItem(sql: SQLiteDatabase, id: Long): Item? = sql.queryFirst(
        "SELECT * FROM ${ArmariumDb.TABLE_ITEM} WHERE deleted = 0 AND id = ?",
        arrayOf(id.toString()),
    ) { it.toItem() }

    private fun loadItemPhotos(sql: SQLiteDatabase, itemId: Long): List<ItemPhoto> = sql.queryList(
        "SELECT * FROM ${ArmariumDb.TABLE_ITEM_PHOTO} WHERE deleted = 0 AND item_id = ? " +
            "ORDER BY sort_order ASC, id ASC",
        arrayOf(itemId.toString()),
    ) { it.toItemPhoto() }

    private fun loadItemPhoto(sql: SQLiteDatabase, id: Long): ItemPhoto? = sql.queryFirst(
        "SELECT * FROM ${ArmariumDb.TABLE_ITEM_PHOTO} WHERE deleted = 0 AND id = ?",
        arrayOf(id.toString()),
    ) { it.toItemPhoto() }

    private fun loadWears(sql: SQLiteDatabase, itemId: Long): List<Wear> = sql.queryList(
        "SELECT * FROM ${ArmariumDb.TABLE_WEAR} WHERE deleted = 0 AND item_id = ? " +
            "ORDER BY worn_on DESC, id DESC",
        arrayOf(itemId.toString()),
    ) { it.toWear() }

    private fun loadItemDetail(sql: SQLiteDatabase, itemId: Long): ItemDetail? {
        val item = loadItem(sql, itemId) ?: return null
        val photos = loadItemPhotos(sql, itemId)
        val compartment = item.compartmentId?.let { loadCompartment(sql, it) }
        val wardrobe = compartment?.let { loadWardrobe(sql, it.wardrobeId) }
        val wears = loadWears(sql, itemId)
        val wearCount = wears.size
        val purchasePrice = item.purchasePrice
        val costPerWear = if (purchasePrice != null && wearCount > 0) {
            purchasePrice / wearCount
        } else {
            null
        }
        return ItemDetail(
            item = item,
            photos = photos,
            compartment = compartment,
            wardrobe = wardrobe,
            wearCount = wearCount,
            lastWornOn = wears.firstOrNull()?.wornOn,
            wears = wears,
            costPerWear = costPerWear,
        )
    }

    private fun loadItemSummaries(sql: SQLiteDatabase): List<ItemSummary> {
        val items = sql.queryList(
            "SELECT * FROM ${ArmariumDb.TABLE_ITEM} WHERE deleted = 0 ORDER BY id",
        ) { it.toItem() }
        if (items.isEmpty()) return emptyList()

        val coverPhotos = HashMap<Long, String>()
        sql.queryList(
            "SELECT item_id, file_name FROM ${ArmariumDb.TABLE_ITEM_PHOTO} WHERE deleted = 0 " +
                "ORDER BY item_id, sort_order ASC, id ASC",
        ) { cursor ->
            val itemId = cursor.getLong(0)
            if (!coverPhotos.containsKey(itemId)) {
                coverPhotos[itemId] = cursor.getString(1)
            }
        }
        val compartments = sql.queryList(
            "SELECT * FROM ${ArmariumDb.TABLE_COMPARTMENT} WHERE deleted = 0",
        ) { it.toCompartment() }.associateBy { it.id }
        val wardrobes = sql.queryList(
            "SELECT * FROM ${ArmariumDb.TABLE_WARDROBE} WHERE deleted = 0",
        ) { it.toWardrobe() }.associateBy { it.id }
        val wearStats = HashMap<Long, Pair<Int, String?>>()
        sql.queryList(
            "SELECT item_id, COUNT(*), MAX(worn_on) FROM ${ArmariumDb.TABLE_WEAR} " +
                "WHERE deleted = 0 GROUP BY item_id",
        ) { cursor ->
            val lastWornOn: String? = cursor.getString(2)
            wearStats[cursor.getLong(0)] = cursor.getInt(1) to lastWornOn
        }

        return items.map { item ->
            val compartment = item.compartmentId?.let { compartments[it] }
            val wardrobe = compartment?.let { wardrobes[it.wardrobeId] }
            val wear = wearStats[item.id]
            ItemSummary(
                item = item,
                coverPhoto = coverPhotos[item.id],
                compartmentName = compartment?.name,
                wardrobeId = wardrobe?.id,
                wardrobeName = wardrobe?.name,
                wearCount = wear?.first ?: 0,
                lastWornOn = wear?.second,
            )
        }
    }
}
