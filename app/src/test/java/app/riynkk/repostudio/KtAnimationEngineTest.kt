package app.riynkk.repostudio

import app.riynkk.repostudio.data.KtAnimationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KtAnimationEngineTest {

    @Test
    fun detectsComposeAndViewAnimationsWithParams() {
        val sample = """
            val transition = rememberInfiniteTransition(label = "spin")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "rotation"
            )
            val color by animateColorAsState(
                targetValue = Color.Cyan,
                animationSpec = tween(durationMillis = 450),
                label = "tint"
            )
        """.trimIndent()

        assertTrue(KtAnimationEngine.hasAnimations(sample))
        val specs = KtAnimationEngine.analyze(sample)
        assertEquals(2, specs.size)
        assertEquals("rememberInfiniteTransition", specs[0].api)
        assertEquals(900, specs[0].durationMillis)
        assertEquals("LinearEasing", specs[0].easing)
        assertTrue(specs[0].isInfinite)
        assertEquals("animateColorAsState", specs[1].api)
        assertEquals("color", specs[1].propertyHint)
    }
}
