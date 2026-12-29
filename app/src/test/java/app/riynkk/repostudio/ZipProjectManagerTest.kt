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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipProjectManagerTest {

    private fun buildZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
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
        // Content-based detection must flag PNG magic bytes even with .txt extension
        assertTrue(imported.binaryEntries.containsKey("assets/fake_ext.txt"))
        assertArrayEquals(pngBytes, imported.binaryEntries["assets/fake_ext.txt"])

        val exportedOut = ByteArrayOutputStream()
        val updatedText = imported.textContents + ("README.md" to "Halo Android")
        ZipCore.writeZip(exportedOut, updatedText, imported.binaryEntries, imported.strippedRootPrefix)

        val reimported = ZipCore.readZip(ByteArrayInputStream(exportedOut.toByteArray()))
        assertEquals("Halo Android", reimported.textContents["README.md"])
        assertArrayEquals(pngBytes, reimported.binaryEntries["assets/fake_ext.txt"])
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

    @Test
    fun warnsOnDuplicateEntries() {
        // ZipOutputStream rejects duplicate names on write; write distinct same-length name
        // then patch raw header bytes to produce a real ZIP containing two identical entries.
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
        val imported = ZipCore.readZip(ByteArrayInputStream(raw))
        assertEquals("baru", imported.textContents["a.txt"])
        assertTrue(imported.warnings.isNotEmpty())
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsCorruptedOrNonZipData() {
        ZipCore.readZip(ByteArrayInputStream("bukan file zip".toByteArray()))
    }

    @Test(expected = SecurityException::class)
    fun blocksArchiveBombByMaxEntries() {
        val entries = (1..10).map { "f$it.txt" to "x".toByteArray() }.toTypedArray()
        val zipBytes = buildZip(*entries)
        ZipCore.readZip(ByteArrayInputStream(zipBytes), limits = ZipLimits(maxEntries = 5))
    }

    @Test
    fun binaryDetectionDistinguishesTextAndBinary() {
        assertFalse(GitBlobUtils.isBinaryContent("fun main() = println(\"hi\")".toByteArray(Charsets.UTF_8)))
        assertTrue(GitBlobUtils.isBinaryContent(byteArrayOf(0x00, 0x01, 0x02)))
        assertFalse(GitBlobUtils.isBinaryContent(ByteArray(0)))
    }
}
