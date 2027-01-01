package ch.cluf.armarium.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLite schema for the local Armarium data (version 1). Every entity table
 * carries the sync metadata columns `id`, `uuid`, `server_id`, `version` and
 * `deleted`; `outbox` and `settings` exist from v1 (empty until phase 2).
 */
class ArmariumDb(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        SCHEMA_STATEMENTS.forEach(db::execSQL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        for (statement in upgradeStatements(oldVersion, newVersion)) {
            db.execSQL(statement)
        }
    }

    /** Runs [block] in a transaction (SQLiteDatabase supports nesting). */
    fun <T> transaction(block: (SQLiteDatabase) -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = block(db)
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        const val DB_NAME = "armarium.db"
        const val DB_VERSION = 1

        const val TABLE_WARDROBE = "wardrobe"
        const val TABLE_COMPARTMENT = "compartment"
        const val TABLE_ITEM = "item"
        const val TABLE_ITEM_PHOTO = "item_photo"
        const val TABLE_WEAR = "wear"
        const val TABLE_OUTBOX = "outbox"
        const val TABLE_SETTINGS = "settings"

        /** Entity tables in parent-before-child order. */
        val ENTITY_TABLES: List<String> = listOf(
            TABLE_WARDROBE, TABLE_COMPARTMENT, TABLE_ITEM, TABLE_ITEM_PHOTO, TABLE_WEAR,
        )

        /** All entity tables in child-before-parent order (for clears). */
        val CLEAR_ORDER: List<String> = listOf(
            TABLE_WEAR, TABLE_ITEM_PHOTO, TABLE_ITEM, TABLE_COMPARTMENT, TABLE_WARDROBE,
        )

        val ALL_TABLES: Set<String> = (ENTITY_TABLES + TABLE_OUTBOX + TABLE_SETTINGS).toSet()

        /** Idempotent SQL statements migrating [oldVersion] to [newVersion] (none yet in v1). */
        fun upgradeStatements(oldVersion: Int, newVersion: Int = DB_VERSION): List<String> = emptyList()

        private const val META = """
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            uuid TEXT NOT NULL UNIQUE,
            server_id INTEGER,
            version INTEGER NOT NULL DEFAULT 0,
            deleted INTEGER NOT NULL DEFAULT 0
        """

        val SCHEMA_STATEMENTS: List<String> = listOf(
            """CREATE TABLE $TABLE_WARDROBE ($META,
                name TEXT NOT NULL,
                location TEXT,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL)""",
            """CREATE TABLE $TABLE_COMPARTMENT ($META,
                wardrobe_id INTEGER NOT NULL REFERENCES $TABLE_WARDROBE(id) ON DELETE CASCADE,
                name TEXT NOT NULL,
                kind TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL)""",
            """CREATE TABLE $TABLE_ITEM ($META,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                brand TEXT,
                size TEXT,
                color TEXT,
                material TEXT,
                condition TEXT NOT NULL,
                seasons INTEGER NOT NULL DEFAULT 15,
                care TEXT,
                notes TEXT,
                quantity INTEGER NOT NULL DEFAULT 1,
                compartment_id INTEGER REFERENCES $TABLE_COMPARTMENT(id) ON DELETE SET NULL,
                status TEXT NOT NULL DEFAULT 'owned',
                purchase_date TEXT,
                purchase_price REAL,
                purchase_currency TEXT,
                purchase_place TEXT,
                asking_price REAL,
                asking_currency TEXT,
                sale_date TEXT,
                sale_price REAL,
                sale_currency TEXT,
                sale_channel TEXT,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL)""",
            """CREATE TABLE $TABLE_ITEM_PHOTO ($META,
                item_id INTEGER NOT NULL REFERENCES $TABLE_ITEM(id) ON DELETE CASCADE,
                file_name TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL,
                UNIQUE(item_id, file_name))""",
            """CREATE TABLE $TABLE_WEAR ($META,
                item_id INTEGER NOT NULL REFERENCES $TABLE_ITEM(id) ON DELETE CASCADE,
                worn_on TEXT NOT NULL,
                created_at TEXT NOT NULL,
                UNIQUE(item_id, worn_on))""",
            """CREATE TABLE $TABLE_OUTBOX (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                op TEXT NOT NULL,
                entity_uuid TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                created_at TEXT NOT NULL)""",
            """CREATE TABLE $TABLE_SETTINGS (
                key TEXT PRIMARY KEY,
                value TEXT)""",
            "CREATE INDEX idx_compartment_wardrobe ON $TABLE_COMPARTMENT(wardrobe_id)",
            "CREATE INDEX idx_item_compartment ON $TABLE_ITEM(compartment_id)",
            "CREATE INDEX idx_item_status ON $TABLE_ITEM(status)",
            "CREATE INDEX idx_item_category ON $TABLE_ITEM(category)",
            "CREATE INDEX idx_item_photo_item ON $TABLE_ITEM_PHOTO(item_id)",
            "CREATE INDEX idx_wear_item ON $TABLE_WEAR(item_id)",
            "CREATE INDEX idx_wear_worn_on ON $TABLE_WEAR(worn_on)",
        )
    }
}

internal fun Cursor.longOrNull(column: String): Long? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getLong(index)
}

internal fun Cursor.stringOrNull(column: String): String? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getString(index)
}

internal fun Cursor.doubleOrNull(column: String): Double? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getDouble(index)
}

internal fun Cursor.intOrNull(column: String): Int? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getInt(index)
}

internal fun Cursor.boolOrNull(column: String): Boolean? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getInt(index) != 0
}

internal fun ContentValues.putNullable(key: String, value: String?): ContentValues {
    if (value == null) putNull(key) else put(key, value)
    return this
}

internal fun ContentValues.putNullable(key: String, value: Long?): ContentValues {
    if (value == null) putNull(key) else put(key, value)
    return this
}

internal fun ContentValues.putNullable(key: String, value: Int?): ContentValues {
    if (value == null) putNull(key) else put(key, value)
    return this
}

internal fun ContentValues.putNullable(key: String, value: Double?): ContentValues {
    if (value == null) putNull(key) else put(key, value)
    return this
}

internal fun ContentValues.putNullable(key: String, value: Boolean?): ContentValues {
    if (value == null) putNull(key) else put(key, if (value) 1 else 0)
    return this
}
