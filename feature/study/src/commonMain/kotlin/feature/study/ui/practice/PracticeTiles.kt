package feature.study.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import domain.word.model.Word
import theme.Theme

/**
 * A practice mode as a tile: a small [picture] made of the learner's own words, a name and one line.
 * The [highlighted] one suits today and is the only filled tile.
 */
@Composable
internal fun PracticeTile(
    title: String,
    line: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    picture: @Composable () -> Unit,
) {
    val container = with(MaterialTheme.colorScheme) { if (highlighted) primary else surface }
    val content = with(MaterialTheme.colorScheme) { if (highlighted) onPrimary else onSurface }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(if (highlighted) Theme.shapes.extraLarge else Theme.shapes.large),
        color = container,
        contentColor = content,
        modifier = modifier.semantics { role = Role.Button },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (enabled) 1f else Theme.opacity.hint)
                .padding(if (highlighted) Theme.spacing.heroPadding else Theme.spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
        ) {
            picture()
            Spacer(Modifier.weight(1f).heightIn(min = Theme.spacing.xs))
            Text(
                text = title,
                style = with(MaterialTheme.typography) { if (highlighted) headlineSmall else titleMedium },
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = line,
                style = with(MaterialTheme.typography) { if (highlighted) bodyLarge else bodySmall },
                color = if (highlighted) content else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val PictureHeight = 52.dp

/** Word Rush: words caught mid-fall, whole ones, running off the tile's edge when they're long. */
@Composable
internal fun FallingWords(words: List<Word>, onFilled: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PictureHeight)
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        words.take(FALLS.size).forEachIndexed { index, word ->
            val (degrees, drop) = FALLS[index]
            Text(
                text = word.originalWord,
                style = Theme.word.row,
                maxLines = 1,
                modifier = Modifier
                    .graphicsLayer { rotationZ = degrees; translationY = drop.dp.toPx() }
                    .clip(RoundedCornerShape(Theme.shapes.medium))
                    .background(
                        with(MaterialTheme.colorScheme) { if (onFilled) onPrimary else primary }
                            .copy(alpha = Theme.opacity.dragged),
                    )
                    .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs),
            )
        }
    }
}

private val FALLS = listOf(-6f to 2f, 3f to -6f, -3f to 5f)

/** Listening: a stretch of sound. */
@Composable
internal fun SoundWave() {
    Row(
        modifier = Modifier.height(PictureHeight).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(WaveGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WAVE.forEach { height ->
            Box(
                Modifier
                    .size(width = WaveBar, height = height.dp)
                    .clip(RoundedCornerShape(Theme.shapes.pill))
                    .background(LocalContentColor.current.copy(alpha = Theme.opacity.hint)),
            )
        }
    }
}

private val WAVE = listOf(12, 26, 40, 20, 34, 44, 24, 14, 30, 18)
private val WaveBar = 5.dp
private val WaveGap = 4.dp

/** Partner: one of the learner's words, being said. */
@Composable
internal fun SpokenWord(word: Word?) {
    Box(
        modifier = Modifier.height(PictureHeight).clearAndSetSemantics { },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = word?.let { "${it.originalWord}…" } ?: "…",
            style = Theme.word.row,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = Theme.shapes.large,
                        topEnd = Theme.shapes.large,
                        bottomEnd = Theme.shapes.large,
                        bottomStart = Theme.shapes.extraSmall,
                    ),
                )
                .background(LocalContentColor.current.copy(alpha = Theme.opacity.focus))
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
        )
    }
}
