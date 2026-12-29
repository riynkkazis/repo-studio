package app.riynkk.repostudio.data

data class AssetItem(
    val path: String,
    val format: String,
    val sizeBytes: Long,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val isDrawableXml: Boolean = false,
    val warning: String? = null
) {
    val name: String get() = path.substringAfterLast('/')
    val resourceBaseName: String get() = name.substringBeforeLast('.')
}

object AssetEngine {

    private val ASSET_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "svg")

    fun listAssets(files: List<RepoFile>, binaryEntries: Map<String, ByteArray>): List<AssetItem> {
        return files.mapNotNull { file ->
            val ext = file.extension
            val inDrawable = file.path.contains("/drawable") || file.path.contains("/mipmap")
            val isAsset = ext in ASSET_EXTS || (inDrawable && ext == "xml")
            if (!isAsset) return@mapNotNull null

            val bytes = binaryEntries[file.path]
            val format = if (bytes != null) detectFormat(bytes, ext) else ext.uppercase()
            val dims = if (bytes != null) readImageDimensions(bytes) else null
            val warning = if (format == "SVG") {
                "SVG tidak dapat dipakai langsung sebagai Android drawable; konversi ke Vector Drawable XML dulu."
            } else null

            AssetItem(
                path = file.path,
                format = format,
                sizeBytes = bytes?.size?.toLong() ?: file.size,
                widthPx = dims?.first,
                heightPx = dims?.second,
                isDrawableXml = ext == "xml",
                warning = warning
            )
        }.sortedBy { it.path.lowercase() }
    }

    /**
     * Checks XML and Kotlin/Java sources for resource references to the asset
     * (e.g. R.drawable.icon, @drawable/icon, R.mipmap.ic_launcher, @mipmap/ic_launcher).
     */
    fun findResourceReferences(assetPath: String, textContents: Map<String, String>): List<String> {
        val baseName = assetPath.substringAfterLast('/').substringBeforeLast('.')
        if (baseName.isBlank()) return emptyList()
        val refRegex = Regex("""(?:R\.(?:drawable|mipmap)\.${Regex.escape(baseName)}\b|@(?:drawable|mipmap)/${Regex.escape(baseName)}\b)""")
        return textContents.entries
            .filter { (path, content) -> path != assetPath && refRegex.containsMatchIn(content) }
            .map { it.key }
            .sorted()
    }

    fun detectFormat(bytes: ByteArray, fallbackExt: String = ""): String {
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) return "PNG"
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        ) return "JPEG"
        if (bytes.size >= 4 &&
            bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == '8'.code.toByte()
        ) return "GIF"
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) return "WEBP"
        val head = String(bytes.copyOf(minOf(bytes.size, 128)), Charsets.UTF_8)
        if (head.contains("<svg", ignoreCase = true)) return "SVG"
        if (head.contains("<vector", ignoreCase = true) || head.contains("<adaptive-icon", ignoreCase = true)) return "XML Drawable"
        return fallbackExt.uppercase().ifBlank { "BIN" }
    }

    fun readImageDimensions(bytes: ByteArray): Pair<Int, Int>? {
        if (bytes.size >= 24 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) {
            val w = ((bytes[16].toInt() and 0xFF) shl 24) or
                ((bytes[17].toInt() and 0xFF) shl 16) or
                ((bytes[18].toInt() and 0xFF) shl 8) or
                (bytes[19].toInt() and 0xFF)
            val h = ((bytes[20].toInt() and 0xFF) shl 24) or
                ((bytes[21].toInt() and 0xFF) shl 16) or
                ((bytes[22].toInt() and 0xFF) shl 8) or
                (bytes[23].toInt() and 0xFF)
            if (w > 0 && h > 0) return w to h
        }
        if (bytes.size >= 10 &&
            bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == '8'.code.toByte()
        ) {
            val w = (bytes[6].toInt() and 0xFF) or ((bytes[7].toInt() and 0xFF) shl 8)
            val h = (bytes[8].toInt() and 0xFF) or ((bytes[9].toInt() and 0xFF) shl 8)
            if (w > 0 && h > 0) return w to h
        }
        return null
    }
}
