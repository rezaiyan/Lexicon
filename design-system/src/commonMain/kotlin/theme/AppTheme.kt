package theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// region CompositionLocals

val LocalSpacing = staticCompositionLocalOf { AppSpacing() }
val LocalDimensions = staticCompositionLocalOf { AppDimensions() }
val LocalShapes = staticCompositionLocalOf { AppShapes() }
val LocalElevation = staticCompositionLocalOf { AppElevation() }
val LocalMotion = staticCompositionLocalOf { AppMotion() }
val LocalOpacity = staticCompositionLocalOf { AppOpacity() }
val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
val LocalBreakpoints = staticCompositionLocalOf { AppBreakpoints() }
val LocalWordType = staticCompositionLocalOf { wordTypography(FontFamily.Serif) }
val LocalGradients = staticCompositionLocalOf { LightGradients }

// endregion

// region Color Schemes

// Three layers: background (page), surface (card), surfaceContainerHigh (raised). Sheets use
// surfaceContainerLow, set here so Material never falls back to its own lavender.
val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6A45E0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9E1FD),
    onPrimaryContainer = Color(0xFF2E1A6B),

    secondary = Color(0xFF23A06D),
    onSecondary = Color(0xFF0B1F16),
    secondaryContainer = Color(0xFFD8F3E6),
    onSecondaryContainer = Color(0xFF0B3D27),

    tertiary = Color(0xFFFF8A1F),
    onTertiary = Color(0xFF2B1400),
    tertiaryContainer = Color(0xFFFFEEDA),
    onTertiaryContainer = Color(0xFF5A2C00),

    error = Color(0xFFC8215D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF3E0019),

    background = Color(0xFFF6F3FB),
    onBackground = Color(0xFF1D1533),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D1533),
    surfaceVariant = Color(0xFFEBE5F7),
    onSurfaceVariant = Color(0xFF5F5577),

    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3FB),
    surfaceContainer = Color(0xFFF1ECFA),
    surfaceContainerHigh = Color(0xFFEBE5F7),
    surfaceContainerHighest = Color(0xFFE2DAF2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2DAF2),
    inverseSurface = Color(0xFF2A2340),
    inverseOnSurface = Color(0xFFF5F1FE),
    inversePrimary = Color(0xFFA78BFA),

    outline = Color(0xFF8A7FA3),
    outlineVariant = Color(0xFFE2DAF2),
)

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1A1230),
    primaryContainer = Color(0xFF352A5C),
    onPrimaryContainer = Color(0xFFE9E1FD),

    secondary = Color(0xFF3FCF92),
    onSecondary = Color(0xFF0B1F16),
    secondaryContainer = Color(0xFF143C2D),
    onSecondaryContainer = Color(0xFFB9F2D7),

    tertiary = Color(0xFFFFA24A),
    onTertiary = Color(0xFF2B1400),
    tertiaryContainer = Color(0xFF45290F),
    onTertiaryContainer = Color(0xFFFFD9B0),

    error = Color(0xFFFF7BA5),
    onError = Color(0xFF3E0019),
    errorContainer = Color(0xFF5E1735),
    onErrorContainer = Color(0xFFFFD9E3),

    background = Color(0xFF141020),
    onBackground = Color(0xFFF5F1FE),
    surface = Color(0xFF201A30),
    onSurface = Color(0xFFF5F1FE),
    surfaceVariant = Color(0xFF2B2440),
    onSurfaceVariant = Color(0xFFB3A8CB),

    surfaceContainerLowest = Color(0xFF100C1A),
    surfaceContainerLow = Color(0xFF1A1528),
    surfaceContainer = Color(0xFF251E38),
    surfaceContainerHigh = Color(0xFF2B2440),
    surfaceContainerHighest = Color(0xFF382F52),
    surfaceBright = Color(0xFF382F52),
    surfaceDim = Color(0xFF100C1A),
    inverseSurface = Color(0xFFF5F1FE),
    inverseOnSurface = Color(0xFF1D1533),
    inversePrimary = Color(0xFF6A45E0),

    outline = Color(0xFF7D7199),
    outlineVariant = Color(0xFF342C4B),
)

