package app.riynkk.repostudio.data

enum class ProjectCategoryId(val title: String, val subtitle: String) {
    IDENTITY("Identitas aplikasi", "Nama dan package"),
    ICONS("Ikon dan logo", "Ikon aplikasi dan logo"),
    SPLASH("Layar awal", "Logo dan tampilan pembuka"),
    ANIMATION("Animasi bergerak", "GIF, Lottie, dan animasi vektor"),
    MEDIA("Gambar dan media", "Gambar, font, dan media"),
    TECHNICAL("Komponen teknis", "Layout, tema, dan resource Android"),
    KOTLIN("Kotlin dan Compose", "Source aplikasi"),
    THEME("Warna dan tema", "Palet, warna, dan mode terang/gelap"),
    TYPOGRAPHY("Tipografi dan font", "Font, typeface, dan konfigurasi teks"),
    SHAPES("Bentuk dan efek", "Shape, sudut, bayangan, dan elevasi"),
    LANGUAGE("Bahasa dan terjemahan", "String, locale, dan berkas terjemahan"),
    LAYOUT("Layout dan halaman", "Screen, view, halaman, dan template"),
    DATA("Data dan penyimpanan", "Database, model, schema, dan migrasi"),
    CONFIG("Konfigurasi proyek", "Tooling, build, dan pengaturan proyek"),
    URLS("Tautan dan URL", "URL, API, unduhan, dan dokumentasi")
}

data class CategorySummary(
    val id: ProjectCategoryId,
    val paths: List<String>
) {
    val count: Int get() = paths.size
}

enum class RebrandMappingType(val label: String) {
    PACKAGE("Package / namespace"),
    IDENTIFIER("Nama / identifier")
}

data class RebrandMapping(
    val id: Int,
    val type: RebrandMappingType = RebrandMappingType.PACKAGE,
    val oldValue: String = "",
    val newValue: String = ""
)

data class MultiRebrandRename(
    val oldPath: String,
    val newPath: String
)

data class MultiRebrandPlan(
    val textChanges: List<RebrandFileChange>,
    val renames: List<MultiRebrandRename>,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)

data class BulkReplaceMatch(
    val path: String,
    val matchCount: Int,
    val oldContent: String,
    val newContent: String
)

data class BulkReplacePlan(
    val query: String,
    val replacement: String,
    val caseSensitive: Boolean,
    val matches: List<BulkReplaceMatch>,
    val totalOccurrences: Int
)

object ProjectInsightsEngine {

