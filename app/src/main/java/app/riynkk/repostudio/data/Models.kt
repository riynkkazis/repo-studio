package app.riynkk.repostudio.data

enum class AppScreen(val label: String) {
    HOME("Home"),
    EDITOR("Editor"),
    GIT("Git"),
    ABOUT("About"),
    DEVELOPER("Dev")
}

enum class ProjectSource {
    NONE,
    GITHUB,
    ZIP
}

data class RepoFile(
    val path: String,
    val size: Long = 0L,
    val isBinary: Boolean = false
) {
    val name: String
        get() = path.substringAfterLast('/')

    val parentDir: String
        get() = if (path.contains('/')) path.substringBeforeLast('/') + "/" else ""

    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val language: String
        get() = when (extension) {
            "kt", "kts" -> "Kotlin"
            "java" -> "Java"
            "xml" -> "XML"
            "json" -> "JSON"
            "html", "htm" -> "HTML"
            "css" -> "CSS"
            "js", "mjs" -> "JavaScript"
            "ts", "tsx" -> "TypeScript"
            "md" -> "Markdown"
            "yml", "yaml" -> "YAML"
            "py" -> "Python"
            "sh" -> "Shell"
            "gradle", "properties", "pro" -> "Config"
            else -> if (extension.isBlank()) "Text" else extension.uppercase()
        }
}

data class DiffLine(
    val type: DiffType,
    val text: String,
    val lineNumber: Int? = null
)

enum class DiffType {
    CONTEXT,
    ADDED,
    REMOVED
}

data class StagedChange(
    val path: String,
    val oldContent: String,
    val newContent: String,
    val diffLines: List<DiffLine>
)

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
