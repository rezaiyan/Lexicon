package theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals

private const val MIN_TEXT_CONTRAST = 4.5f

/** Guards the palette: every text colour stays readable on the surface it is meant for. */
class ThemeContrastTest {

    @Test
    fun `light theme text is readable on its surfaces`() = assertEquals(emptyList(), unreadable(LightColorScheme))

    @Test
    fun `dark theme text is readable on its surfaces`() = assertEquals(emptyList(), unreadable(DarkColorScheme))

    private fun unreadable(scheme: ColorScheme): List<String> = with(scheme) {
        val surfaces = mapOf("page" to background, "card" to surface, "sheet" to surfaceContainerLow)
        val texts = mapOf("onSurface" to onSurface, "onSurfaceVariant" to onSurfaceVariant, "primary" to primary)
        val onSurfaces = surfaces.flatMap { (surface, back) ->
            texts.map { (text, front) -> "$text on $surface" to contrast(front, back) }
        }
        val pairs = listOf(
            "onPrimary" to contrast(onPrimary, primary),
            "onPrimaryContainer" to contrast(onPrimaryContainer, primaryContainer),
            "onError" to contrast(onError, error),
            "onErrorContainer" to contrast(onErrorContainer, errorContainer),
            "onSurfaceVariant on surfaceVariant" to contrast(onSurfaceVariant, surfaceVariant),
        )
        (onSurfaces + pairs).filter { it.second < MIN_TEXT_CONTRAST }.map { "${it.first}: ${it.second}" }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
