package theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegibleColorTest {

    private val brand = listOf(
        AppColors.primary, AppColors.secondary, AppColors.tertiary, AppColors.error,
        AppColors.accentAmber, AppColors.leaderboardGold,
    )

    @Test
    fun `brand colors become readable text on their own tint in light and dark`() {
        val themes = listOf(Color.White to Color(0xFF1E1E1E), Color(0xFF2C2C2C) to Color.White)
        for ((surface, ink) in themes) for (color in brand) {
            val tint = color.copy(alpha = 0.15f).compositeOver(surface)
            assertTrue(contrastRatio(color.legibleOn(tint, ink), tint) >= 4.5f, "$color on $surface")
        }
    }

    @Test
    fun `a color that is already readable stays as it is`() {
        assertEquals(Color.Black, Color.Black.legibleOn(Color.White, ink = Color.Red))
    }
}