// endregion

// region Typography

private fun appTypography(fontFamily: FontFamily? = null): Typography {
    val ff = fontFamily
    return Typography(
        displayLarge = TextStyle(
            fontFamily = ff,
            fontSize = 57.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 64.sp,
            letterSpacing = (-0.5).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = ff,
            fontSize = 45.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 52.sp,
            letterSpacing = (-0.25).sp,
        ),
        displaySmall = TextStyle(
            fontFamily = ff,
            fontSize = 36.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 44.sp,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = ff,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 40.sp,
            letterSpacing = (-0.25).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = ff,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 36.sp,
            letterSpacing = 0.sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = ff,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = ff,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 28.sp,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = ff,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = ff,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = ff,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 26.sp,
            letterSpacing = 0.5.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = ff,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 22.sp,
            letterSpacing = 0.25.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = ff,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 18.sp,
            letterSpacing = 0.4.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = ff,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = ff,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = ff,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
        ),
    )
}

/**
 * The serif voice, only for words being learned and their examples, so a word is recognisable
 * anywhere. Everything else is DM Sans. Scripts Literata lacks fall back to the system font.
 */
@Immutable
data class WordTypography(
    /** The word on a review card. */
    val hero: TextStyle,
    /** The word as a page or sheet title, or a game prompt. */
    val title: TextStyle,
    /** The word in a list row. */
    val row: TextStyle,
    /** An example sentence. */
    val example: TextStyle,
)

private fun wordTypography(family: FontFamily): WordTypography {
    val word = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    return WordTypography(
        hero = word.copy(fontSize = 42.sp, lineHeight = 48.sp),
        title = word.copy(fontSize = 28.sp, lineHeight = 34.sp),
        row = word.copy(fontSize = 18.sp, lineHeight = 24.sp),
        example = TextStyle(fontFamily = family, fontSize = 18.sp, lineHeight = 27.sp),
    )
}

// endregion

// region Material3 Shapes

private fun appMaterialShapes(): Shapes {
    val shapes = AppShapes()
    return Shapes(
        extraSmall = RoundedCornerShape(shapes.extraSmall),
        small = RoundedCornerShape(shapes.small),
        medium = RoundedCornerShape(shapes.medium),
        large = RoundedCornerShape(shapes.large),
        extraLarge = RoundedCornerShape(shapes.extraLarge),
    )
}

// endregion

// region Theme

@Composable
fun LexiconTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val gradients = if (darkTheme) DarkGradients else LightGradients
    val fontFamily = platformFontFamily()
    val typography = appTypography(fontFamily)

    CompositionLocalProvider(
        // The app is in English on every phone, also on right-to-left ones
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalSpacing provides AppSpacing(),
        LocalDimensions provides AppDimensions(),
        LocalShapes provides AppShapes(),
        LocalElevation provides AppElevation(),
        LocalMotion provides if (rememberReducedMotion()) AppMotion.Reduced else AppMotion(),
        LocalWordType provides wordTypography(literataFontFamily()),
        LocalOpacity provides AppOpacity(),
        LocalSemanticColors provides semanticColors,
        LocalBreakpoints provides AppBreakpoints(),
        LocalGradients provides gradients,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = appMaterialShapes(),
            content = content,
        )
    }
}

object Theme {
    val spacing: AppSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSpacing.current

    val dimensions: AppDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalDimensions.current

    val shapes: AppShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalShapes.current

    val elevation: AppElevation
        @Composable
        @ReadOnlyComposable
        get() = LocalElevation.current

    val motion: AppMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalMotion.current

    /** Serif styles for the words being learned. */
    val word: WordTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalWordType.current

    val opacity: AppOpacity
        @Composable
        @ReadOnlyComposable
        get() = LocalOpacity.current

    val colors: AppSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSemanticColors.current

    val breakpoints: AppBreakpoints
        @Composable
        @ReadOnlyComposable
        get() = LocalBreakpoints.current

    val gradients: AppGradients
        @Composable
        @ReadOnlyComposable
        get() = LocalGradients.current
}

// endregion
