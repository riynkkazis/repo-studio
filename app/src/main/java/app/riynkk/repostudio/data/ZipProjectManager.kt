package app.riynkk.repostudio.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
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

private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
    @Volatile
    var bytesRead: Long = 0L
        private set

    override fun read(): Int {
        val b = super.read()
        if (b != -1) bytesRead++
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = super.read(b, off, len)
        if (n > 0) bytesRead += n
        return n
    }
}

/**
 * Pure-JVM hardened ZIP engine:
 * - Rejects Zip Slip / path traversal / absolute & Windows drive paths
 * - Rejects duplicate entries by default (strict mode)
 * - Detects file vs directory path collisions (e.g. "foo" and "foo/bar.txt")
 * - `readZipFile(File)` reads exact Central Directory compressed sizes via ZipFile (no ZipInputStream buffer skew)
 * - `readZip(InputStream)` accounts for ZipInputStream's 512-byte prefetch buffer and checks cumulative ratio
 * - Enforces entry count, per-file size, total extracted size, and compression ratio limits
 * - Content-based binary sniffing (never relies solely on extension)
 */
object ZipCore {

    private const val STREAM_PREFETCH_BUFFER_BYTES = 512L
    private const val RATIO_CHECK_MIN_ENTRY_BYTES = 100_000L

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

    fun detectFileDirectoryCollisions(paths: Collection<String>) {
        val fileSet = paths.toSet()
        val dirSet = mutableSetOf<String>()
        for (path in fileSet) {
            var idx = path.indexOf('/')
            while (idx != -1) {
                dirSet.add(path.substring(0, idx))
                idx = path.indexOf('/', idx + 1)
            }
        }
        val collisions = fileSet.intersect(dirSet)
        if (collisions.isNotEmpty()) {
            throw IllegalStateException("Benturan path file dan direktori ditemukan di ZIP: ${collisions.first()}")
        }
    }

    /**
     * Exact Central-Directory reader using [ZipFile].
     * Eliminates ZipInputStream prefetch-buffer skew when measuring per-entry compression ratios.
     */
    fun readZipFile(
        file: File,
        limits: ZipLimits = ZipLimits(),
        stripSingleRootPrefix: Boolean = true,
        rejectDuplicates: Boolean = true
    ): ImportedZipProject {
        val rawEntries = linkedMapOf<String, ByteArray>()
        val warnings = mutableListOf<String>()
        var entryCount = 0
        var totalBytes = 0L

        try {
            ZipFile(file, Charsets.UTF_8).use { zipFile ->
                val entries = zipFile.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++
                    if (entryCount > limits.maxEntries) {
                        throw SecurityException("Arsip melebihi batas maksimal ${limits.maxEntries} file (potensi archive bomb).")
                    }
                    if (!entry.isDirectory) {
                        val safePath = sanitizeEntryPath(entry.name)
                        if (rawEntries.containsKey(safePath)) {
                            if (rejectDuplicates) {
                                throw IllegalStateException("Entry ZIP duplikat ditolak demi keamanan data: $safePath")
                            } else {
                                warnings.add("File duplikat ditimpa oleh entry terbaru: $safePath")
                            }
                        }

                        val bytes = zipFile.getInputStream(entry).use { entryStream ->
                            readBoundedFromKnownEntry(
                                stream = entryStream,
                                entry = entry,
                                limits = limits,
                                currentTotal = totalBytes
                            )
                        }
                        totalBytes += bytes.size
                        rawEntries[safePath] = bytes
                    }
                }
            }
        } catch (e: ZipException) {
            throw IllegalStateException("File ZIP rusak atau tidak valid: ${e.message ?: "format tidak dikenal"}", e)
        }

        if (entryCount == 0 || rawEntries.isEmpty()) {
            throw IllegalStateException("File ZIP kosong atau bukan arsip ZIP berisi file yang valid.")
        }

