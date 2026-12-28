package app.riynkk.repostudio.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedZipProject(
    val files: List<RepoFile>,
    val textContents: Map<String, String>,
    val binaryEntries: Map<String, ByteArray>
)

class ZipProjectManager(private val context: Context) {

    suspend fun importZip(uri: Uri): ImportedZipProject = withContext(Dispatchers.IO) {
        val files = mutableListOf<RepoFile>()
        val textMap = mutableMapOf<String, String>()
        val binaryMap = mutableMapOf<String, ByteArray>()

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val path = entry.name.trimStart('/')
                        val bytes = readBytes(zis)
                        val isBin = GitHubApi.isLikelyBinary(path)
                        files.add(RepoFile(path = path, size = bytes.size.toLong(), isBinary = isBin))
                        if (isBin) {
                            binaryMap[path] = bytes
                        } else {
                            textMap[path] = String(bytes, Charsets.UTF_8)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Tidak dapat membuka file ZIP.")

        ImportedZipProject(
            files = files.sortedBy { it.path.lowercase() },
            textContents = textMap,
            binaryEntries = binaryMap
        )
    }

    suspend fun exportZip(
        targetUri: Uri,
        textContents: Map<String, String>,
        binaryEntries: Map<String, ByteArray>
    ) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            ZipOutputStream(out).use { zos ->
                for ((path, content) in textContents) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                for ((path, bytes) in binaryEntries) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        } ?: throw IllegalStateException("Tidak dapat menyimpan file ZIP.")
    }

    private fun readBytes(zis: ZipInputStream): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var len: Int
        while (zis.read(buffer).also { len = it } != -1) {
            out.write(buffer, 0, len)
        }
        return out.toByteArray()
    }
}
