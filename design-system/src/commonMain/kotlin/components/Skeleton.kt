package components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import components.animation.animateLoop
import theme.Theme

private val RowHeight = 64.dp
private const val BREATH_MS = 900

/**
 * Grey blocks in the shape of what is coming, so nothing jumps when it arrives. Give one height per
 * block. [label] is what screen readers say instead.
 */
@Composable
fun Skeleton(label: String, blocks: List<Dp>, modifier: Modifier = Modifier) {
    val breath by animateLoop(from = 1f, to = 0.5f, durationMillis = BREATH_MS)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = breath }
            .clearAndSetSemantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        blocks.forEach { height ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(Theme.shapes.large),
                    ),
            )
        }
    }
}

/** [Skeleton] for a list of [rows]. */
@Composable
fun ListSkeleton(label: String, modifier: Modifier = Modifier, rows: Int = 8) {
    Skeleton(label, List(rows) { RowHeight }, modifier)
}
