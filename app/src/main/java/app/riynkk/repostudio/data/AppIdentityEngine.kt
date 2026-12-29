package app.riynkk.repostudio.data

data class AppIdentityInfo(
    val appName: String = "",
    val applicationId: String = "",
    val namespace: String = "",
    val versionName: String = "",
    val versionCode: String = "",
    val developerName: String = ""
)

data class RebrandFileChange(
    val path: String,
    val matchCount: Int,
    val oldContent: String,
    val newContent: String
)

data class RebrandPlan(
    val targetIdentity: AppIdentityInfo,
    val changes: List<RebrandFileChange>,
    val validationError: String? = null,
    val warnings: List<String> = emptyList()
)

object AppIdentityEngine {

    private val APP_NAME_REGEX = Regex("""<string\s+name="app_name"\s*>([^<]*)</string>""")
    // Supports BOTH Kotlin DSL (applicationId = "...") AND Groovy (applicationId '...' / "...")
    private val APP_ID_REGEX = Regex("""applicationId\s*(?:=\s*)?["']([^"']+)["']""")
    private val NAMESPACE_REGEX = Regex("""namespace\s*(?:=\s*)?["']([^"']+)["']""")
    private val VERSION_NAME_REGEX = Regex("""versionName\s*(?:=\s*)?["']([^"']+)["']""")
    private val VERSION_CODE_REGEX = Regex("""versionCode\s*(?:=\s*)?(\d+)""")
    private val PACKAGE_NAME_PATTERN = Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$""")

    fun readIdentity(textContents: Map<String, String>): AppIdentityInfo {
        val stringsEntry = textContents.entries.firstOrNull {
            it.key.endsWith("res/values/strings.xml") || it.key == "strings.xml"
        }?.value.orEmpty()
        val gradleEntry = textContents.entries.firstOrNull {
            it.key.endsWith("app/build.gradle.kts") || it.key.endsWith("app/build.gradle") ||
                it.key == "build.gradle.kts" || it.key == "build.gradle"
        }?.value.orEmpty()

        return AppIdentityInfo(
            appName = APP_NAME_REGEX.find(stringsEntry)?.groupValues?.get(1).orEmpty(),
            applicationId = APP_ID_REGEX.find(gradleEntry)?.groupValues?.get(1).orEmpty(),
            namespace = NAMESPACE_REGEX.find(gradleEntry)?.groupValues?.get(1).orEmpty(),
            versionName = VERSION_NAME_REGEX.find(gradleEntry)?.groupValues?.get(1).orEmpty(),
            versionCode = VERSION_CODE_REGEX.find(gradleEntry)?.groupValues?.get(1).orEmpty()
        )
    }

    fun validateIdentity(info: AppIdentityInfo): String? {
        if (info.applicationId.isNotBlank() && !PACKAGE_NAME_PATTERN.matches(info.applicationId.trim())) {
            return "Format Application ID tidak valid (contoh: app.nama.proyek)."
        }
        if (info.namespace.isNotBlank() && !PACKAGE_NAME_PATTERN.matches(info.namespace.trim())) {
            return "Format Namespace tidak valid (contoh: app.nama.proyek)."
        }
        if (info.versionCode.isNotBlank() && info.versionCode.toIntOrNull()?.let { it > 0 } != true) {
            return "Version code harus berupa angka bulat positif."
        }
        return null
    }

    fun buildRebrandPlan(
        textContents: Map<String, String>,
        current: AppIdentityInfo,
        target: AppIdentityInfo,
        oldDeveloperName: String = ""
    ): RebrandPlan {
        val err = validateIdentity(target)
        if (err != null) return RebrandPlan(target, emptyList(), validationError = err)

        val changes = mutableListOf<RebrandFileChange>()
        val warnings = mutableListOf<String>()
        val allowedExts = setOf("kt", "kts", "java", "xml", "gradle", "md", "json", "properties", "txt", "html")

        val oldPkg = current.namespace.ifBlank { current.applicationId }
        val newPkg = target.namespace.ifBlank { target.applicationId }
        val packageChanged = oldPkg.isNotBlank() && newPkg.isNotBlank() && oldPkg != newPkg

        for ((path, original) in textContents) {
            val ext = path.substringAfterLast('.', "").lowercase()
            if (ext !in allowedExts) continue
            if (path.startsWith(".git/") || path.contains("/build/")) continue

            var updated = original
            var count = 0

            if (target.appName.isNotBlank() && path.endsWith("strings.xml") && APP_NAME_REGEX.containsMatchIn(updated)) {
                val escapedName = target.appName.trim().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                val next = APP_NAME_REGEX.replace(updated) { """<string name="app_name">$escapedName</string>""" }
                if (next != updated) { updated = next; count++ }
            }

            if (path.endsWith("build.gradle.kts") || path.endsWith("build.gradle")) {
                val isGroovy = path.endsWith("build.gradle")
                if (target.applicationId.isNotBlank() && APP_ID_REGEX.containsMatchIn(updated)) {
                    val rep = if (isGroovy) """applicationId '${target.applicationId.trim()}'""" else """applicationId = "${target.applicationId.trim()}""""
                    val next = APP_ID_REGEX.replace(updated) { rep }
                    if (next != updated) { updated = next; count++ }
                }
                if (target.namespace.isNotBlank() && NAMESPACE_REGEX.containsMatchIn(updated)) {
                    val rep = if (isGroovy) """namespace '${target.namespace.trim()}'""" else """namespace = "${target.namespace.trim()}""""
                    val next = NAMESPACE_REGEX.replace(updated) { rep }
                    if (next != updated) { updated = next; count++ }
                }
                if (target.versionName.isNotBlank() && VERSION_NAME_REGEX.containsMatchIn(updated)) {
                    val rep = if (isGroovy) """versionName '${target.versionName.trim()}'""" else """versionName = "${target.versionName.trim()}""""
                    val next = VERSION_NAME_REGEX.replace(updated) { rep }
                    if (next != updated) { updated = next; count++ }
                }
                if (target.versionCode.isNotBlank() && VERSION_CODE_REGEX.containsMatchIn(updated)) {
                    val rep = if (isGroovy) """versionCode ${target.versionCode.trim()}""" else """versionCode = ${target.versionCode.trim()}"""
                    val next = VERSION_CODE_REGEX.replace(updated) { rep }
                    if (next != updated) { updated = next; count++ }
                }
            }

            if (packageChanged) {
                val matches = original.split(oldPkg).size - 1
                if (matches > 0) {
                    updated = updated.replace(oldPkg, newPkg)
                    count += matches
                }
            }

            if (oldDeveloperName.isNotBlank() && target.developerName.isNotBlank() && oldDeveloperName != target.developerName) {
                val matches = updated.split(oldDeveloperName).size - 1
                if (matches > 0) {
                    updated = updated.replace(oldDeveloperName, target.developerName)
                    count += matches
                }
            }

            if (updated != original && count > 0) {
                changes.add(RebrandFileChange(path = path, matchCount = count, oldContent = original, newContent = updated))
            }
        }

        if (packageChanged) {
            warnings.add("Deklarasi package & import diperbarui, tetapi struktur folder fisik java/kotlin (${oldPkg.replace('.', '/')}) perlu dipindahkan manual jika dibutuhkan.")
        }

        return RebrandPlan(targetIdentity = target, changes = changes.sortedBy { it.path }, warnings = warnings)
    }
}
