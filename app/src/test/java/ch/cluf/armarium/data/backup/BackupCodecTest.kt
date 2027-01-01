package ch.cluf.armarium.data.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BackupCodecTest {

    @Test
    fun `snapshot round trips through data json`() {
        val snapshot = fullBackupSnapshot()
        val decoded = BackupJson.decode(BackupJson.encode(snapshot))
        assertEquals(snapshot, decoded)
        assertEquals(2, decoded.wardrobes.size)
        assertEquals(listOf("Ma garde-robe", "Entrée"), decoded.wardrobes.map { it.name })
        assertEquals(listOf("Chambre", null), decoded.wardrobes.map { it.location })
        assertEquals(listOf("hanging", "shelf", "box"), decoded.compartments.map { it.kind.wire })
        assertEquals("comp-shelf", decoded.items[0].compartmentUuid)
        assertEquals(null, decoded.items[1].compartmentUuid)
        assertEquals("Vinted", decoded.items[2].saleChannel)
        assertEquals("items/item-1/photo-1.jpg", decoded.itemPhotos[0].fileName)
        assertEquals(listOf("2026-12-01", "2026-12-15"), decoded.wears.map { it.wornOn })
    }

    @Test
    fun `manifest round trips through json`() {
        val manifest = fullBackupManifest()
        val decoded = BackupJson.decodeManifest(BackupJson.encodeManifest(manifest))
        assertEquals(manifest, decoded)
        assertEquals("armarium-backup", decoded.format)
        assertEquals(1, decoded.version)
    }

    @Test
    fun `empty snapshot round trips with zero counts`() {
        val empty = BackupSnapshot()
        assertEquals(empty, BackupJson.decode(BackupJson.encode(empty)))
        assertEquals(BackupCounts(0, 0, 0, 0, 0), empty.counts())
        assertEquals(0, empty.counts().totalEntities)
    }

    @Test
    fun `data json uses the exact camelCase keys and uuid references`() {
        val root = JSONObject(BackupJson.encode(fullBackupSnapshot()))
        assertEquals(
            setOf("wardrobes", "compartments", "items", "itemPhotos", "wears"),
            root.keys().asSequence().toSet(),
        )
        assertEquals(
            setOf("uuid", "name", "location", "sortOrder", "createdAt", "updatedAt"),
            root.getJSONArray("wardrobes").getJSONObject(0).keys().asSequence().toSet(),
        )
        assertEquals(
            setOf("uuid", "wardrobeUuid", "name", "kind", "sortOrder", "createdAt", "updatedAt"),
            root.getJSONArray("compartments").getJSONObject(0).keys().asSequence().toSet(),
        )
        assertEquals(
            setOf(
                "uuid", "name", "category", "brand", "size", "color", "material", "condition",
                "seasons", "care", "notes", "quantity", "compartmentUuid", "status",
                "purchaseDate", "purchasePrice", "purchaseCurrency", "purchasePlace",
                "askingPrice", "askingCurrency", "saleDate", "salePrice", "saleCurrency",
                "saleChannel", "createdAt", "updatedAt",
            ),
            root.getJSONArray("items").getJSONObject(0).keys().asSequence().toSet(),
        )
        assertEquals(
            setOf("uuid", "itemUuid", "fileName", "sortOrder", "createdAt"),
            root.getJSONArray("itemPhotos").getJSONObject(0).keys().asSequence().toSet(),
        )
        assertEquals(
            setOf("uuid", "itemUuid", "wornOn", "createdAt"),
            root.getJSONArray("wears").getJSONObject(0).keys().asSequence().toSet(),
        )
        val items = root.getJSONArray("items")
        assertEquals("comp-shelf", items.getJSONObject(0).getString("compartmentUuid"))
        assertTrue(items.getJSONObject(1).isNull("compartmentUuid"))
        assertEquals("items/item-1/photo-1.jpg", root.getJSONArray("itemPhotos").getJSONObject(0).getString("fileName"))
    }

    @Test
    fun `manifest json uses the exact format fields`() {
        val manifest = JSONObject(BackupJson.encodeManifest(fullBackupManifest()))
        assertEquals(
            setOf("format", "version", "appVersion", "createdAt", "counts"),
            manifest.keys().asSequence().toSet(),
        )
        assertEquals("armarium-backup", manifest.getString("format"))
        assertEquals(1, manifest.getInt("version"))
        assertEquals("0.1.0", manifest.getString("appVersion"))
        assertEquals("2027-01-01T12:00:00+00:00", manifest.getString("createdAt"))
        val counts = manifest.getJSONObject("counts")
        assertEquals(
            setOf("wardrobes", "compartments", "items", "itemPhotos", "wears"),
            counts.keys().asSequence().toSet(),
        )
        assertEquals(2, counts.getInt("wardrobes"))
        assertEquals(3, counts.getInt("compartments"))
        assertEquals(3, counts.getInt("items"))
        assertEquals(2, counts.getInt("itemPhotos"))
        assertEquals(2, counts.getInt("wears"))
    }

    @Test
    fun `exported json never contains ids or sync metadata`() {
        val forbiddenDataKeys = setOf(
            "id", "serverId", "server_id", "version", "deleted", "outbox",
            "defaultCurrency", "default_currency", "themeMode", "theme_mode",
        )
        // The manifest carries its own `version` field (schema version).
        val forbiddenManifestKeys = setOf(
            "id", "serverId", "server_id", "deleted", "outbox",
            "defaultCurrency", "default_currency", "themeMode", "theme_mode",
        )
        val dataJson = BackupJson.encode(fullBackupSnapshot())
        val manifestJson = BackupJson.encodeManifest(fullBackupManifest())
        val dataKeys = HashSet<String>()
        collectKeys(JSONObject(dataJson), dataKeys)
        val manifestKeys = HashSet<String>()
        collectKeys(JSONObject(manifestJson), manifestKeys)
        for (forbidden in forbiddenDataKeys) {
            assertFalse("forbidden key $forbidden in data.json", forbidden in dataKeys)
            assertFalse("data.json mentions $forbidden", dataJson.contains("\"$forbidden\""))
        }
        for (forbidden in forbiddenManifestKeys) {
            assertFalse("forbidden key $forbidden in manifest.json", forbidden in manifestKeys)
            assertFalse("manifest.json mentions $forbidden", manifestJson.contains("\"$forbidden\""))
        }
    }

    @Test
    fun `counts report every entity and total`() {
        val counts = fullBackupSnapshot().counts()
        assertEquals(2, counts.wardrobes)
        assertEquals(3, counts.compartments)
        assertEquals(3, counts.items)
        assertEquals(2, counts.itemPhotos)
        assertEquals(2, counts.wears)
        assertEquals(12, counts.totalEntities)
    }

    @Test
    fun `backup file name uses local timestamp pattern`() {
        val name = BackupNaming.fileName(LocalDateTime.of(2027, 1, 1, 9, 5))
        assertEquals("armarium-backup-20270101-0905.zip", name)
        val late = BackupNaming.fileName(LocalDateTime.of(2027, 12, 31, 23, 59))
        assertEquals("armarium-backup-20271231-2359.zip", late)
        assertTrue(name.startsWith("armarium-backup-") && name.endsWith(".zip"))
    }

    private fun collectKeys(value: Any?, out: MutableSet<String>) {
        when (value) {
            is JSONObject -> {
                for (key in value.keys()) {
                    out.add(key)
                    collectKeys(value.opt(key), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until value.length()) {
                    collectKeys(value.opt(i), out)
                }
            }
        }
    }
}
