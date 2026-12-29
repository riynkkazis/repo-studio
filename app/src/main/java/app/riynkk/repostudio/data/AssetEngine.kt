package app.riynkk.repostudio.data

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

enum class AssetKind {
    PNG, JPEG, WEBP, GIF, SVG,
    VECTOR_XML, ANIMATION_XML, SPLASH_XML, SHAPE_XML, XML_DRAWABLE,
    LOTTIE_JSON, OTHER
}

data class VectorPathSpec(
    val pathData: String,
    val fillColorHex: String?,
    val strokeColorHex: String?,
    val strokeWidth: Float
)

data class VectorPreviewData(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val paths: List<VectorPathSpec>
)

data class ShapePreviewData(
    val solidColorHex: String?,
    val startColorHex: String?,
    val endColorHex: String?,
    val strokeColorHex: String?,
    val strokeWidthDp: Float,
    val cornerRadiusDp: Float,
    val isOval: Boolean
)

data class AnimationPreviewData(
    val animType: String, // alpha, scale, rotate, translate, set, animated-vector
    val durationMs: Int,
    val fromValue: Float,
    val toValue: Float,
    val repeatInfinite: Boolean,
    val summary: String
)

data class AssetItem(
    val path: String,
    val format: String,
    val kind: AssetKind,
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

    fun listAssets(
        files: List<RepoFile>,
        binaryEntries: Map<String, ByteArray>,
        textContents: Map<String, String> = emptyMap()
    ): List<AssetItem> {
        return files.mapNotNull { file ->
            val ext = file.extension
            val p = file.path.lowercase()
            val inDrawable = p.contains("/drawable") || p.contains("/mipmap")
            val inAnim = p.contains("/anim/") || p.contains("/animator/")
            val text = textContents[file.path]
            val isLottie = ext == "json" && ((text != null && text.contains("\"layers\"") && text.contains("\"v\"")) || p.contains("lottie") || p.contains("/raw/"))
            val isAsset = ext in ASSET_EXTS || ((inDrawable || inAnim) && ext == "xml") || isLottie
            if (!isAsset) return@mapNotNull null

            val bytes = binaryEntries[file.path]
            val format = when {
                isLottie -> "LOTTIE JSON"
                bytes != null -> detectFormat(bytes, ext)
                ext == "xml" && text != null -> classifyXmlFormat(p, text).second
                ext == "xml" -> classifyXmlByPath(p).second
                else -> ext.uppercase()
            }
            val kind = when {
                isLottie -> AssetKind.LOTTIE_JSON
                format == "PNG" -> AssetKind.PNG
                format == "JPEG" -> AssetKind.JPEG
                format == "WEBP" -> AssetKind.WEBP
                format == "GIF" -> AssetKind.GIF
                format == "SVG" -> AssetKind.SVG
                ext == "xml" && text != null -> classifyXmlFormat(p, text).first
                ext == "xml" -> classifyXmlByPath(p).first
                else -> AssetKind.OTHER
            }
            val dims = if (bytes != null) readImageDimensions(bytes) else null
            val warning = if (format == "SVG") {
                "SVG tidak dapat dipakai langsung sebagai Android drawable; konversi ke Vector Drawable XML dulu."
            } else null

            AssetItem(
                path = file.path,
                format = format,
                kind = kind,
                sizeBytes = bytes?.size?.toLong() ?: file.size,
                widthPx = dims?.first,
                heightPx = dims?.second,
                isDrawableXml = ext == "xml",
                warning = warning
            )
        }.sortedBy { it.path.lowercase() }
    }

    fun classifyXmlByPath(lowerPath: String): Pair<AssetKind, String> {
        return when {
            lowerPath.contains("splash") -> AssetKind.SPLASH_XML to "SPLASH XML"
            lowerPath.contains("/anim/") || lowerPath.contains("/animator/") ||
                lowerPath.contains("anim_") || lowerPath.contains("fade") ||
                lowerPath.contains("slide") || lowerPath.contains("rotate") -> AssetKind.ANIMATION_XML to "ANIM XML"
            lowerPath.contains("ic_") -> AssetKind.VECTOR_XML to "VECTOR XML"
            lowerPath.contains("bg_") || lowerPath.contains("shape") || lowerPath.contains("background") -> AssetKind.SHAPE_XML to "SHAPE XML"
            else -> AssetKind.XML_DRAWABLE to "XML"
        }
    }

    fun classifyXmlFormat(lowerPath: String, xml: String): Pair<AssetKind, String> {
        // Content-first classification: NEVER let filename ("splash") hide an <animated-vector> or <vector>
        return when {
            xml.contains("<animated-vector") -> AssetKind.ANIMATION_XML to "ANIM VECTOR"
            xml.contains("<vector") -> AssetKind.VECTOR_XML to "VECTOR XML"
            xml.contains("<objectAnimator") || xml.contains("<alpha") || xml.contains("<scale") ||
                xml.contains("<rotate") || xml.contains("<translate") || lowerPath.contains("/anim/") || lowerPath.contains("/animator/") ->
                AssetKind.ANIMATION_XML to "ANIM XML"
            xml.contains("<shape") -> AssetKind.SHAPE_XML to "SHAPE XML"
            xml.contains("<layer-list") || xml.contains("<adaptive-icon") || xml.contains("<selector") || xml.contains("<ripple") ->
                AssetKind.SPLASH_XML to if (lowerPath.contains("splash")) "SPLASH XML" else "DRAWABLE XML"
            lowerPath.contains("splash") -> AssetKind.SPLASH_XML to "SPLASH XML"
            else -> AssetKind.XML_DRAWABLE to "XML"
        }
    }

    fun resolveColorMap(textContents: Map<String, String>, preferNight: Boolean = false): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val colorTag = Regex("""<color\s+name="([^"]+)"[^>]*>\s*([^<]+?)\s*</color>""")
        val ordered = textContents.entries.sortedBy { (path, _) ->
            val low = path.lowercase()
            when {
                preferNight && low.contains("values-night") -> 2
                low.contains("values/colors") -> 1
                else -> 0
            }
        }
        for ((path, content) in ordered) {
            val low = path.lowercase()
            if (!low.endsWith(".xml") || (!low.contains("colors") && !low.contains("values"))) continue
            colorTag.findAll(content).forEach { m ->
                val name = m.groupValues[1].trim()
                val value = m.groupValues[2].trim()
                if (value.startsWith("#")) {
                    result[name] = value
                } else if (value.startsWith("@color/")) {
                    val ref = value.removePrefix("@color/").trim()
                    result[ref]?.let { result[name] = it }
                }
            }
        }
        return result
    }

    private fun resolveColorValue(raw: String?, colorMap: Map<String, String>): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.startsWith("#")) return trimmed
        if (trimmed.startsWith("@color/")) {
            val ref = trimmed.removePrefix("@color/").trim()
            return colorMap[ref]
        }
        return null
    }

    private fun extractGradientColorFromAapt(el: Element, targetAttr: String, colorMap: Map<String, String>): String? {
        val children = el.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            val local = node.localName ?: node.tagName.substringAfter(':')
            if (local == "attr") {
                val nameAttr = node.getAttribute("name")
                if (nameAttr.endsWith(targetAttr)) {
                    val gradNodes = node.getElementsByTagName("gradient")
                    if (gradNodes.length > 0) {
                        val grad = gradNodes.item(0) as? Element ?: continue
                        val start = resolveColorValue(attr(grad, "startColor"), colorMap)
                        if (start != null) return start
                        val items = grad.getElementsByTagName("item")
                        if (items.length > 0) {
                            val firstItem = items.item(0) as? Element ?: continue
                            val itemColor = resolveColorValue(attr(firstItem, "color"), colorMap)
                            if (itemColor != null) return itemColor
                        }
                    }
                }
            }
        }
        return null
    }

    fun parseVectorPreview(xml: String, colorMap: Map<String, String> = emptyMap()): VectorPreviewData? {
        if (!xml.contains("<vector")) return null
        return try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val vectorNode = (doc.getElementsByTagName("vector").item(0) as? Element) ?: doc.documentElement
            val vw = attr(vectorNode, "viewportWidth")?.toFloatOrNull() ?: 24f
            val vh = attr(vectorNode, "viewportHeight")?.toFloatOrNull() ?: 24f
            val nodes = doc.getElementsByTagName("path")
            val paths = mutableListOf<VectorPathSpec>()
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val data = attr(el, "pathData") ?: continue
                val fill = resolveColorValue(attr(el, "fillColor"), colorMap)
                    ?: extractGradientColorFromAapt(el, "fillColor", colorMap)
                val stroke = resolveColorValue(attr(el, "strokeColor"), colorMap)
                    ?: extractGradientColorFromAapt(el, "strokeColor", colorMap)
                paths.add(
                    VectorPathSpec(
                        pathData = data,
                        fillColorHex = fill,
                        strokeColorHex = stroke,
                        strokeWidth = attr(el, "strokeWidth")?.toFloatOrNull() ?: 0f
                    )
                )
            }
            VectorPreviewData(viewportWidth = vw, viewportHeight = vh, paths = paths)
        } catch (_: Exception) {
            null
        }
    }

    fun parseShapePreview(xml: String, colorMap: Map<String, String> = emptyMap()): ShapePreviewData? {
        val hasDrawable = xml.contains("<shape") || xml.contains("<layer-list") ||
            xml.contains("<selector") || xml.contains("<ripple") ||
            xml.contains("<inset") || xml.contains("<solid") || xml.contains("<gradient")
        if (!hasDrawable) return null
        val solidRaw = Regex("""<solid[^>]*android:color="([^"]+)"""").find(xml)?.groupValues?.get(1)
            ?: Regex("""<ripple[^>]*android:color="([^"]+)"""").find(xml)?.groupValues?.get(1)
        val startRaw = Regex("""<gradient[^>]*android:startColor="([^"]+)"""").find(xml)?.groupValues?.get(1)
        val endRaw = Regex("""<gradient[^>]*android:endColor="([^"]+)"""").find(xml)?.groupValues?.get(1)
        val strokeRaw = Regex("""<stroke[^>]*android:color="([^"]+)"""").find(xml)?.groupValues?.get(1)
        val strokeWidth = Regex("""<stroke[^>]*android:width="([0-9.]+)dp"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        val radius = Regex("""<corners[^>]*android:radius="([0-9.]+)dp"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 16f
        val isOval = Regex("""android:shape="oval"""").containsMatchIn(xml)
        return ShapePreviewData(
            solidColorHex = resolveColorValue(solidRaw, colorMap) ?: solidRaw,
            startColorHex = resolveColorValue(startRaw, colorMap) ?: startRaw,
            endColorHex = resolveColorValue(endRaw, colorMap) ?: endRaw,
            strokeColorHex = resolveColorValue(strokeRaw, colorMap) ?: strokeRaw,
            strokeWidthDp = strokeWidth,
            cornerRadiusDp = radius,
            isOval = isOval
        )
    }

    fun parseAnimationPreview(xml: String): AnimationPreviewData {
        val duration = Regex("""android:duration="([0-9]+)"""").find(xml)?.groupValues?.get(1)?.toIntOrNull() ?: 600
        val repeatInf = xml.contains("infinite") || xml.contains("repeatCount=\"-1\"")
        return when {
            xml.contains("<rotate") -> {
                val from = Regex("""android:fromDegrees="([-0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
                val to = Regex("""android:toDegrees="([-0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 360f
                AnimationPreviewData("rotate", duration, from, to, true, "Rotate ${from.toInt()}° → ${to.toInt()}° (${duration}ms)")
            }
            xml.contains("<scale") -> {
                val from = Regex("""android:fromXScale="([0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 0.7f
                val to = Regex("""android:toXScale="([0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 1.15f
                AnimationPreviewData("scale", duration, from, to, true, "Scale ${from}x → ${to}x (${duration}ms)")
            }
            xml.contains("<alpha") -> {
                val from = Regex("""android:fromAlpha="([0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 0.2f
                val to = Regex("""android:toAlpha="([0-9.]+)"""").find(xml)?.groupValues?.get(1)?.toFloatOrNull() ?: 1.0f
                AnimationPreviewData("alpha", duration, from, to, true, "Fade alpha $from → $to (${duration}ms)")
            }
            xml.contains("<translate") -> {
                AnimationPreviewData("translate", duration, -24f, 24f, true, "Translate gerak (${duration}ms)")
            }
            xml.contains("<objectAnimator") -> {
                val prop = Regex("""android:propertyName="([^"]+)""").find(xml)?.groupValues?.get(1) ?: "scaleX"
                val from = Regex("""android:valueFrom="([-0-9.]+)""").find(xml)?.groupValues?.get(1)?.toFloatOrNull()
                val to = Regex("""android:valueTo="([-0-9.]+)""").find(xml)?.groupValues?.get(1)?.toFloatOrNull()
                val type = when {
                    prop.contains("trimPath", ignoreCase = true) -> "alpha"
                    prop.contains("rotat", ignoreCase = true) -> "rotate"
                    prop.contains("alpha", ignoreCase = true) -> "alpha"
                    prop.contains("translat", ignoreCase = true) -> "translate"
                    prop.contains("scale", ignoreCase = true) -> "scale"
                    else -> "animated-vector"
                }
                val f = from ?: if (type == "rotate") 0f else if (type == "alpha") 0.2f else if (type == "translate") -20f else 0.78f
                val t = to ?: if (type == "rotate") 360f else if (type == "alpha") 1.0f else if (type == "translate") 20f else 1.08f
                AnimationPreviewData(type, duration, f, t, true, "AVD $prop: $f → $t (${duration}ms)")
            }
            xml.contains("<animated-vector") -> {
                AnimationPreviewData("animated-vector", duration, 0.85f, 1.1f, true, "Animated Vector Drawable (${duration}ms)")
            }
            else -> AnimationPreviewData("set", duration, 0.6f, 1.0f, repeatInf, "Animasi XML (${duration}ms)")
        }
    }

    private fun attr(el: Element, localName: String): String? {
        el.getAttributeNS("http://schemas.android.com/apk/res/android", localName).takeIf { it.isNotBlank() }?.let { return it }
        return el.getAttribute("android:$localName").takeIf { it.isNotBlank() }
    }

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
        val head = String(bytes.copyOf(minOf(bytes.size, 200)), Charsets.UTF_8)
        if (head.contains("<svg", ignoreCase = true)) return "SVG"
        if (head.contains("<animated-vector", ignoreCase = true)) return "ANIM VECTOR"
        if (head.contains("<vector", ignoreCase = true) || head.contains("<adaptive-icon", ignoreCase = true)) return "VECTOR XML"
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
