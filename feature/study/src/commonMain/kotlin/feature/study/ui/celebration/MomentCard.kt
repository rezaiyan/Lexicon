package feature.study.ui.celebration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.LexiconLogo
import theme.AppColors
import theme.Theme

private val CardMinHeight = 400.dp
private val CardMaxWidth = 420.dp
private val LogoSize = 28.dp
private const val APP_NAME = "Lexicon"

/** One look in light and dark, because it also leaves the app as a picture. */
private val CardBrush = Brush.linearGradient(listOf(AppColors.primary, AppColors.brandInk))

/**
 * A card worth keeping: brand colours, the content in the middle, the app's name at the foot.
 * With [capture], what it draws is also recorded there, edge to edge, to be shared as an image.
 */
@Composable
internal fun MomentCard(
    modifier: Modifier = Modifier,
    capture: GraphicsLayer? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val record = if (capture == null) {
        Modifier
    } else {
        Modifier.drawWithContent {
            capture.record { this@drawWithContent.drawContent() }
            drawLayer(capture)
        }
    }
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(
            modifier = modifier
                .widthIn(max = CardMaxWidth)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Theme.shapes.wordCard))
                .then(record)
                .background(CardBrush)
                .heightIn(min = CardMinHeight)
                .padding(Theme.spacing.heroPadding),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            ) {
                LexiconLogo(size = LogoSize)
                Text(APP_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
