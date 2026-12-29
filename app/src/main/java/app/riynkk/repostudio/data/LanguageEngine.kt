package app.riynkk.repostudio.data

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

data class StringResourceEntry(
    val key: String,
    val value: String,
    val translatable: Boolean = true
)

data class ParsedResources(
    val strings: List<StringResourceEntry>,
    val plurals: List<String>,
    val stringArrays: List<String>,
    val duplicateKeys: List<String>,
    val emptyKeys: List<String>,
    val parseError: String? = null
)

data class LanguageComparison(
    val baseLocalePath: String,
    val targetLocalePath: String,
    val missingKeys: List<String>,
    val duplicateKeys: List<String>,
    val emptyKeys: List<String>,
    val placeholderMismatches: List<String>,
    val entries: Map<String, String>,
    val parseError: String? = null
)

object LanguageEngine {

    private val PLACEHOLDER_REGEX = Regex("""%(?:\d+\$)?[-+# 0,(]*\d*(?:\.\d+)?[a-zA-Z%]""")

    fun findStringResourcePaths(paths: Collection<String>): List<String> {
        return paths.filter {
            Regex("""(?:^|/)res/values(?:-[a-zA-Z0-9_-]+)?/strings\.xml$""").containsMatchIn(it) || it == "strings.xml"
        }.sorted()
    }

    /**
     * Uses real XML DOM parsing (DocumentBuilderFactory) instead of Regex,
     * supporting <string>, translatable="false", <plurals>, <string-array>,
     * escaped characters, apostrophes, duplicates, and empty values.
     */
    fun parseResources(xml: String): ParsedResources {
        if (xml.isBlank()) {
            return ParsedResources(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), "File strings.xml kosong.")
        }
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isValidating = false
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(xml)))
            val root = doc.documentElement
            if (root == null || root.nodeName != "resources") {
                return ParsedResources(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), "Tag root harus <resources>.")
            }

            val strings = mutableListOf<StringResourceEntry>()
            val plurals = mutableListOf<String>()
            val arrays = mutableListOf<String>()

            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node !is Element) continue
                val name = node.getAttribute("name").trim()
                if (name.isBlank()) continue

                when (node.nodeName) {
                    "string" -> {
                        val translatable = !node.getAttribute("translatable").equals("false", ignoreCase = true)
                        strings.add(StringResourceEntry(key = name, value = node.textContent.orEmpty(), translatable = translatable))
                    }
                    "plurals" -> plurals.add(name)
                    "string-array" -> arrays.add(name)
                }
            }

            val duplicates = strings.groupBy { it.key }.filter { it.value.size > 1 }.keys.sorted()
            val empties = strings.filter { it.translatable && it.value.isBlank() }.map { it.key }.distinct().sorted()

            ParsedResources(
                strings = strings,
                plurals = plurals,
                stringArrays = arrays,
                duplicateKeys = duplicates,
                emptyKeys = empties
            )
        } catch (e: Exception) {
            ParsedResources(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), "XML tidak valid: ${e.message ?: "error parse"}")
        }
    }

    fun parseStrings(xml: String): List<StringResourceEntry> = parseResources(xml).strings

    fun extractPlaceholders(value: String): List<String> {
        return PLACEHOLDER_REGEX.findAll(value).map { it.value }.toList()
    }

    fun validatePlaceholders(baseValue: String, translatedValue: String): String? {
        val basePh = extractPlaceholders(baseValue).sorted()
        val targetPh = extractPlaceholders(translatedValue).sorted()
        if (basePh != targetPh) {
            return "Placeholder format tidak cocok. Diharapkan: ${basePh.joinToString(", ")}"
        }
        return null
    }

    fun compareLocale(
        basePath: String,
        targetPath: String,
        textContents: Map<String, String>
    ): LanguageComparison {
        val baseParsed = parseResources(textContents[basePath].orEmpty())
        val targetParsed = parseResources(textContents[targetPath].orEmpty())

        val targetMap = linkedMapOf<String, String>()
        targetParsed.strings.forEach { targetMap[it.key] = it.value }

        val translatableBase = baseParsed.strings.filter { it.translatable }.distinctBy { it.key }
        val missing = translatableBase.map { it.key }.filter { it !in targetMap }

        val mismatches = mutableListOf<String>()
        for (entry in translatableBase) {
            val translated = targetMap[entry.key] ?: continue
            if (validatePlaceholders(entry.value, translated) != null) {
                mismatches.add(entry.key)
            }
        }

        return LanguageComparison(
            baseLocalePath = basePath,
            targetLocalePath = targetPath,
            missingKeys = missing,
            duplicateKeys = targetParsed.duplicateKeys,
            emptyKeys = targetParsed.emptyKeys,
            placeholderMismatches = mismatches,
            entries = targetMap,
            parseError = targetParsed.parseError ?: baseParsed.parseError
        )
    }

    /**
     * Updates or inserts a <string> entry while preserving existing XML comments
     * and unrelated resources (<plurals>, <string-array>, etc.).
     */
    fun upsertStringEntry(xml: String, key: String, newValue: String): String {
        val safeKey = key.trim()
        require(safeKey.matches(Regex("^[a-zA-Z_][a-zA-Z0-9_]*$"))) { "Nama key resource tidak valid: $safeKey" }
        val escaped = newValue
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val existingRegex = Regex("""<string\s+name="${Regex.escape(safeKey)}"([^>]*)>[\s\S]*?</string>""")
        val match = existingRegex.find(xml)
        return when {
            match != null -> xml.replaceRange(
                match.range,
                """<string name="$safeKey"${match.groupValues[1]}>$escaped</string>"""
            )
            xml.contains("</resources>") -> xml.replace("</resources>", """    <string name="$safeKey">$escaped</string>""" + "\n</resources>")
            else -> "<resources>\n    <string name=\"$safeKey\">$escaped</string>\n</resources>\n"
        }
    }

    fun createNewLocaleXml(baseEntries: List<StringResourceEntry>): String {
        val body = baseEntries.filter { it.translatable }.joinToString("\n") { entry ->
            val escaped = entry.value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            """    <string name="${entry.key}">$escaped</string>"""
        }
        return "<resources>\n$body\n</resources>\n"
    }
}
