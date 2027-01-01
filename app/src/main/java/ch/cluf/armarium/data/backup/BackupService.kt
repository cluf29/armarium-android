package ch.cluf.armarium.data.backup

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import ch.cluf.armarium.core.Dates
import ch.cluf.armarium.core.ValidationException
import ch.cluf.armarium.data.db.ArmariumDb
import ch.cluf.armarium.data.db.putNullable
import ch.cluf.armarium.data.db.queryList
import ch.cluf.armarium.data.db.toCompartment
import ch.cluf.armarium.data.db.toItem
import ch.cluf.armarium.data.db.toItemPhoto
import ch.cluf.armarium.data.db.toWardrobe
import ch.cluf.armarium.data.db.toWear
import ch.cluf.armarium.data.photo.PhotoStore
import ch.cluf.armarium.settings.AppPrefs
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Android-facing backup orchestration: reads the local database and photo
 * folder, writes the zip to a content [Uri], stages a picked archive for
 * validation, then replaces the database and photos atomically. Blocking
 * calls must run off the main thread.
 *
 * The `prefs` parameter is intentionally never modified by backup export or
 * import (default currency and theme survive a restore).
 */
class BackupService(
    context: Context,
    private val db: ArmariumDb,
    prefs: AppPrefs,
    private val photoStore: PhotoStore,
    private val appVersionName: String,
) {
    private val appContext = context.applicationContext
    private val cacheBackupDir = File(appContext.cacheDir, "backups")
    private val stagingRoot = File(appContext.filesDir, "backup-staging")

    /** Suggested SAF file name: `armarium-backup-YYYYMMDD-HHmm.zip`. */
    fun suggestedFileName(now: LocalDateTime = LocalDateTime.now()): String =
        BackupNaming.fileName(now)

    /**
     * Writes the complete local data as a backup zip to [uri].
     * Throws [IOException] on I/O failures and [ValidationException] when the
     * local data cannot be exported (e.g. a referenced photo is missing).
     */
    fun exportTo(uri: Uri) {
        val now = Instant.now()
        val snapshot = exportSnapshot()
        val manifest = BackupManifest(
            format = BackupJson.FORMAT,
            version = BackupJson.VERSION,
            appVersion = appVersionName,
            createdAt = Dates.formatTimestamp(now),
            counts = snapshot.counts(),
        )
        if (!cacheBackupDir.exists() && !cacheBackupDir.mkdirs()) {
            throw IOException("Cannot create backup cache directory")
        }
        cacheBackupDir.listFiles()?.forEach { if (it.isFile) it.delete() }
        val localTime = LocalDateTime.ofInstant(now, ZoneId.systemDefault())
        val tempFile = File(cacheBackupDir, BackupNaming.fileName(localTime))
        val photoFiles = snapshot.itemPhotos.associate { it.fileName to photoStore.resolve(it.fileName) }
        try {
            tempFile.outputStream().use { out ->
                BackupArchive.write(out, snapshot, manifest, photoFiles)
            }
            val output = appContext.contentResolver.openOutputStream(uri, "w")
                ?: throw IOException("Cannot open backup destination")
            output.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            }
        } catch (e: BackupException) {
            throw ValidationException(e.message ?: "Invalid backup data")
        } finally {
            tempFile.delete()
        }
    }

    /**
     * Replaces all local data with the content of the backup zip at [uri].
     * The archive is fully validated in a staging area before any write; a
     * failure leaves the current data untouched. Throws [BackupException] for
     * invalid archives and [IOException] for I/O failures.
     */
    fun importFrom(uri: Uri) {
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open backup file")
        val staged = input.use { stream ->
            if (stagingRoot.exists()) stagingRoot.deleteRecursively()
            BackupArchive.read(stream, stagingRoot)
        }
        if (!staged.photoDir.isDirectory) {
            staged.stagingDir.deleteRecursively()
            throw BackupException(BackupErrorReason.INVALID_PHOTO, "staged photos missing")
        }
        var replacement: PhotoStore.Replacement? = null
        try {
            db.transaction { sql ->
                for (table in ArmariumDb.CLEAR_ORDER) {
                    sql.delete(table, null, null)
                }
                sql.delete(ArmariumDb.TABLE_OUTBOX, null, null)
                sql.delete(ArmariumDb.TABLE_SETTINGS, null, null)
                insertSnapshot(sql, staged.snapshot)
                replacement = photoStore.swapIn(staged.photoDir)
            }
            replacement?.commit()
            replacement = null
        } catch (t: Throwable) {
            replacement?.rollback()
            throw t
        } finally {
            staged.stagingDir.deleteRecursively()
        }
    }

    /** Reads every local entity and lists the stored photos. */
    private fun exportSnapshot(): BackupSnapshot {
        val sql = db.readableDatabase
        val wardrobes = sql.queryList("SELECT * FROM ${ArmariumDb.TABLE_WARDROBE} ORDER BY id") { it.toWardrobe() }
        val compartments = sql.queryList("SELECT * FROM ${ArmariumDb.TABLE_COMPARTMENT} ORDER BY id") {
            it.toCompartment()
        }
        val items = sql.queryList("SELECT * FROM ${ArmariumDb.TABLE_ITEM} ORDER BY id") { it.toItem() }
        val itemPhotos = sql.queryList("SELECT * FROM ${ArmariumDb.TABLE_ITEM_PHOTO} ORDER BY id") {
            it.toItemPhoto()
        }
        val wears = sql.queryList("SELECT * FROM ${ArmariumDb.TABLE_WEAR} ORDER BY id") { it.toWear() }

        val wardrobeUuids = wardrobes.associate { it.id to it.uuid }
        val compartmentUuids = compartments.associate { it.id to it.uuid }
        val itemUuids = items.associate { it.id to it.uuid }

        return BackupSnapshot(
            wardrobes = wardrobes.map { wardrobe ->
                BackupWardrobe(
                    uuid = wardrobe.uuid,
                    name = wardrobe.name,
                    location = wardrobe.location,
                    sortOrder = wardrobe.sortOrder,
                    createdAt = wardrobe.createdAt,
                    updatedAt = wardrobe.updatedAt,
                )
            },
            compartments = compartments.map { compartment ->
                BackupCompartment(
                    uuid = compartment.uuid,
                    wardrobeUuid = wardrobeUuids[compartment.wardrobeId]
                        ?: throw ValidationException(
                            "Compartment ${compartment.uuid} references missing wardrobe ${compartment.wardrobeId}",
                        ),
                    name = compartment.name,
                    kind = compartment.kind,
                    sortOrder = compartment.sortOrder,
                    createdAt = compartment.createdAt,
                    updatedAt = compartment.updatedAt,
                )
            },
            items = items.map { item ->
                BackupItem(
                    uuid = item.uuid,
                    name = item.name,
                    category = item.category,
                    brand = item.brand,
                    size = item.size,
                    color = item.color,
                    material = item.material,
                    condition = item.condition,
                    seasons = item.seasons,
                    care = item.care,
                    notes = item.notes,
                    quantity = item.quantity,
                    compartmentUuid = item.compartmentId?.let { compartmentId ->
                        compartmentUuids[compartmentId]
                            ?: throw ValidationException(
                                "Item ${item.uuid} references missing compartment $compartmentId",
                            )
                    },
                    status = item.status,
                    purchaseDate = item.purchaseDate,
                    purchasePrice = item.purchasePrice,
                    purchaseCurrency = item.purchaseCurrency,
                    purchasePlace = item.purchasePlace,
                    askingPrice = item.askingPrice,
                    askingCurrency = item.askingCurrency,
                    saleDate = item.saleDate,
                    salePrice = item.salePrice,
                    saleCurrency = item.saleCurrency,
                    saleChannel = item.saleChannel,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt,
                )
            },
            itemPhotos = itemPhotos.map { photo ->
                BackupItemPhoto(
                    uuid = photo.uuid,
                    itemUuid = itemUuids[photo.itemId]
                        ?: throw ValidationException(
                            "Photo ${photo.uuid} references missing item ${photo.itemId}",
                        ),
                    fileName = photo.fileName,
                    sortOrder = photo.sortOrder,
                    createdAt = photo.createdAt,
                )
            },
            wears = wears.map { wear ->
                BackupWear(
                    uuid = wear.uuid,
                    itemUuid = itemUuids[wear.itemId]
                        ?: throw ValidationException(
                            "Wear ${wear.uuid} references missing item ${wear.itemId}",
                        ),
                    wornOn = wear.wornOn,
                    createdAt = wear.createdAt,
                )
            },
        )
    }

    private fun insertSnapshot(sql: SQLiteDatabase, snapshot: BackupSnapshot) {
        val wardrobeIds = HashMap<String, Long>()
        for (wardrobe in snapshot.wardrobes) {
            val values = ContentValues().apply {
                put("uuid", wardrobe.uuid)
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("name", wardrobe.name)
                putNullable("location", wardrobe.location)
                put("sort_order", wardrobe.sortOrder)
                put("created_at", wardrobe.createdAt)
                put("updated_at", wardrobe.updatedAt)
            }
            wardrobeIds[wardrobe.uuid] = sql.insertOrThrow(ArmariumDb.TABLE_WARDROBE, null, values)
        }
        val compartmentIds = HashMap<String, Long>()
        for (compartment in snapshot.compartments) {
            val wardrobeId = wardrobeIds[compartment.wardrobeUuid]
                ?: throw BackupException(
                    BackupErrorReason.BROKEN_REFERENCE,
                    "compartment ${compartment.uuid} -> wardrobe ${compartment.wardrobeUuid}",
                )
            val values = ContentValues().apply {
                put("uuid", compartment.uuid)
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("wardrobe_id", wardrobeId)
                put("name", compartment.name)
                put("kind", compartment.kind.wire)
                put("sort_order", compartment.sortOrder)
                put("created_at", compartment.createdAt)
                put("updated_at", compartment.updatedAt)
            }
            compartmentIds[compartment.uuid] = sql.insertOrThrow(ArmariumDb.TABLE_COMPARTMENT, null, values)
        }
        val itemIds = HashMap<String, Long>()
        for (item in snapshot.items) {
            val compartmentId = item.compartmentUuid?.let { uuid ->
                compartmentIds[uuid]
                    ?: throw BackupException(
                        BackupErrorReason.BROKEN_REFERENCE,
                        "item ${item.uuid} -> compartment $uuid",
                    )
            }
            val values = ContentValues().apply {
                put("uuid", item.uuid)
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("name", item.name)
                put("category", item.category.wire)
                putNullable("brand", item.brand)
                putNullable("size", item.size)
                putNullable("color", item.color)
                putNullable("material", item.material)
                put("condition", item.condition.wire)
                put("seasons", item.seasons)
                putNullable("care", item.care)
                putNullable("notes", item.notes)
                put("quantity", item.quantity)
                putNullable("compartment_id", compartmentId)
                put("status", item.status.wire)
                putNullable("purchase_date", item.purchaseDate)
                putNullable("purchase_price", item.purchasePrice)
                putNullable("purchase_currency", item.purchaseCurrency)
                putNullable("purchase_place", item.purchasePlace)
                putNullable("asking_price", item.askingPrice)
                putNullable("asking_currency", item.askingCurrency)
                putNullable("sale_date", item.saleDate)
                putNullable("sale_price", item.salePrice)
                putNullable("sale_currency", item.saleCurrency)
                putNullable("sale_channel", item.saleChannel)
                put("created_at", item.createdAt)
                put("updated_at", item.updatedAt)
            }
            itemIds[item.uuid] = sql.insertOrThrow(ArmariumDb.TABLE_ITEM, null, values)
        }
        for (photo in snapshot.itemPhotos) {
            val itemId = itemIds[photo.itemUuid]
                ?: throw BackupException(
                    BackupErrorReason.BROKEN_REFERENCE,
                    "itemPhoto ${photo.uuid} -> item ${photo.itemUuid}",
                )
            val values = ContentValues().apply {
                put("uuid", photo.uuid)
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("item_id", itemId)
                put("file_name", photo.fileName)
                put("sort_order", photo.sortOrder)
                put("created_at", photo.createdAt)
            }
            sql.insertOrThrow(ArmariumDb.TABLE_ITEM_PHOTO, null, values)
        }
        for (wear in snapshot.wears) {
            val itemId = itemIds[wear.itemUuid]
                ?: throw BackupException(
                    BackupErrorReason.BROKEN_REFERENCE,
                    "wear ${wear.uuid} -> item ${wear.itemUuid}",
                )
            val values = ContentValues().apply {
                put("uuid", wear.uuid)
                putNull("server_id")
                put("version", 0L)
                put("deleted", 0)
                put("item_id", itemId)
                put("worn_on", wear.wornOn)
                put("created_at", wear.createdAt)
            }
            sql.insertOrThrow(ArmariumDb.TABLE_WEAR, null, values)
        }
    }
}
