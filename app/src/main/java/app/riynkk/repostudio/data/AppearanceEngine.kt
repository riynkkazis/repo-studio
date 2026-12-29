package app.riynkk.repostudio.data

data class ThemePalette(
    val primaryHex: String = "#38BDF8",
    val secondaryHex: String = "#818CF8",
    val backgroundHex: String = "#0B0E14",
    val surfaceHex: String = "#131823",
    val textHex: String = "#F1F5F9"
)

data class AppearanceUpdateResult(
    val updatedFiles: Map<String, String>,
    val summary: String,
    val warning: String? = null
)

object AppearanceEngine {
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

    fun isValidHex(hex: String): Boolean = HEX_COLOR_REGEX.matches(hex.trim())

    fun detectPalette(textContents: Map<String, String>): ThemePalette {
        val themeKt = textContents.entries.firstOrNull { it.key.endsWith("Theme.kt") || it.key.endsWith("Color.kt") }?.value.orEmpty()
        val colorsXml = textContents.entries.firstOrNull { it.key.endsWith("colors.xml") }?.value.orEmpty()

        fun extract(composeNames: List<String>, xmlNames: List<String>, fallback: String): String {
            for (name in composeNames) {
                val m = Regex("""val\s+$name\s*=\s*Color\(0x[Ff]{2}([0-9A-Fa-f]{6})\)""").find(themeKt)
                if (m != null) return "#${m.groupValues[1].uppercase()}"
            }
            for (name in xmlNames) {
                val m = Regex("""<color\s+name="$name"\s*>\s*(#[0-9A-Fa-f]{6})\s*</color>""").find(colorsXml)
                if (m != null) return m.groupValues[1].uppercase()
            }
            return fallback
        }

        return ThemePalette(
            primaryHex = extract(listOf("Cyan", "Primary", "Purple40", "md_theme_primary"), listOf("studio_primary", "colorPrimary", "primary"), "#38BDF8"),
            secondaryHex = extract(listOf("Violet", "Secondary", "PurpleGrey40", "md_theme_secondary"), listOf("studio_secondary", "colorSecondary", "secondary"), "#818CF8"),
            backgroundHex = extract(listOf("ObsidianBg", "Background", "md_theme_background"), listOf("studio_background", "background"), "#0B0E14"),
            surfaceHex = extract(listOf("Surface", "md_theme_surface"), listOf("studio_surface", "surface"), "#131823"),
            textHex = extract(listOf("TextPrimary", "OnBackground", "md_theme_onBackground"), listOf("studio_text_primary", "textPrimary"), "#F1F5F9")
        )
    }

    fun applyPalette(textContents: Map<String, String>, palette: ThemePalette): AppearanceUpdateResult {
        require(isValidHex(palette.primaryHex)) { "Warna primary tidak valid (gunakan format #RRGGBB)." }
        require(isValidHex(palette.secondaryHex)) { "Warna secondary tidak valid." }
        require(isValidHex(palette.backgroundHex)) { "Warna background tidak valid." }
        require(isValidHex(palette.surfaceHex)) { "Warna surface tidak valid." }
        require(isValidHex(palette.textHex)) { "Warna teks tidak valid." }

        val updated = mutableMapOf<String, String>()
        fun hexToCompose(hex: String): String = "0xFF${hex.trim().removePrefix("#").uppercase()}"

        val themeEntry = textContents.entries.firstOrNull { it.key.endsWith("Theme.kt") || it.key.endsWith("Color.kt") }
        var matchedCompose = false
        themeEntry?.let { (path, content) ->
            var next = content
            val replacements = listOf(
                listOf("Cyan", "Primary", "Purple40", "md_theme_primary") to palette.primaryHex,
                listOf("Violet", "Secondary", "PurpleGrey40", "md_theme_secondary") to palette.secondaryHex,
                listOf("ObsidianBg", "Background", "md_theme_background") to palette.backgroundHex,
                listOf("Surface", "md_theme_surface") to palette.surfaceHex,
                listOf("TextPrimary", "OnBackground", "md_theme_onBackground") to palette.textHex
            )
            for ((names, hex) in replacements) {
                for (name in names) {
                    val r = Regex("""val\s+$name\s*=\s*Color\(0x[0-9A-Fa-f]{8}\)""")
                    if (r.containsMatchIn(next)) {
                        next = r.replace(next, "val $name = Color(${hexToCompose(hex)})")
                        matchedCompose = true
                    }
                }
            }
            if (next != content) updated[path] = next
        }

        val colorsPath = textContents.keys.firstOrNull { it.endsWith("res/values/colors.xml") }
            ?: if (textContents.keys.any { it.contains("app/src/main/res/") }) "app/src/main/res/values/colors.xml" else "res/values/colors.xml"

        val colorsXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <color name="studio_primary">${palette.primaryHex.uppercase()}</color>
                <color name="studio_secondary">${palette.secondaryHex.uppercase()}</color>
                <color name="studio_background">${palette.backgroundHex.uppercase()}</color>
                <color name="studio_surface">${palette.surfaceHex.uppercase()}</color>
                <color name="studio_text_primary">${palette.textHex.uppercase()}</color>
            </resources>
        """.trimIndent()
        updated[colorsPath] = colorsXml

        val warning = if (themeEntry != null && !matchedCompose) {
            "Format variabel di ${themeEntry.key} tidak dikenali otomatis; hanya colors.xml yang diperbarui."
        } else null

        return AppearanceUpdateResult(
            updatedFiles = updated,
            summary = "Tema diperbarui pada ${updated.size} file resource/Compose.",
            warning = warning
        )
    }
}
