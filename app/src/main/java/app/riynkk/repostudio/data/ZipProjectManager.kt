package app.riynkk.repostudio.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedZipProject(
    val files: List<RepoFile>,
    val textContents: Map<String, String>,
    val binaryEntries: Map<String, ByteArray>,
    val warnings: List<String> = emptyList(),
    val strippedRootPrefix: String? = null
)

data class ZipLimits(
    val maxEntries: Int = 5_000,
    val maxSingleEntryBytes: Long = 25L * 1024L * 1024L,
    val maxTotalBytes: Long = 100L * 1024L * 1024L,
    val maxCompressionRatio: Double = 100.0
)

/**
 * Pure-JVM ZIP engine (fully unit-testable without Android Context).
 * Handles:
 * - Path traversal / Zip Slip prevention
 * - Archive bomb protection (entry count, single/total size, ratio)
 * - Duplicate entry detection
 * - Corrupted ZIP handling
 * - Content-based binary sniffing (not extension-only)
 * - Raw byte preservation for binary assets
 */
object ZipCore {

    fun sanitizeEntryPath(rawName: String): String {
        val normalized = rawName.replace('\\', '/').trim()
        require(normalized.isNotBlank()) { "Nama entry ZIP kosong." }
        require(!normalized.contains('\u0000')) { "Nama entry ZIP mengandung karakter NUL." }
        require(!normalized.startsWith("/")) { "Path absolut tidak diizinkan (Zip Slip): $rawName" }
        require(!Regex("^[A-Za-z]:").containsMatchIn(normalized)) {
            "Path drive Windows tidak diizinkan (Zip Slip): $rawName"
        }
        val segments = normalized.split('/')
        require(segments.none { it == ".." }) { "Path traversal tidak diizinkan (Zip Slip): $rawName" }
        val clean = segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
        require(clean.isNotBlank()) { "Path entry ZIP tidak valid: $rawName" }
        return clean
    }

    fun readZip(
        inputStream: InputStream,
        limits: ZipLimits = ZipLimits(),
        stripSingleRootPrefix: Boolean = true
    ): ImportedZipProject {
        val rawEntries = linkedMapOf<String, ByteArray>()
        val warnings = mutableListOf<String>()
        var entryCount = 0
        var totalBytes = 0L

        try {
            ZipInputStream(inputStream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > limits.maxEntries) {
                        throw SecurityException("Arsip melebihi batas maksimal ${limits.maxEntries} file (potensi archive bomb).")
                    }

                    if (!entry.isDirectory) {
                        val safePath = sanitizeEntryPath(entry.name)
                        val bytes = readEntryBounded(
                            zis = zis,
                            entry = entry,
                            limits = limits,
                            currentTotal = totalBytes
                        )
                        totalBytes += bytes.size

                        if (rawEntries.containsKey(safePath)) {
                            warnings.add("File duplikat ditemukan dan ditimpa oleh entry terbaru: $safePath")
                        }
                        rawEntries[safePath] = bytes
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (e: ZipException) {
            throw IllegalStateException("File ZIP rusak atau tidak valid: ${e.message ?: "format tidak dikenal"}", e)
        }

        if (entryCount == 0 && rawEntries.isEmpty()) {
            throw IllegalStateException("File ZIP kosong atau bukan arsip ZIP yang valid.")
        }

        val rootPrefix = if (stripSingleRootPrefix) {
            GitSyncEngine.stripGitHubRootPrefix(rawEntries.keys)
        } else null

        val files = mutableListOf<RepoFile>()
        val textMap = linkedMapOf<String, String>()
        val binaryMap = linkedMapOf<String, ByteArray>()

        for ((origPath, bytes) in rawEntries) {
            val finalPath = if (rootPrefix != null && origPath.startsWith(rootPrefix)) {
                origPath.removePrefix(rootPrefix)
            } else {
                origPath
            }
            if (finalPath.isBlank()) continue

            val isBinary = GitBlobUtils.isBinaryContent(bytes)
            val blobSha = GitBlobUtils.computeBlobSha(bytes)
            files.add(RepoFile(path = finalPath, size = bytes.size.toLong(), isBinary = isBinary, blobSha = blobSha))
            if (isBinary) {
                binaryMap[finalPath] = bytes
            } else {
                textMap[finalPath] = String(bytes, Charsets.UTF_8)
            }
        }

        return ImportedZipProject(
            files = files.sortedBy { it.path.lowercase() },
            textContents = textMap,
            binaryEntries = binaryMap,
            warnings = warnings,
            strippedRootPrefix = rootPrefix
        )
    }

    fun writeZip(
        outputStream: OutputStream,
        textContents: Map<String, String>,
        binaryEntries: Map<String, ByteArray>,
        rootPrefix: String? = null
    ) {
        val prefix = rootPrefix?.trimStart('/')?.let { if (it.isNotEmpty() && !it.endsWith('/')) "$it/" else it }.orEmpty()
        ZipOutputStream(outputStream).use { zos ->
            val allPaths = (textContents.keys + binaryEntries.keys).toSortedSet()
            for (path in allPaths) {
                val safePath = sanitizeEntryPath(path)
                val entryName = prefix + safePath
                zos.putNextEntry(ZipEntry(entryName))
                val bin = binaryEntries[path]
                if (bin != null) {
                    zos.write(bin)
                } else {
                    zos.write(textContents[path].orEmpty().toByteArray(Charsets.UTF_8))
                }
                zos.closeEntry()
            }
        }
    }

    private fun readEntryBounded(
        zis: ZipInputStream,
        entry: ZipEntry,
        limits: ZipLimits,
        currentTotal: Long
    ): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var entryBytes = 0L
        var len: Int

        while (zis.read(buffer).also { len = it } != -1) {
            entryBytes += len
            if (entryBytes > limits.maxSingleEntryBytes) {
                throw SecurityException("File '${entry.name}' melebihi batas ukuran maksimal (potensi archive bomb).")
            }
            if (currentTotal + entryBytes > limits.maxTotalBytes) {
                throw SecurityException("Total ukuran arsip setelah diekstrak melebihi batas ${limits.maxTotalBytes / (1024 * 1024)} MB.")
            }
            val compressed = entry.compressedSize
            if (compressed > 0 && entryBytes > 100_000) {
                val ratio = entryBytes.toDouble() / compressed.toDouble()
                if (ratio > limits.maxCompressionRatio) {
                    throw SecurityException("Rasio kompresi '${entry.name}' tidak wajar (${"%.1f".format(ratio)}x, potensi zip bomb).")
                }
            }
            out.write(buffer, 0, len)
        }
        return out.toByteArray()
    }
}

class ZipProjectManager(private val context: Context) {

    suspend fun importZip(uri: Uri): ImportedZipProject = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipCore.readZip(raw)
        } ?: throw IllegalStateException("Tidak dapat membuka file ZIP.")
    }

    suspend fun exportZip(
        targetUri: Uri,
        textContents: Map<String, String>,
        binaryEntries: Map<String, ByteArray>,
        rootPrefix: String? = null
    ) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            ZipCore.writeZip(out, textContents, binaryEntries, rootPrefix)
        } ?: throw IllegalStateException("Tidak dapat menyimpan file ZIP.")
    }
}
