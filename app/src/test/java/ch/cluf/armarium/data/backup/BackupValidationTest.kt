package ch.cluf.armarium.data.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidationTest {

    private fun assertRejected(reason: BackupErrorReason, block: () -> Unit) {
        val error = assertThrows(BackupException::class.java) { block() }
        assertEquals(reason, error.reason)
        assertNotNull(error.message)
        assertTrue(error.message!!.isNotBlank())
    }

    private fun validate(snapshot: BackupSnapshot, manifest: BackupManifest = fullBackupManifest(snapshot)) {
        BackupValidator.validate(snapshot, manifest, snapshot.itemPhotos.map { it.fileName })
    }

    private fun assertInvalid(snapshot: BackupSnapshot) {
        assertRejected(BackupErrorReason.INVALID_DATA) {
            validate(snapshot, fullBackupManifest(snapshot))
        }
    }

    private fun mutateData(transform: (JSONObject) -> Unit): String {
        val root = JSONObject(BackupJson.encode(fullBackupSnapshot()))
        transform(root)
        return root.toString()
    }

    private fun mutateManifest(transform: (JSONObject) -> Unit): String {
        val root = JSONObject(BackupJson.encodeManifest(fullBackupManifest()))
        transform(root)
        return root.toString()
    }

    private fun itemVariant(transform: (BackupItem) -> BackupItem): BackupSnapshot {
        val base = fullBackupSnapshot()
        return base.copy(
            items = base.items.mapIndexed { index, item -> if (index == 0) transform(item) else item },
        )
    }

    private fun wearVariant(transform: (BackupWear) -> BackupWear): BackupSnapshot {
        val base = fullBackupSnapshot()
        return base.copy(
            wears = base.wears.mapIndexed { index, wear -> if (index == 0) transform(wear) else wear },
        )
    }

    @Test
    fun `valid snapshot passes`() {
        val snapshot = fullBackupSnapshot()
        validate(snapshot, fullBackupManifest(snapshot))
    }

    @Test
    fun `empty backup with zero counts is valid`() {
        val empty = BackupSnapshot()
        BackupValidator.validate(empty, fullBackupManifest(empty), emptyList())
    }

    @Test
    fun `unknown schema version is rejected`() {
        assertRejected(BackupErrorReason.UNSUPPORTED_SCHEMA) {
            BackupJson.decodeManifest(mutateManifest { it.put("version", 2) })
        }
        val snapshot = fullBackupSnapshot()
        assertRejected(BackupErrorReason.UNSUPPORTED_SCHEMA) {
            BackupValidator.validate(snapshot, fullBackupManifest(snapshot).copy(version = 2))
        }
    }

    @Test
    fun `unknown format is rejected`() {
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decodeManifest(mutateManifest { it.put("format", "other-backup") })
        }
        val snapshot = fullBackupSnapshot()
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupValidator.validate(snapshot, fullBackupManifest(snapshot).copy(format = "other-backup"))
        }
    }

    @Test
    fun `corrupt json is rejected`() {
        assertRejected(BackupErrorReason.CORRUPT_JSON) { BackupJson.decode("{not json") }
        assertRejected(BackupErrorReason.CORRUPT_JSON) { BackupJson.decodeManifest("[]") }
    }

    @Test
    fun `missing or invalid manifest fields are rejected`() {
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decodeManifest(mutateManifest { it.remove("appVersion") })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decodeManifest(mutateManifest { it.getJSONObject("counts").remove("wears") })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decodeManifest(mutateManifest { it.getJSONObject("counts").put("items", -1) })
        }
        val snapshot = fullBackupSnapshot()
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupValidator.validate(snapshot, fullBackupManifest(snapshot).copy(appVersion = " "))
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupValidator.validate(snapshot, fullBackupManifest(snapshot).copy(createdAt = "yesterday"))
        }
    }

    @Test
    fun `invalid enum value is rejected`() {
        val invalidKind = mutateData { root ->
            root.getJSONArray("compartments").getJSONObject(0).put("kind", "cabinet")
        }
        assertRejected(BackupErrorReason.INVALID_DATA) { BackupJson.decode(invalidKind) }
        val invalidCategory = mutateData { root ->
            root.getJSONArray("items").getJSONObject(0).put("category", "pull")
        }
        assertRejected(BackupErrorReason.INVALID_DATA) { BackupJson.decode(invalidCategory) }
        val invalidCondition = mutateData { root ->
            root.getJSONArray("items").getJSONObject(0).put("condition", "mint")
        }
        assertRejected(BackupErrorReason.INVALID_DATA) { BackupJson.decode(invalidCondition) }
        val invalidStatus = mutateData { root ->
            root.getJSONArray("items").getJSONObject(0).put("status", "archive")
        }
        assertRejected(BackupErrorReason.INVALID_DATA) { BackupJson.decode(invalidStatus) }
    }

    @Test
    fun `missing required field or invalid type is rejected`() {
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decode(mutateData { root -> root.getJSONArray("items").getJSONObject(0).remove("name") })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decode(mutateData { root -> root.getJSONArray("wardrobes").getJSONObject(0).remove("uuid") })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decode(mutateData { root -> root.getJSONArray("items").getJSONObject(0).put("name", 42) })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decode(mutateData { root -> root.remove("wears") })
        }
        assertRejected(BackupErrorReason.INVALID_DATA) {
            BackupJson.decode(mutateData { root -> root.getJSONArray("items").put("not an object") })
        }
    }

    @Test
    fun `every orphan reference is rejected`() {
        val base = fullBackupSnapshot()
        val cases: List<Pair<String, (BackupSnapshot) -> BackupSnapshot>> = listOf(
            "compartment->wardrobe" to { s ->
                s.copy(
                    compartments = s.compartments.mapIndexed { index, compartment ->
                        if (index == 0) compartment.copy(wardrobeUuid = "missing") else compartment
                    },
                )
            },
            "item->compartment" to { s ->
                s.copy(
                    items = s.items.mapIndexed { index, item ->
                        if (index == 0) item.copy(compartmentUuid = "missing") else item
                    },
                )
            },
            "itemPhoto->item" to { s ->
                s.copy(
                    itemPhotos = s.itemPhotos.mapIndexed { index, photo ->
                        if (index == 0) photo.copy(itemUuid = "missing") else photo
                    },
                )
            },
            "wear->item" to { s ->
                s.copy(
                    wears = s.wears.mapIndexed { index, wear ->
                        if (index == 0) wear.copy(itemUuid = "missing") else wear
                    },
                )
            },
        )
        for ((label, mutate) in cases) {
            val mutated = mutate(base)
            val error = assertThrows("expected rejection for $label", BackupException::class.java) {
                validate(mutated)
            }
            assertEquals("reason for $label", BackupErrorReason.BROKEN_REFERENCE, error.reason)
        }
    }

    @Test
    fun `duplicate or blank uuids are rejected`() {
        val base = fullBackupSnapshot()
        assertInvalid(
            base.copy(
                wardrobes = base.wardrobes.mapIndexed { index, wardrobe ->
                    if (index == 1) wardrobe.copy(uuid = "wardrobe-1") else wardrobe
                },
            ),
        )
        assertInvalid(
            base.copy(
                wears = base.wears.mapIndexed { index, wear ->
                    if (index == 0) wear.copy(uuid = " ") else wear
                },
            ),
        )
        assertInvalid(
            base.copy(
                items = base.items.mapIndexed { index, item ->
                    if (index == 1) item.copy(uuid = "item-1") else item
                },
            ),
        )
    }

    @Test
    fun `duplicate wear day and duplicate photo file name are rejected`() {
        val base = fullBackupSnapshot()
        assertInvalid(base.copy(wears = base.wears + base.wears[0].copy(uuid = "wear-3")))
        assertRejected(BackupErrorReason.INVALID_PHOTO) {
            validate(base.copy(itemPhotos = base.itemPhotos + base.itemPhotos[0].copy(uuid = "photo-3")))
        }
    }

    @Test
    fun `manifest counters mismatch is rejected`() {
        val snapshot = fullBackupSnapshot()
        val manifest = fullBackupManifest(snapshot)
        val bad = manifest.copy(counts = manifest.counts.copy(items = manifest.counts.items + 1))
        assertRejected(BackupErrorReason.COUNTS_MISMATCH) { validate(snapshot, bad) }
    }

    @Test
    fun `entity limits are enforced`() {
        val base = fullBackupSnapshot()
        val tooManyWardrobes = base.copy(
            wardrobes = (0..BackupValidator.MAX_WARDROBES).map { index ->
                base.wardrobes[0].copy(uuid = "wardrobe-$index")
            },
        )
        val error = assertThrows(BackupException::class.java) { validate(tooManyWardrobes) }
        assertEquals(BackupErrorReason.TOO_LARGE, error.reason)
    }

    @Test
    fun `invalid or mismatched photos are rejected`() {
        val base = fullBackupSnapshot()
        assertRejected(BackupErrorReason.INVALID_PHOTO) {
            validate(base.copy(itemPhotos = listOf(base.itemPhotos[0].copy(fileName = "../secret.jpg"))))
        }
        assertRejected(BackupErrorReason.INVALID_PHOTO) {
            validate(base.copy(itemPhotos = listOf(base.itemPhotos[0].copy(fileName = "vintages/photo.jpg"))))
        }
        assertRejected(BackupErrorReason.INVALID_PHOTO) {
            BackupValidator.validate(
                base,
                fullBackupManifest(base),
                base.itemPhotos.drop(1).map { it.fileName },
            )
        }
        assertRejected(BackupErrorReason.INVALID_PHOTO) {
            BackupValidator.validate(
                base,
                fullBackupManifest(base),
                base.itemPhotos.map { it.fileName } + "items/item-1/extra.jpg",
            )
        }
    }

    @Test
    fun `photo path rules reject traversal and foreign roots`() {
        assertTrue(BackupValidator.isValidPhotoPath("items/item-1/photo-1.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath(""))
        assertFalse(BackupValidator.isValidPhotoPath("items/item-1"))
        assertFalse(BackupValidator.isValidPhotoPath("items/item-1.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("/items/item-1/photo.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("items/../photo.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("items/item-1/.."))
        assertFalse(BackupValidator.isValidPhotoPath("items\\item-1\\photo.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("items//photo.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("items/item-1/photo.jpg\u0000"))
        assertFalse(BackupValidator.isValidPhotoPath("vintages/item-1/photo.jpg"))
        assertFalse(BackupValidator.isValidPhotoPath("items/" + "x".repeat(240) + "/photo.jpg"))
    }

    @Test
    fun `invalid dates are rejected`() {
        assertInvalid(itemVariant { it.copy(purchaseDate = "2027-02-30") })
        assertInvalid(itemVariant { it.copy(saleDate = "15.12.2026") })
        assertInvalid(itemVariant { it.copy(createdAt = "not-a-timestamp") })
        assertInvalid(itemVariant { it.copy(updatedAt = "2027-01-01") })
        assertInvalid(wearVariant { it.copy(wornOn = "2026-13-01") })
        assertInvalid(wearVariant { it.copy(createdAt = "2026-12-01") })
    }

    @Test
    fun `invalid currencies are rejected`() {
        assertInvalid(itemVariant { it.copy(purchaseCurrency = "EURO") })
        assertInvalid(itemVariant { it.copy(purchaseCurrency = "chf") })
        assertInvalid(itemVariant { it.copy(purchaseCurrency = null) })
        assertInvalid(itemVariant { it.copy(askingCurrency = "12") })
        assertInvalid(itemVariant { it.copy(saleCurrency = null, salePrice = 10.0) })
    }

    @Test
    fun `invalid seasons quantity prices and names are rejected`() {
        assertInvalid(itemVariant { it.copy(seasons = 16) })
        assertInvalid(itemVariant { it.copy(seasons = -1) })
        assertInvalid(itemVariant { it.copy(quantity = 0) })
        assertInvalid(itemVariant { it.copy(quantity = 1000) })
        assertInvalid(itemVariant { it.copy(purchasePrice = -1.0) })
        assertInvalid(itemVariant { it.copy(askingPrice = -0.5) })
        assertInvalid(itemVariant { it.copy(name = "  ") })
        val base = fullBackupSnapshot()
        assertInvalid(
            base.copy(
                wardrobes = base.wardrobes.mapIndexed { index, wardrobe ->
                    if (index == 0) wardrobe.copy(name = " ") else wardrobe
                },
            ),
        )
    }
}