        return finalizeProject(rawEntries, warnings, stripSingleRootPrefix)
    }

    /**
     * Streaming ZIP reader for pure [InputStream] inputs.
     * Accounts for ZipInputStream's internal 512-byte prefetch buffer so buffered bytes
     * from a neighboring entry do not cause false-positive compression ratio spikes,
     * while enforcing cumulative and large-entry compression ratio checks to stop zip bombs.
     */
    fun readZip(
        inputStream: InputStream,
        limits: ZipLimits = ZipLimits(),
        stripSingleRootPrefix: Boolean = true,
        rejectDuplicates: Boolean = true
    ): ImportedZipProject {
        val rawEntries = linkedMapOf<String, ByteArray>()
        val warnings = mutableListOf<String>()
        var entryCount = 0
        var totalBytes = 0L

        val counting = CountingInputStream(inputStream)
        try {
            ZipInputStream(counting, Charsets.UTF_8).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > limits.maxEntries) {
                        throw SecurityException("Arsip melebihi batas maksimal ${limits.maxEntries} file (potensi archive bomb).")
                    }

                    if (!entry.isDirectory) {
                        val safePath = sanitizeEntryPath(entry.name)
                        if (rawEntries.containsKey(safePath)) {
                            if (rejectDuplicates) {
                                throw IllegalStateException("Entry ZIP duplikat ditolak demi keamanan data: $safePath")
                            } else {
                                warnings.add("File duplikat ditimpa oleh entry terbaru: $safePath")
                            }
                        }

                        val compressedStart = counting.bytesRead
                        val bytes = readEntryBounded(
                            zis = zis,
                            entry = entry,
                            limits = limits,
                            currentTotal = totalBytes,
                            countingStream = counting,
                            compressedStart = compressedStart
                        )
                        totalBytes += bytes.size
                        rawEntries[safePath] = bytes
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (e: ZipException) {
            throw IllegalStateException("File ZIP rusak atau tidak valid: ${e.message ?: "format tidak dikenal"}", e)
        }

        if (entryCount == 0 || rawEntries.isEmpty()) {
            throw IllegalStateException("File ZIP kosong atau bukan arsip ZIP berisi file yang valid.")
        }

        return finalizeProject(rawEntries, warnings, stripSingleRootPrefix)
    }

    private fun finalizeProject(
        rawEntries: Map<String, ByteArray>,
        warnings: List<String>,
        stripSingleRootPrefix: Boolean
    ): ImportedZipProject {
        detectFileDirectoryCollisions(rawEntries.keys)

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
        val allPaths = (textContents.keys + binaryEntries.keys).toSortedSet()
        require(allPaths.isNotEmpty()) { "Tidak ada file untuk diekspor ke ZIP." }
        val sanitizedPaths = allPaths.map { sanitizeEntryPath(it) }
        detectFileDirectoryCollisions(sanitizedPaths)

        val prefix = rootPrefix?.trimStart('/')?.let { if (it.isNotEmpty() && !it.endsWith('/')) "$it/" else it }.orEmpty()
        ZipOutputStream(outputStream, Charsets.UTF_8).use { zos ->
            for (path in allPaths) {
                val safePath = sanitizeEntryPath(path)
                zos.putNextEntry(ZipEntry(prefix + safePath))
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

    private fun readBoundedFromKnownEntry(
        stream: InputStream,
        entry: ZipEntry,
        limits: ZipLimits,
        currentTotal: Long
    ): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var entryBytes = 0L
        var len: Int
        val knownCompressed = entry.compressedSize

        while (stream.read(buffer).also { len = it } != -1) {
            entryBytes += len
            if (entryBytes > limits.maxSingleEntryBytes) {
                throw SecurityException("File '${entry.name}' melebihi batas ukuran maksimal (potensi archive bomb).")
            }
            if (currentTotal + entryBytes > limits.maxTotalBytes) {
                throw SecurityException("Total ukuran arsip setelah diekstrak melebihi batas ${limits.maxTotalBytes / (1024 * 1024)} MB.")
            }
            if (knownCompressed > 0 && entryBytes > RATIO_CHECK_MIN_ENTRY_BYTES) {
                val ratio = entryBytes.toDouble() / knownCompressed.toDouble()
                if (ratio > limits.maxCompressionRatio) {
                    throw SecurityException("Rasio kompresi '${entry.name}' tidak wajar (${"%.1f".format(ratio)}x, potensi zip bomb).")
                }
            }
            out.write(buffer, 0, len)
        }
        return out.toByteArray()
    }

    private fun readEntryBounded(
        zis: ZipInputStream,
        entry: ZipEntry,
        limits: ZipLimits,
        currentTotal: Long,
        countingStream: CountingInputStream,
        compressedStart: Long
    ): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var entryBytes = 0L
        var len: Int

        // Safe amortization threshold so ZipInputStream's 512-byte prefetch skew never triggers false positives
        val bufferedEntryThreshold = maxOf(
            RATIO_CHECK_MIN_ENTRY_BYTES,
            (STREAM_PREFETCH_BUFFER_BYTES * limits.maxCompressionRatio).toLong() * 2L
        )

        while (zis.read(buffer).also { len = it } != -1) {
            entryBytes += len
            if (entryBytes > limits.maxSingleEntryBytes) {
                throw SecurityException("File '${entry.name}' melebihi batas ukuran maksimal (potensi archive bomb).")
            }
            val totalAfter = currentTotal + entryBytes
            if (totalAfter > limits.maxTotalBytes) {
                throw SecurityException("Total ukuran arsip setelah diekstrak melebihi batas ${limits.maxTotalBytes / (1024 * 1024)} MB.")
            }

            // 1. Prefer exact metadata compressedSize when available (> 0)
            if (entry.compressedSize > 0 && entryBytes > RATIO_CHECK_MIN_ENTRY_BYTES) {
                val ratio = entryBytes.toDouble() / entry.compressedSize.toDouble()
                if (ratio > limits.maxCompressionRatio) {
                    throw SecurityException("Rasio kompresi '${entry.name}' tidak wajar (${"%.1f".format(ratio)}x, potensi zip bomb).")
                }
            } else {
                // 2. Fallback: buffer-aware per-entry delta + cumulative stream ratio
                val rawDelta = countingStream.bytesRead - compressedStart
                if (rawDelta > STREAM_PREFETCH_BUFFER_BYTES && entryBytes > RATIO_CHECK_MIN_ENTRY_BYTES) {
                    val ratio = entryBytes.toDouble() / rawDelta.toDouble()
                    if (ratio > limits.maxCompressionRatio) {
                        throw SecurityException("Rasio kompresi '${entry.name}' tidak wajar (${"%.1f".format(ratio)}x, potensi zip bomb).")
                    }
                } else if (entryBytes > bufferedEntryThreshold) {
                    val safeCompressed = rawDelta.coerceAtLeast(1L)
                    val ratio = entryBytes.toDouble() / safeCompressed.toDouble()
                    if (ratio > limits.maxCompressionRatio) {
                        throw SecurityException("Rasio kompresi '${entry.name}' tidak wajar (${"%.1f".format(ratio)}x, potensi zip bomb).")
                    }
                }
            }

            // 3. Cumulative archive ratio guard (immune to per-entry prefetch skew)
            if (totalAfter > bufferedEntryThreshold) {
                val totalCompressed = countingStream.bytesRead.coerceAtLeast(1L)
                val cumulativeRatio = totalAfter.toDouble() / totalCompressed.toDouble()
                if (cumulativeRatio > limits.maxCompressionRatio) {
                    throw SecurityException("Rasio kompresi total arsip tidak wajar (${"%.1f".format(cumulativeRatio)}x, potensi zip bomb).")
                }
            }

            out.write(buffer, 0, len)
        }
        return out.toByteArray()
    }
}

class ZipProjectManager(private val context: Context) {

    suspend fun importZip(uri: Uri): ImportedZipProject = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("repostudio_import_", ".zip", context.cacheDir)
        try {
            val maxArchiveBytes = 100L * 1024L * 1024L
            context.contentResolver.openInputStream(uri)?.use { raw ->
                tempFile.outputStream().use { out ->
                    val buf = ByteArray(8192)
                    var total = 0L
                    var n: Int
                    while (raw.read(buf).also { n = it } != -1) {
                        total += n
                        if (total > maxArchiveBytes) {
                            throw SecurityException("Ukuran file ZIP mentah melebihi batas 100 MB.")
                        }
                        out.write(buf, 0, n)
                    }
                }
            } ?: throw IllegalStateException("Tidak dapat membuka file ZIP.")

            ZipCore.readZipFile(tempFile)
        } finally {
            tempFile.delete()
        }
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
