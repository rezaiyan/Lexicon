package theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** WCAG AA for normal-size text. */
private const val MinTextContrast = 4.5f
private const val LerpSteps = 20

/** The strongest tint of a brand color its own text sits on (pills, badges, chips). */
private const val TintAlpha = 0.15f

fun contrastRatio(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

/** This color, moved toward [ink] only as far as needed to be readable as text on [background]. */
fun Color.legibleOn(background: Color, ink: Color): Color =
    (0..LerpSteps).asSequence()
        .map { lerp(this, ink, it / LerpSteps.toFloat()) }
        .firstOrNull { contrastRatio(it, background) >= MinTextContrast }
        ?: ink

/**
 * Brand green, orange and pink are made for fills and icons; as text they are too faint. Use this for
 * text in such a color, on a surface or on a light tint of the same color.
 */
@Composable
@ReadOnlyComposable
fun Color.legible(): Color {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val base = if (isDark) scheme.surfaceContainerHigh else scheme.surface
    return legibleOn(background = copy(alpha = TintAlpha).compositeOver(base), ink = scheme.onSurface)
}
