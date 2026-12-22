package components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import components.animation.rememberAnimatedCounter
import theme.Theme

/** A big number that rolls up to [value] when it appears and when it changes. Digits are fixed-width. */
@Composable
fun StatNumber(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val reduced = Theme.motion.reduced
    var target by remember { mutableIntStateOf(if (reduced) value else 0) }
    LaunchedEffect(value) { target = value }
    Text(
        text = rememberAnimatedCounter(target).toString(),
        style = style.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        modifier = modifier.clearAndSetSemantics { contentDescription = value.toString() },
    )
}
