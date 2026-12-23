package components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import theme.Theme

private const val CORNER_FRACTION = 0.29f

/** The paths below are drawn on a tile of 100 x 100. */
private const val TILE_UNITS = 100f
private const val LETTER_H =
    "M33.75 19.5a8.25 8.25 0 0 1 8.25 8.25V35.5a5.5 5.5 0 0 0 5.5 5.5H52.5a5.5 5.5 0 0 0 5.5 -5.5V27.75" +
        "a8.25 8.25 0 0 1 16.5 0V72.25a8.25 8.25 0 0 1 -16.5 0" +
        "V64.5a5.5 5.5 0 0 0 -5.5 -5.5H47.5a5.5 5.5 0 0 0 -5.5 5.5V72.25" +
        "a8.25 8.25 0 0 1 -16.5 0V27.75a8.25 8.25 0 0 1 8.25 -8.25Z"
private const val ABOVE_WAVE = "M8 57.75H12.48C38.37 63.95 58.37 31.95 88.48 37.75H92V0H8Z"
private const val BELOW_WAVE = "M8 62.25H11.52C41.63 68.05 61.63 36.05 87.52 42.25H92V100H8Z"

private val TileColors = arrayOf(
    0f to Color(0xFFFF9E57),
    0.2f to Color(0xFFE0689A),
    0.48f to Color(0xFF8A4BEE),
    0.74f to Color(0xFF5526D0),
    1f to Color(0xFF2C1290),
)

/**
 * The H split by a wave from the app icon: the only logo the app shows. Decorative, so name the app next to it.
 * `scripts/make-logo.py` draws the same paths into the icon files; change both together.
 */
@Composable
fun LexiconLogo(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * CORNER_FRACTION)
    val letter = remember { parsePath(LETTER_H) }
    val above = remember { parsePath(ABOVE_WAVE) }
    val below = remember { parsePath(BELOW_WAVE) }
    Canvas(
        modifier
            .size(size)
            .shadow(elevation = Theme.elevation.modal, shape = shape, spotColor = TileColors.last().second)
            .clip(shape),
    ) {
        drawRect(
            Brush.linearGradient(
                colorStops = TileColors,
                start = Offset(0f, this.size.height),
                end = Offset(this.size.width, 0f),
            ),
        )
        scale(this.size.width / TILE_UNITS, pivot = Offset.Zero) {
            clipPath(letter) {
                drawPath(above, Color.White)
                drawPath(below, Color.White)
            }
        }
    }
}

private fun parsePath(data: String): Path = PathParser().parsePathString(data).toPath()