    private val URL_REGEX = Regex("""https?://[^\s"'<>)\]]+""")
    private val TEXT_EXTS = setOf(
        "kt", "kts", "java", "xml", "gradle", "json", "yaml", "yml",
        "md", "txt", "html", "css", "js", "ts", "properties", "toml", "pro", "sh"
    )
    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "svg")
    private val FONT_EXTS = setOf("ttf", "otf", "woff", "woff2")

    fun categorizeFiles(
        files: List<RepoFile>,
        textContents: Map<String, String>
    ): List<CategorySummary> {
        val buckets = ProjectCategoryId.entries.associateWith { mutableListOf<String>() }

        for (file in files) {
            if (file.isFolderPlaceholder) continue
            val p = file.path.lowercase()
            val ext = file.extension
            val content = textContents[file.path]

            if (p.endsWith("androidmanifest.xml") || p.endsWith("build.gradle.kts") || p.endsWith("build.gradle") || p.endsWith("strings.xml")) {
                buckets[ProjectCategoryId.IDENTITY]!!.add(file.path)
            }
            if (p.contains("ic_launcher") || p.contains("/mipmap") || p.contains("logo") || p.contains("icon")) {
                buckets[ProjectCategoryId.ICONS]!!.add(file.path)
            }
            if (p.contains("splash") || (content != null && content.contains("SplashScreen", ignoreCase = true))) {
                buckets[ProjectCategoryId.SPLASH]!!.add(file.path)
            }
            if (ext == "gif" || p.contains("/anim/") || p.contains("/animator/") ||
                (ext == "xml" && content != null && (content.contains("<animated-vector") || content.contains("<objectAnimator") || content.contains("<set"))) ||
                (ext == "json" && content != null && content.contains("\"layers\"") && content.contains("\"v\""))
            ) {
                buckets[ProjectCategoryId.ANIMATION]!!.add(file.path)
            }
            if (ext in IMAGE_EXTS || ext in FONT_EXTS || p.contains("/raw/") || p.contains("/assets/")) {
                buckets[ProjectCategoryId.MEDIA]!!.add(file.path)
            }
            if (p.contains("/res/") && ext == "xml") {
                buckets[ProjectCategoryId.TECHNICAL]!!.add(file.path)
            }
            if (ext == "kt" || ext == "kts") {
                buckets[ProjectCategoryId.KOTLIN]!!.add(file.path)
            }
            if (p.contains("theme") || p.contains("color") || p.contains("palette") ||
                (ext == "xml" && p.endsWith("colors.xml"))
            ) {
                buckets[ProjectCategoryId.THEME]!!.add(file.path)
            }
            if (ext in FONT_EXTS || p.contains("type") || p.contains("font")) {
                buckets[ProjectCategoryId.TYPOGRAPHY]!!.add(file.path)
            }
            if (ext == "xml" && content != null && (content.contains("<shape") || content.contains("<ripple"))) {
                buckets[ProjectCategoryId.SHAPES]!!.add(file.path)
            }
            if (p.contains("strings.xml") || p.contains("/values-")) {
                buckets[ProjectCategoryId.LANGUAGE]!!.add(file.path)
            }
            if (p.contains("screen") || p.contains("/layout/") || p.contains("/ui/") || p.endsWith(".html")) {
                buckets[ProjectCategoryId.LAYOUT]!!.add(file.path)
            }
            if (p.contains("/data/") || p.contains("model") || p.contains("database") || p.contains("dao") || p.contains("repository") || ext == "sql") {
                buckets[ProjectCategoryId.DATA]!!.add(file.path)
            }
            if (ext == "gradle" || ext == "kts" || ext == "properties" || ext == "toml" || ext == "yml" || ext == "yaml" || p.contains(".github/")) {
                buckets[ProjectCategoryId.CONFIG]!!.add(file.path)
            }
            if (content != null && URL_REGEX.containsMatchIn(content)) {
                buckets[ProjectCategoryId.URLS]!!.add(file.path)
            }
        }

        return ProjectCategoryId.entries.map { id ->
            CategorySummary(id = id, paths = buckets[id]!!.distinct().sorted())
        }
    }

    fun extractAllUrls(textContents: Map<String, String>): List<String> {
        val urls = linkedSetOf<String>()
        for ((path, content) in textContents) {
            if (path.substringAfterLast('.', "").lowercase() !in TEXT_EXTS) continue
            URL_REGEX.findAll(content).forEach { m ->
                val cleaned = m.value.trimEnd('.', ',', ';', ':')
                val isXmlNs = cleaned.startsWith("http://schemas.android.com/") ||
                    cleaned.startsWith("http://www.w3.org/") ||
                    cleaned.startsWith("http://apache.org/xml/")
                if (cleaned.length > 8 && !isXmlNs) urls.add(cleaned)
            }
        }
        return urls.sorted()
    }

    fun buildBulkReplacePlan(
        textContents: Map<String, String>,
        query: String,
        replacement: String,
        caseSensitive: Boolean
    ): BulkReplacePlan {
        if (query.isEmpty()) {
            return BulkReplacePlan(query, replacement, caseSensitive, emptyList(), 0)
        }
        val regex = Regex(
            Regex.escape(query),
            if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        )
        val matches = mutableListOf<BulkReplaceMatch>()
        var total = 0

        for ((path, content) in textContents.toSortedMap()) {
            if (path.startsWith(".git/") || path.contains("/build/")) continue
            val ext = path.substringAfterLast('.', "").lowercase()
            if (ext !in TEXT_EXTS) continue

            val found = regex.findAll(content).count()
            if (found > 0) {
                val updated = regex.replace(content) { replacement }
                matches.add(BulkReplaceMatch(path, found, content, updated))
                total += found
            }
        }
        return BulkReplacePlan(query, replacement, caseSensitive, matches, total)
    }

    fun buildMultiRebrandPlan(
        allPaths: Collection<String>,
        textContents: Map<String, String>,
        mappings: List<RebrandMapping>,
        replaceTextContent: Boolean,
        renamePaths: Boolean
    ): MultiRebrandPlan {
        val valid = mappings.filter { it.oldValue.isNotBlank() && it.oldValue != it.newValue }
        if (valid.isEmpty()) {
            return MultiRebrandPlan(emptyList(), emptyList(), error = "Tambahkan minimal satu pemetaan nilai lama -> baru.")
        }

        val textChanges = mutableListOf<RebrandFileChange>()
        if (replaceTextContent) {
            for ((path, original) in textContents.toSortedMap()) {
                if (path.startsWith(".git/") || path.contains("/build/")) continue
                val ext = path.substringAfterLast('.', "").lowercase()
                if (ext !in TEXT_EXTS) continue

                var updated = original
                var count = 0
                for (m in valid) {
                    if (m.type == RebrandMappingType.PACKAGE) {
                        val hits = updated.split(m.oldValue).size - 1
                        if (hits > 0) {
                            updated = updated.replace(m.oldValue, m.newValue)
                            count += hits
                        }
                    } else {
                        val idRegex = Regex("""\b${Regex.escape(m.oldValue)}\b""")
                        val hits = idRegex.findAll(updated).count()
                        if (hits > 0) {
                            updated = idRegex.replace(updated) { m.newValue }
                            count += hits
                        }
                    }
                }
                if (count > 0 && updated != original) {
                    textChanges.add(RebrandFileChange(path, count, original, updated))
                }
            }
        }

        val renames = mutableListOf<MultiRebrandRename>()
        val warnings = mutableListOf<String>()
        if (renamePaths) {
            val targetPathSet = mutableSetOf<String>()
            for (origPath in allPaths.sorted()) {
                if (origPath.startsWith(".git/") || origPath.contains("/build/")) continue
                var newPath = origPath
                for (m in valid) {
                    if (m.type == RebrandMappingType.PACKAGE) {
                        val oldDir = m.oldValue.replace('.', '/')
                        val newDir = m.newValue.replace('.', '/')
                        newPath = newPath.replace(oldDir, newDir)
                    } else {
                        val segRegex = Regex("""\b${Regex.escape(m.oldValue)}\b""")
                        newPath = segRegex.replace(newPath) { m.newValue }
                    }
                }
                if (newPath != origPath) {
                    if (!targetPathSet.add(newPath)) {
                        warnings.add("Tabrakan nama file dilewati: $origPath -> $newPath")
                    } else {
                        renames.add(MultiRebrandRename(origPath, newPath))
                    }
                }
            }
        }

        return MultiRebrandPlan(textChanges = textChanges, renames = renames, warnings = warnings)
    }
}
