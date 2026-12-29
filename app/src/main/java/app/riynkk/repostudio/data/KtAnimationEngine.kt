package app.riynkk.repostudio.data

/**
 * Pure Kotlin analyzer for Jetpack Compose and Android View animations inside `.kt` files.
 * Extracts real timing, easing, spring, and value parameters for live visual simulation.
 */
data class KtAnimationSpec(
    val name: String,
    val api: String,
    val lineNumber: Int,
    val durationMillis: Int = 600,
    val delayMillis: Int = 0,
    val isInfinite: Boolean = false,
    val isSpring: Boolean = false,
    val reverseRepeat: Boolean = false,
    val dampingRatio: Float = 0.7f,
    val stiffness: Float = 400f,
    val easing: String = "FastOutSlowIn",
    val initialValue: Float? = null,
    val targetValue: Float? = null,
    val propertyHint: String = "alpha"
)

object KtAnimationEngine {

    private val apiPatterns: List<Pair<String, Regex>> = listOf(
        "rememberInfiniteTransition" to Regex("""rememberInfiniteTransition\s*\("""),
        "animateFloatAsState" to Regex("""animateFloatAsState\s*\("""),
        "animateDpAsState" to Regex("""animateDpAsState\s*\("""),
        "animateColorAsState" to Regex("""animateColorAsState\s*\("""),
        "AnimatedVisibility" to Regex("""AnimatedVisibility\s*\("""),
        "AnimatedContent" to Regex("""AnimatedContent\s*\("""),
        "Crossfade" to Regex("""Crossfade\s*\("""),
        "LottieAnimation" to Regex("""LottieAnimation\s*\("""),
        "ObjectAnimator" to Regex("""ObjectAnimator\.of(?:Float|Int|Argb)\s*\("""),
        "ValueAnimator" to Regex("""ValueAnimator\.of(?:Float|Int)\s*\(""")
    )

    private val durationRegex = Regex("""duration(?:Millis)?\s*=\s*(\d+)""")
    private val delayRegex = Regex("""delayMillis\s*=\s*(\d+)""")
    private val initFloatRegex = Regex("""initialValue\s*=\s*(-?\d+(?:\.\d+)?)f?""")
    private val targetFloatRegex = Regex("""targetValue\s*=\s*(-?\d+(?:\.\d+)?)f?""")
    private val easingRegex = Regex("""easing\s*=\s*([A-Za-z0-9_]+Easing)""")
    private val reverseRegex = Regex("""RepeatMode\.Reverse""")
    private val springRegex = Regex("""spring\s*\(""")
    private val dampingRegex = Regex("""dampingRatio\s*=\s*(?:Spring\.DampingRatio\w+|(\d+(?:\.\d+)?)f?)""")
    private val stiffnessRegex = Regex("""stiffness\s*=\s*(?:Spring\.Stiffness\w+|(\d+(?:\.\d+)?)f?)""")

    fun hasAnimations(source: String): Boolean {
        return apiPatterns.any { (_, rx) -> rx.containsMatchIn(source) }
    }

    fun analyze(source: String): List<KtAnimationSpec> {
        if (source.isBlank()) return emptyList()
        val results = mutableListOf<KtAnimationSpec>()
        val seenKeys = mutableSetOf<String>()

        for ((api, rx) in apiPatterns) {
            rx.findAll(source).forEach { match ->
                val lineNumber = source.substring(0, match.range.first).count { it == '\n' } + 1
                val snippetEnd = (match.range.first + 420).coerceAtMost(source.length)
                val snippet = source.substring(match.range.first, snippetEnd)

                val duration = durationRegex.find(snippet)?.groupValues?.get(1)?.toIntOrNull()
                    ?: if (api == "rememberInfiniteTransition") 1200 else 500
                val delay = delayRegex.find(snippet)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val isSpring = springRegex.containsMatchIn(snippet)
                val reverseRepeat = reverseRegex.containsMatchIn(snippet)
                val easing = easingRegex.find(snippet)?.groupValues?.get(1) ?: if (isSpring) "Spring" else "FastOutSlowIn"
                val initVal = initFloatRegex.find(snippet)?.groupValues?.get(1)?.toFloatOrNull()
                val targetVal = targetFloatRegex.find(snippet)?.groupValues?.get(1)?.toFloatOrNull()

                val dampingMatch = dampingRegex.find(snippet)?.groupValues?.getOrNull(1)
                val damping = dampingMatch?.toFloatOrNull() ?: when {
                    snippet.contains("HighBouncy") -> 0.25f
                    snippet.contains("MediumBouncy") -> 0.5f
                    snippet.contains("LowBouncy") -> 0.75f
                    snippet.contains("NoBouncy") -> 1.0f
                    else -> 0.7f
                }
                val stiffMatch = stiffnessRegex.find(snippet)?.groupValues?.getOrNull(1)
                val stiffness = stiffMatch?.toFloatOrNull() ?: when {
                    snippet.contains("StiffnessHigh") -> 10000f
                    snippet.contains("StiffnessMediumLow") -> 400f
                    snippet.contains("StiffnessLow") -> 200f
                    snippet.contains("StiffnessVeryLow") -> 50f
                    else -> 1500f
                }

                val propertyHint = inferPropertyHint(snippet, api)
                val key = "$api:$lineNumber"
                if (seenKeys.add(key)) {
                    results.add(
                        KtAnimationSpec(
                            name = "$api (baris $lineNumber)",
                            api = api,
                            lineNumber = lineNumber,
                            durationMillis = duration.coerceIn(80, 10000),
                            delayMillis = delay.coerceIn(0, 5000),
                            isInfinite = api == "rememberInfiniteTransition" || snippet.contains("infiniteRepeatable"),
                            isSpring = isSpring,
                            reverseRepeat = reverseRepeat,
                            dampingRatio = damping,
                            stiffness = stiffness,
                            easing = easing,
                            initialValue = initVal,
                            targetValue = targetVal,
                            propertyHint = propertyHint
                        )
                    )
                }
            }
        }
        return results.sortedBy { it.lineNumber }
    }

    private fun inferPropertyHint(snippet: String, api: String): String {
        val low = snippet.lowercase()
        return when {
            api == "animateColorAsState" || low.contains("color") -> "color"
            low.contains("rotation") || low.contains("rotate") -> "rotation"
            low.contains("scale") -> "scale"
            low.contains("translation") || low.contains("offset") || api == "animateDpAsState" -> "translate"
            else -> "alpha"
        }
    }
}
