package ch.cluf.armarium.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun photoFiles(): Map<String, File> {
        val root = temp.newFolder()
        val first = File(root, "items/item-1/photo-1.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val second = File(root, "items/item-1/photo-2.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(5, 6, 7, 8, 9))
        }
        return mapOf(
            "items/item-1/photo-1.jpg" to first,
            "items/item-1/photo-2.jpg" to second,
        )
    }

    private fun writeArchive(snapshot: BackupSnapshot = fullBackupSnapshot()): ByteArray {
        val manifest = fullBackupManifest(snapshot)
        val out = ByteArrayOutputStream()
        BackupArchive.write(out, snapshot, manifest, photoFiles())
        return out.toByteArray()
    }

    private fun zipOf(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun assertRejected(reason: BackupErrorReason, bytes: ByteArray) {
        val staging = File(temp.root, "staging-${System.nanoTime()}")
        val error = assertThrows(BackupException::class.java) {
            BackupArchive.read(ByteArrayInputStream(bytes), staging)
        }
        assertEquals(reason, error.reason)
        assertTrue(error.message!!.isNotBlank())
        assertFalse("staging directory should be removed", staging.exists())
    }

    private fun validEntries(
        snapshot: BackupSnapshot = fullBackupSnapshot(),
        manifest: BackupManifest = fullBackupManifest(snapshot),
        photos: Map<String, ByteArray> = mapOf(
            "items/item-1/photo-1.jpg" to byteArrayOf(1, 2, 3, 4),
            "items/item-1/photo-2.jpg" to byteArrayOf(5, 6, 7, 8, 9),
        ),
    ): MutableMap<String, ByteArray> {
        val entries = linkedMapOf(
            BackupArchive.MANIFEST_NAME to BackupJson.encodeManifest(manifest).toByteArray(Charsets.UTF_8),
            BackupArchive.DATA_NAME to BackupJson.encode(snapshot).toByteArray(Charsets.UTF_8),
        )
        for ((path, bytes) in photos) {
            entries["photos/$path"] = bytes
        }
        return entries
    }

    @Test
    fun `archive round trips data and photos through staging`() {
        val bytes = writeArchive()
        val staging = File(temp.root, "staging-ok")
        val staged = BackupArchive.read(ByteArrayInputStream(bytes), staging)
        assertEquals(fullBackupSnapshot(), staged.snapshot)
        assertEquals(fullBackupManifest(), staged.manifest)
        val first = File(staged.photoDir, "items/item-1/photo-1.jpg")
        val second = File(staged.photoDir, "items/item-1/photo-2.jpg")
        assertTrue(first.isFile)
        assertTrue(second.isFile)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), first.readBytes())
        assertArrayEquals(byteArrayOf(5, 6, 7, 8, 9), second.readBytes())
        assertTrue(staged.stagingDir.exists())
    }

    @Test
    fun `not a zip is rejected`() {
        assertRejected(BackupErrorReason.NOT_A_ZIP, "definitely not a zip".toByteArray())
    }

    @Test
    fun `zip missing manifest is rejected`() {
        val snapshot = fullBackupSnapshot()
        val bytes = zipOf(mapOf(BackupArchive.DATA_NAME to BackupJson.encode(snapshot).toByteArray()))
        assertRejected(BackupErrorReason.MISSING_MANIFEST, bytes)
    }

    @Test
    fun `zip missing data is rejected`() {
        val manifest = fullBackupManifest()
        val bytes = zipOf(
            mapOf(BackupArchive.MANIFEST_NAME to BackupJson.encodeManifest(manifest).toByteArray()),
        )
        assertRejected(BackupErrorReason.MISSING_DATA, bytes)
    }

    @Test
    fun `corrupt data json inside zip is rejected`() {
        val entries = validEntries()
        entries[BackupArchive.DATA_NAME] = "{broken".toByteArray()
        assertRejected(BackupErrorReason.CORRUPT_JSON, zipOf(entries))
    }

    @Test
    fun `unsupported version or wrong format inside zip is rejected`() {
        val snapshot = fullBackupSnapshot()
        val wrongVersion = fullBackupManifest(snapshot).copy(version = 2)
        assertRejected(
            BackupErrorReason.UNSUPPORTED_SCHEMA,
            zipOf(validEntries(snapshot, wrongVersion)),
        )
        val wrongFormat = fullBackupManifest(snapshot).copy(format = "other-backup")
        assertRejected(
            BackupErrorReason.INVALID_DATA,
            zipOf(validEntries(snapshot, wrongFormat)),
        )
    }

    @Test
    fun `orphan reference and counters mismatch inside zip are rejected`() {
        val base = fullBackupSnapshot()
        val orphan = base.copy(
            compartments = base.compartments.mapIndexed { index, compartment ->
                if (index == 0) compartment.copy(wardrobeUuid = "missing") else compartment
            },
        )
        assertRejected(
            BackupErrorReason.BROKEN_REFERENCE,
            zipOf(validEntries(orphan, fullBackupManifest(orphan))),
        )

        val manifest = fullBackupManifest(base)
        val mismatched = manifest.copy(counts = manifest.counts.copy(wardrobes = 99))
        assertRejected(
            BackupErrorReason.COUNTS_MISMATCH,
            zipOf(validEntries(base, mismatched)),
        )
    }

    @Test
    fun `missing or undeclared photo in zip is rejected`() {
        val snapshot = fullBackupSnapshot()
        val manifest = fullBackupManifest(snapshot)
        assertRejected(
            BackupErrorReason.INVALID_PHOTO,
            zipOf(validEntries(snapshot, manifest, photos = emptyMap())),
        )
        val extra = validEntries(snapshot, manifest).apply {
            put("photos/items/item-1/extra.jpg", byteArrayOf(3))
        }
        assertRejected(BackupErrorReason.INVALID_PHOTO, zipOf(extra))
    }

    @Test
    fun `empty photo entry is rejected`() {
        val entries = validEntries(
            photos = mapOf(
                "items/item-1/photo-1.jpg" to ByteArray(0),
                "items/item-1/photo-2.jpg" to byteArrayOf(5, 6, 7, 8, 9),
            ),
        )
        assertRejected(BackupErrorReason.INVALID_PHOTO, zipOf(entries))
    }

    @Test
    fun `unexpected entry and path traversal are rejected`() {
        val unexpected = validEntries().apply {
            put("outbox.json", "[]".toByteArray())
        }
        assertRejected(BackupErrorReason.INVALID_DATA, zipOf(unexpected))

        val traversal = validEntries().apply {
            put("photos/../evil.jpg", byteArrayOf(1))
        }
        assertRejected(BackupErrorReason.INVALID_DATA, zipOf(traversal))

        val invalidPhoto = validEntries().apply {
            put("photos/evil.jpg", byteArrayOf(1))
        }
        assertRejected(BackupErrorReason.INVALID_PHOTO, zipOf(invalidPhoto))
    }

    @Test
    fun `photo staging path matches relative app path`() {
        val bytes = writeArchive()
        val staging = File(temp.root, "staging-paths")
        val staged = BackupArchive.read(ByteArrayInputStream(bytes), staging)
        assertEquals(
            listOf("items/item-1/photo-1.jpg", "items/item-1/photo-2.jpg"),
            staged.snapshot.itemPhotos.map { it.fileName }.sorted(),
        )
        assertTrue(File(staged.photoDir, "items/item-1").isDirectory)
        assertTrue(File(staged.photoDir, "items/item-1/photo-1.jpg").isFile)
    }

    @Test
    fun `photo entry larger than the photo limit is rejected`() {
        val snapshot = fullBackupSnapshot()
        val manifest = fullBackupManifest(snapshot)
        val entries = validEntries(
            snapshot = snapshot,
            manifest = manifest,
            photos = mapOf(
                "items/item-1/photo-1.jpg" to ByteArray(BackupArchive.MAX_PHOTO_BYTES + 1),
                "items/item-1/photo-2.jpg" to byteArrayOf(5, 6, 7, 8, 9),
            ),
        )
        assertRejected(BackupErrorReason.TOO_LARGE, zipOf(entries))
    }
}
