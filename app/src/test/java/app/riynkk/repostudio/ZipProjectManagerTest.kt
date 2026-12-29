package app.riynkk.repostudio

import app.riynkk.repostudio.data.GitBlobUtils
import app.riynkk.repostudio.data.ZipCore
import app.riynkk.repostudio.data.ZipLimits
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipProjectManagerTest {

    private fun buildZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out, Charsets.UTF_8).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun buildDuplicateZip(): ByteArray {
        // ZipOutputStream rejects duplicate names on write; patch raw header bytes
        // to produce a real ZIP containing two identical entries.
        val raw = buildZip(
            "repo/a.txt" to "lama".toByteArray(),
            "repo/b.txt" to "baru".toByteArray()
        )
        val needle = "repo/b.txt".toByteArray(Charsets.US_ASCII)
        val replacement = "repo/a.txt".toByteArray(Charsets.US_ASCII)
        for (i in 0..(raw.size - needle.size)) {
            if (raw.sliceArray(i until i + needle.size).contentEquals(needle)) {
                System.arraycopy(replacement, 0, raw, i, replacement.size)
            }
        }
        return raw
    }

    @Test
    fun roundTripPreservesTextAndBinaryBytes() {
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x01, 0x02, 0x7F.toByte(), 0xFF.toByte()
        )
        val zipBytes = buildZip(
            "repo-main/README.md" to "Halo dunia".toByteArray(Charsets.UTF_8),
            "repo-main/assets/fake_ext.txt" to pngBytes
        )

        val imported = ZipCore.readZip(ByteArrayInputStream(zipBytes))
        assertEquals("repo-main/", imported.strippedRootPrefix)
        assertEquals("Halo dunia", imported.textContents["README.md"])
        assertTrue(imported.binaryEntries.containsKey("assets/fake_ext.txt"))
        assertArrayEquals(pngBytes, imported.binaryEntries["assets/fake_ext.txt"])

        val exportedOut = ByteArrayOutputStream()
        val updatedText = imported.textContents + ("README.md" to "Halo Android")
        ZipCore.writeZip(exportedOut, updatedText, imported.binaryEntries, imported.strippedRootPrefix)

        val reimported = ZipCore.readZip(ByteArrayInputStream(exportedOut.toByteArray()))
        assertEquals("Halo Android", reimported.textContents["README.md"])
        assertArrayEquals(pngBytes, reimported.binaryEntries["assets/fake_ext.txt"])
    }

    @Test
    fun normalMultiEntryZipDoesNotFalsePositiveOnPrefetchBuffer() {
        // Pseudo-random incompressible payload (~120 KB) alongside small entries
        val randomBytes = ByteArray(120_000) { i -> ((i * 37 + 13) xor (i ushr 3)).toByte() }
        val zipBytes = buildZip(
            "repo/small.txt" to "hi".toByteArray(),
            "repo/data.bin" to randomBytes,
            "repo/README.md" to "Normal README".toByteArray()
        )
        val imported = ZipCore.readZip(ByteArrayInputStream(zipBytes))
        assertEquals(3, imported.files.size)
        assertArrayEquals(randomBytes, imported.binaryEntries["data.bin"])
    }

    @Test(expected = SecurityException::class)
    fun blocksStreamZipBombByCompressionRatio() {
        // Highly compressible 500 KB payload of zeros -> ~500x compression ratio
        val zeros = ByteArray(500_000) { 0 }
        val zipBytes = buildZip("bomb/zeros.txt" to zeros)
        ZipCore.readZip(
            ByteArrayInputStream(zipBytes),
            limits = ZipLimits(maxCompressionRatio = 50.0)
        )
    }

    @Test
    fun readZipFileUsesExactCentralDirectoryForNormalZip() {
        val temp = File.createTempFile("repostudio_test_ok_", ".zip")
        try {
            val payload = ByteArray(120_000) { i -> ((i * 73 + 19) xor (i ushr 2)).toByte() }
            temp.writeBytes(buildZip("repo/payload.bin" to payload, "repo/a.txt" to "ok".toByteArray()))
            val imported = ZipCore.readZipFile(temp)
            assertEquals(2, imported.files.size)
            assertArrayEquals(payload, imported.binaryEntries["payload.bin"])
        } finally {
            temp.delete()
        }
    }

    @Test(expected = SecurityException::class)
    fun readZipFileBlocksZipBombByExactRatio() {
        val temp = File.createTempFile("repostudio_test_bomb_", ".zip")
        try {
            temp.writeBytes(buildZip("bomb/zeros.txt" to ByteArray(500_000) { 0 }))
            ZipCore.readZipFile(temp, limits = ZipLimits(maxCompressionRatio = 50.0))
        } finally {
            temp.delete()
        }
    }

    @Test(expected = SecurityException::class)
    fun blocksArchiveBombByMaxSingleEntryBytes() {
        val zipBytes = buildZip("big.bin" to ByteArray(2048) { 1 })
        ZipCore.readZip(ByteArrayInputStream(zipBytes), limits = ZipLimits(maxSingleEntryBytes = 1024))
    }

    @Test(expected = SecurityException::class)
    fun blocksArchiveBombByMaxTotalBytes() {
        val zipBytes = buildZip(
            "a.bin" to ByteArray(800) { 1 },
            "b.bin" to ByteArray(800) { 2 }
        )
        ZipCore.readZip(ByteArrayInputStream(zipBytes), limits = ZipLimits(maxTotalBytes = 1000))
    }

    @Test(expected = SecurityException::class)
    fun blocksArchiveBombByMaxEntries() {
        val entries = (1..10).map { "f$it.txt" to "x".toByteArray() }.toTypedArray()
        val zipBytes = buildZip(*entries)
        ZipCore.readZip(ByteArrayInputStream(zipBytes), limits = ZipLimits(maxEntries = 5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZipSlipParentTraversal() {
        val zipBytes = buildZip("../../evil.sh" to "echo nope".toByteArray())
        ZipCore.readZip(ByteArrayInputStream(zipBytes))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAbsolutePathEntry() {
        ZipCore.sanitizeEntryPath("/etc/passwd")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWindowsDrivePath() {
        ZipCore.sanitizeEntryPath("C:\\Windows\\system32\\cmd.exe")
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsDuplicateEntriesByDefault() {
        val raw = buildDuplicateZip()
        ZipCore.readZip(ByteArrayInputStream(raw))
    }

    @Test
    fun warnsOnDuplicateEntriesWhenOptedOutOfStrictMode() {
        val raw = buildDuplicateZip()
        val imported = ZipCore.readZip(ByteArrayInputStream(raw), rejectDuplicates = false)
        assertEquals("baru", imported.textContents["a.txt"])
        assertTrue(imported.warnings.isNotEmpty())
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsFileDirectoryPathCollision() {
        val zipBytes = buildZip(
            "repo/app" to "file".toByteArray(),
            "repo/app/build.gradle.kts" to "nested".toByteArray()
        )
        ZipCore.readZip(ByteArrayInputStream(zipBytes))
    }

    @Test
    fun preservesUnicodeFilenamesAndContent() {
        val zipBytes = buildZip(
            "repo/catatan/日本語.txt" to "Halo 日本語 & café".toByteArray(Charsets.UTF_8)
        )
        val imported = ZipCore.readZip(ByteArrayInputStream(zipBytes))
        assertEquals("Halo 日本語 & café", imported.textContents["catatan/日本語.txt"])
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsCorruptedOrNonZipData() {
        ZipCore.readZip(ByteArrayInputStream("bukan file zip".toByteArray()))
    }

    @Test
    fun binaryDetectionDistinguishesTextAndBinary() {
        assertFalse(GitBlobUtils.isBinaryContent("fun main() = println(\"hi\")".toByteArray(Charsets.UTF_8)))
        assertTrue(GitBlobUtils.isBinaryContent(byteArrayOf(0x00, 0x01, 0x02)))
        assertFalse(GitBlobUtils.isBinaryContent(ByteArray(0)))
    }
}
