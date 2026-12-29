package app.riynkk.repostudio.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import app.riynkk.repostudio.ui.theme.StudioColors

object SyntaxHighlighter {

    private val KW_KOTLIN = Regex("""\b(package|import|class|interface|object|data|enum|sealed|override|fun|val|var|if|else|when|for|while|return|try|catch|finally|throw|true|false|null|private|public|internal|protected|suspend|const|companion)\b""")
    private val KW_JAVA = Regex("""\b(package|import|class|interface|enum|public|private|protected|static|final|void|int|long|boolean|new|return|if|else|for|while|try|catch|throw|true|false|null)\b""")
    private val KW_JS = Regex("""\b(const|let|var|function|return|if|else|for|while|async|await|import|export|from|class|try|catch|true|false|null|undefined)\b""")
    private val STRING_REGEX = Regex(""""(\\.|[^"\\])*"""")
    private val COMMENT_REGEX = Regex("""//.*$""", RegexOption.MULTILINE)
    private val ANNOTATION_REGEX = Regex("""@\w+""")
    private val NUMBER_REGEX = Regex("""\b(0x[0-9A-Fa-f]+|\d+(?:\.\d+)?[fFL]?)\b""")
    private val XML_TAG_REGEX = Regex("""</?[a-zA-Z0-9_:-]+|/?>""")
    private val XML_ATTR_REGEX = Regex("""\s([a-zA-Z0-9_:-]+)(?==)""")

    fun highlight(code: String, language: String): AnnotatedString {
        return buildAnnotatedString {
            append(code)
            when (language) {
                "XML", "HTML" -> {
                    XML_TAG_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Cyan, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
                    }
                    XML_ATTR_REGEX.findAll(code).forEach {
                        val grp = it.groups[1] ?: return@forEach
                        addStyle(SpanStyle(color = StudioColors.Violet), grp.range.first, grp.range.last + 1)
                    }
                    STRING_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Emerald), it.range.first, it.range.last + 1)
                    }
                }
                "JSON" -> {
                    STRING_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Emerald), it.range.first, it.range.last + 1)
                    }
                    NUMBER_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Rose), it.range.first, it.range.last + 1)
                    }
                }
                else -> {
                    val kw = when (language) {
                        "Java" -> KW_JAVA
                        "JavaScript", "TypeScript" -> KW_JS
                        else -> KW_KOTLIN
                    }
                    kw.findAll(code).forEach {
                        addStyle(SpanStyle(color = Color(0xFFC084FC), fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1)
                    }
                    ANNOTATION_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Amber), it.range.first, it.range.last + 1)
                    }
                    NUMBER_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Rose), it.range.first, it.range.last + 1)
                    }
                    STRING_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.Emerald), it.range.first, it.range.last + 1)
                    }
                    COMMENT_REGEX.findAll(code).forEach {
                        addStyle(SpanStyle(color = StudioColors.TextDim, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
                    }
                }
            }
        }
    }
}
