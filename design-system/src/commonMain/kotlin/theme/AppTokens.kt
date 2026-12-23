package theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// region Spacing

@Immutable
data class AppSpacing(
    val none: Dp = 0.dp,

    val xxxs: Dp = 2.dp,
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 40.dp,
    val xxxl: Dp = 48.dp,

    // Semantic roles — prefer these over raw scale steps in screens
    val screenGutter: Dp = md,
    val sectionGap: Dp = xl,
    val sectionHeaderGap: Dp = sm,
    val cardPadding: Dp = md,
    val heroPadding: Dp = lg,
    val listGap: Dp = xs,
    val inlineGap: Dp = sm,
    val textGap: Dp = xxs,
    val buttonPaddingVertical: Dp = sm,
    val buttonPaddingHorizontal: Dp = lg,
)

// endregion

// region Dimensions

@Immutable
data class AppDimensions(
    // Icon sizes (ascending)
    val iconSizeSmall: Dp = 16.dp,
    val iconSizeMedium: Dp = 20.dp,
    val iconSize: Dp = 24.dp,
    val iconSizeLarge: Dp = 28.dp,
    val iconSizeXLarge: Dp = 32.dp,
    val iconSizeHuge: Dp = 48.dp,
    val iconSizeMassive: Dp = 60.dp,

    // Component heights
    val buttonHeight: Dp = 56.dp,
    val buttonHeightSmall: Dp = 40.dp,
    val inputFieldHeight: Dp = 56.dp,
    val bottomBarHeight: Dp = 80.dp,
    val topBarHeight: Dp = 64.dp,

    // Touch targets (accessibility)
    val touchTarget: Dp = 48.dp,
    val touchTargetSmall: Dp = 40.dp,

    // Content constraints
    /** Wider than any phone page, so phones keep full-width buttons and wide windows don't stretch them. */
    val buttonMaxWidth: Dp = 420.dp,
    val contentMaxWidth: Dp = 500.dp,
    /** Lists and dashboards on a tablet, an unfolded phone or the web: past this, rows are hard to follow. */
    val pageMaxWidth: Dp = 840.dp,
    val dialogMinWidth: Dp = 280.dp,
    val dialogMaxWidth: Dp = 480.dp,

    // Dividers & borders (ascending)
    val hairlineThickness: Dp = 0.5.dp,
    val dividerThickness: Dp = 1.dp,
    val borderWidth: Dp = 1.dp,
    val borderWidthThick: Dp = 4.dp,

    // Specific components
    val profilePictureSize: Dp = 120.dp,
    val progressBarHeight: Dp = 6.dp,
)

// endregion

// region Shapes

@Immutable
data class AppShapes(
    val extraSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large: Dp = 16.dp,
    val extraLarge: Dp = 24.dp,
    /** The physical word card. */
    val wordCard: Dp = 28.dp,
    val pill: Dp = 100.dp,
)

// endregion

// region Elevation

@Immutable
data class AppElevation(
    val none: Dp = 0.dp,
    val low: Dp = 1.dp,
    val medium: Dp = 2.dp,
    val high: Dp = 4.dp,
    val extraHigh: Dp = 6.dp,
    val overlay: Dp = 8.dp,
    val modal: Dp = 12.dp,
)

// endregion

// region Motion

@Immutable
data class AppMotion(
    // Durations (ms) — ascending scale
    val durationXShort: Int = 100,
    val durationShort: Int = 150,
    val durationShort2: Int = 200,
    val durationMedium: Int = 300,
    val durationMedium2: Int = 400,
    val durationLong: Int = 500,
    val durationXLong: Int = 800,
    val durationXXLong: Int = 1200,

    // Easing curves
    val easingStandard: Easing = FastOutSlowInEasing,
    val easingDecelerate: Easing = LinearOutSlowInEasing,
    val easingAccelerate: Easing = FastOutLinearInEasing,
    val easingLinear: Easing = LinearEasing,
    val easingEmphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),

    /**
     * The device asks for less motion: things jump to their end state. Check it before starting a
     * loop or a purely decorative animation.
     */
    val reduced: Boolean = false,
) {
    /** For things that land, like a flipped card or an opened tile: a small overshoot. */
    fun <T> settle(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)

    /** For feedback under the finger: quick, no overshoot. */
    fun <T> press(): FiniteAnimationSpec<T> =
        if (reduced) snap() else spring(stiffness = Spring.StiffnessMedium)

    companion object {
        val Reduced = AppMotion(
            durationXShort = 0,
            durationShort = 0,
            durationShort2 = 0,
            durationMedium = 0,
            durationMedium2 = 0,
            durationLong = 0,
            durationXLong = 0,
            durationXXLong = 0,
            reduced = true,
        )
    }
}

/** Whether the device's "reduce motion" (or "remove animations") setting is on. */
@Composable
internal expect fun rememberReducedMotion(): Boolean

// endregion

// region Opacity

@Immutable
data class AppOpacity(
    // Interaction state layers (M3 spec)
    val hover: Float = 0.08f,
    val focus: Float = 0.12f,
    val pressed: Float = 0.12f,
    val dragged: Float = 0.16f,

    // Content emphasis (ascending)
    val disabled: Float = 0.38f,
    val hint: Float = 0.60f,
    val muted: Float = 0.80f,

    // Surface overlays (ascending)
    val dimming: Float = 0.32f,
    val overlay: Float = 0.50f,
)

// endregion

// region Breakpoints

@Immutable
data class AppBreakpoints(
    val compact: Dp = 0.dp,
    val medium: Dp = 600.dp,
    val expanded: Dp = 840.dp,
    val large: Dp = 1200.dp,
)

// endregion

// region Gradients

// Color constants shared between color schemes and gradients
internal val LightBackground = Color(0xFFF6F3FB)
internal val LightSurface = Color(0xFFFFFFFF)
internal val DarkBackground = Color(0xFF141020)
internal val DarkSurface = Color(0xFF201A30)

@Immutable
data class AppGradients(
    val premiumHero: Brush,
    val primaryWash: Brush,
    val surfaceFade: Brush,
)

private val PremiumHeroBrush = Brush.linearGradient(
    colors = listOf(
        AppColors.subscriptionRecommended,
        AppColors.subscriptionPremiumAccent,
    ),
)

internal val LightGradients = AppGradients(
    premiumHero = PremiumHeroBrush,
    primaryWash = Brush.linearGradient(
        colors = listOf(
            AppColors.primary.copy(alpha = 0.08f),
            AppColors.tertiary.copy(alpha = 0.05f),
        ),
    ),
    surfaceFade = Brush.verticalGradient(
        colors = listOf(
            LightBackground,
            LightSurface,
        ),
    ),
)

internal val DarkGradients = AppGradients(
    premiumHero = PremiumHeroBrush,
    primaryWash = Brush.linearGradient(
        colors = listOf(
            AppColors.primary.copy(alpha = 0.12f),
            AppColors.tertiary.copy(alpha = 0.08f),
        ),
    ),
    surfaceFade = Brush.verticalGradient(
        colors = listOf(
            DarkBackground,
            DarkSurface,
        ),
    ),
)

// endregion
