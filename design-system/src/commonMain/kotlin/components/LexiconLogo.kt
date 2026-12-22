package components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import theme.Theme

private const val CORNER_FRACTION = 0.29f
private val TileStart = Color(0xFF7472EA)
private val TileEnd = Color(0xFF6A22DB)
private val LeftPage = Color(0xFFC2C0F2)

/** The open book from the app icon: the only logo the app shows. Decorative, so name the app next to it. */
@Composable
fun LexiconLogo(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * CORNER_FRACTION)
    Canvas(
        modifier
            .size(size)
            .shadow(elevation = Theme.elevation.modal, shape = shape, spotColor = TileEnd)
            .clip(shape),
    ) {
        drawRect(
            Brush.linearGradient(
                colors = listOf(TileStart, TileEnd),
                start = Offset(0f, this.size.height),
                end = Offset(this.size.width, 0f),
            ),
        )
        drawPage(LeftPage, outerX = 0.17f, outerTop = 0.28f)
        drawPage(Color.White, outerX = 0.83f, outerTop = 0.2f)
    }
}

/** One page, from its outer edge to the spine. All numbers are fractions of the tile. */
private fun DrawScope.drawPage(color: Color, outerX: Float, outerTop: Float) {
    val spineX = 0.465f
    val spineTop = 0.64f
    val bottom = 0.795f
    val tile: Size = size
    val page = Path().apply {
        moveTo(tile.width * outerX, tile.height * outerTop)
        lineTo(tile.width * spineX, tile.height * spineTop)
        lineTo(tile.width * spineX, tile.height * bottom)
        lineTo(tile.width * outerX, tile.height * bottom)
        close()
    }
    drawPath(page, color)
}
