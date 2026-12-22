package theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object AppColors {
    // Brand palette — fixed across light/dark themes
    // In screens use MaterialTheme.colorScheme, which adapts to the theme; these are for logos and confetti.
    val primary = Color(0xFF6A45E0)
    val secondary = Color(0xFF23A06D)
    val tertiary = Color(0xFFFF8A1F)
    val error = Color(0xFFE53170)

    // Subscription colors
    val subscriptionRecommended = Color(0xFF9F7AEA)
    val subscriptionPremiumAccent = Color(0xFF7C3AED)

    // Leaderboard medal colors
    val leaderboardGold = Color(0xFFFFD700)
    val leaderboardSilver = Color(0xFFC0C0C0)
    val leaderboardBronze = Color(0xFFCD7F32)

    // Accent palette — gradient endpoints for study completion, confetti, etc.
    val accentEmerald = Color(0xFF34D399)
    val accentLavender = Color(0xFFA78BFA)
    val accentSkyBlue = Color(0xFF60A5FA)
    val accentAmber = Color(0xFFFBBF24)
    val accentPink = Color(0xFFEC4899)
    val accentIndigo = Color(0xFF818CF8)

    // Login screen — light-theme backdrop gradient (top → middle → bottom) and brand ink
    val loginGradientTop = Color(0xFFF3E4F6)
    val loginGradientMiddle = Color(0xFFEBC6EC)
    val loginGradientBottom = Color(0xFFD3AEF5)
    val brandInk = Color(0xFF3F24A8)

}

@Immutable
data class AppSemanticColors(
    // Status — success
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,

    // Status — warning
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,

    // A word's four stages: grey, light purple, purple, green
    val stageNew: Color,
    val stageLearning: Color,
    val stageStrong: Color,
    val stageKnown: Color,
)

/**
 * Language tile background colors, split by light/dark mode.
 * Keyed by English language name (e.g. "English", "German").
 */
object LanguageColors {
    val light: Map<String, Color> = mapOf(
        "English" to Color(0xFFE8EEF4),
        "German" to Color(0xFFFFF8E1),
        "French" to Color(0xFFE8F0FE),
        "Spanish" to Color(0xFFFFF0E8),
        "Italian" to Color(0xFFE8F5E9),
        "Portuguese" to Color(0xFFE0F2E9),
        "Dutch" to Color(0xFFFFF3E0),
        "Russian" to Color(0xFFE3E8F0),
        "Chinese" to Color(0xFFFFEBEE),
        "Japanese" to Color(0xFFFCE4EC),
        "Korean" to Color(0xFFEDE7F6),
        "Arabic" to Color(0xFFFAF3E0),
        "Turkish" to Color(0xFFFBE9E7),
        "Persian" to Color(0xFFE0F2F1),
    )

    val dark: Map<String, Color> = mapOf(
        "English" to Color(0xFF1F2A38),
        "German" to Color(0xFF3A3420),
        "French" to Color(0xFF1A2840),
        "Spanish" to Color(0xFF3A2820),
        "Italian" to Color(0xFF1B3A25),
        "Portuguese" to Color(0xFF1A3828),
        "Dutch" to Color(0xFF3A3020),
        "Russian" to Color(0xFF282838),
        "Chinese" to Color(0xFF3A1F1F),
        "Japanese" to Color(0xFF3A1E2A),
        "Korean" to Color(0xFF2D1F4E),
        "Arabic" to Color(0xFF38321A),
        "Turkish" to Color(0xFF3A2420),
        "Persian" to Color(0xFF1A3836),
    )
}

internal val LightSemanticColors = AppSemanticColors(
    success = Color(0xFF23A06D),
    onSuccess = Color(0xFF0B1F16),
    successContainer = Color(0xFFD8F3E6),
    onSuccessContainer = Color(0xFF0B3D27),

    warning = Color(0xFFFF8A1F),
    onWarning = Color(0xFF2B1400),
    warningContainer = Color(0xFFFFEEDA),
    onWarningContainer = Color(0xFF5A2C00),

    stageNew = Color(0xFF8A7FA3),
    stageLearning = Color(0xFFB8A3F3),
    stageStrong = Color(0xFF6A45E0),
    stageKnown = Color(0xFF23A06D),
)

internal val DarkSemanticColors = AppSemanticColors(
    success = Color(0xFF3FCF92),
    onSuccess = Color(0xFF0B1F16),
    successContainer = Color(0xFF143C2D),
    onSuccessContainer = Color(0xFFB9F2D7),

    warning = Color(0xFFFFA24A),
    onWarning = Color(0xFF2B1400),
    warningContainer = Color(0xFF45290F),
    onWarningContainer = Color(0xFFFFD9B0),

    stageNew = Color(0xFF9A8EB5),
    stageLearning = Color(0xFF6D57B5),
    stageStrong = Color(0xFFA78BFA),
    stageKnown = Color(0xFF3FCF92),
)
