package app.riynkk.repostudio.data

enum class AppScreen(val label: String) {
    HOME("Home"),
    EDITOR("Editor"),
    STUDIOS("Studio"),
    GIT("Git"),
    MORE("More")
}

enum class StudioTab(val label: String) {
    CATEGORIES("Kategori"),
    IDENTITY("Identitas"),
    ASSETS("Aset"),
    APPEARANCE("Tampilan"),
    LANGUAGE("Bahasa"),
    URLS("URL & Teks")
}

enum class ProjectSource {
    NONE,
    GITHUB,
    ZIP
}

enum class FileFilter(val label: String) {
    ALL("Semua"),
    TEXT("Teks"),
    BINARY("Biner"),
    MODIFIED("Diubah")
}

data class RepoFile(
    val path: String,
    val size: Long = 0L,
    val isBinary: Boolean = false,
    val blobSha: String = "",
    val isFolderPlaceholder: Boolean = false
) {
    val name: String
        get() = path.trimEnd('/').substringAfterLast('/')

    val parentDir: String
        get() {
            val clean = path.trimEnd('/')
            return if (clean.contains('/')) clean.substringBeforeLast('/') + "/" else ""
        }

    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val language: String
        get() = when {
            isFolderPlaceholder -> "Folder"
            isBinary -> "Binary"
            extension in setOf("kt", "kts") -> "Kotlin"
            extension == "java" -> "Java"
            extension == "xml" -> "XML"
            extension == "json" -> "JSON"
            extension in setOf("html", "htm") -> "HTML"
            extension == "css" -> "CSS"
            extension in setOf("js", "mjs") -> "JavaScript"
            extension in setOf("ts", "tsx") -> "TypeScript"
            extension == "md" -> "Markdown"
            extension in setOf("yml", "yaml") -> "YAML"
            extension == "py" -> "Python"
            extension == "sh" -> "Shell"
            extension in setOf("gradle", "properties", "pro") -> "Config"
            else -> if (extension.isBlank()) "Text" else extension.uppercase()
        }
}

enum class DiffType {
    CONTEXT,
    ADDED,
    REMOVED
}

data class DiffLine(
    val type: DiffType,
    val text: String,
    val lineNumber: Int? = null
)

data class StagedChange(
    val path: String,
    val oldContent: String,
    val newContent: String,
    val diffLines: List<DiffLine>,
    val isDeleted: Boolean = false,
    val isBinary: Boolean = false,
    val binaryBytes: ByteArray? = null
)

enum class SyncChangeType {
    ADDED,
    MODIFIED,
    DELETED,
    RENAMED
}

data class SyncEntry(
    val type: SyncChangeType,
    val path: String,
    val previousPath: String? = null,
    val localSha: String? = null,
    val remoteSha: String? = null,
    val isBinary: Boolean = false,
    val textContent: String? = null,
    val binaryBytes: ByteArray? = null
)

data class SyncPlan(
    val entries: List<SyncEntry>,
    val remoteHeadSha: String,
    val hasRemoteConflict: Boolean,
    val unchangedCount: Int = 0,
    val warningMessage: String? = null,
    val conflictingPaths: Set<String> = emptySet(),
    val isTreeTruncated: Boolean = false
) {
    val added: List<SyncEntry> get() = entries.filter { it.type == SyncChangeType.ADDED }
    val modified: List<SyncEntry> get() = entries.filter { it.type == SyncChangeType.MODIFIED }
    val deleted: List<SyncEntry> get() = entries.filter { it.type == SyncChangeType.DELETED }
    val renamed: List<SyncEntry> get() = entries.filter { it.type == SyncChangeType.RENAMED }
}

data class WorkflowInfo(
    val id: Long,
    val name: String,
    val path: String,
    val state: String
)

data class WorkflowRunInfo(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val branch: String,
    val htmlUrl: String
)

data class GitHubRepoMeta(
    val owner: String,
    val repo: String,
    val defaultBranch: String,
    val description: String,
    val isPrivate: Boolean
)

data class GitHubTreeResult(
    val files: List<RepoFile>,
    val headCommitSha: String,
    val truncated: Boolean
)

data class EditorHistory(
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
)
