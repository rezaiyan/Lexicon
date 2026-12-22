package feature.study.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import components.AccentIconBadge
import domain.word.model.PracticeMode
import domain.word.model.PracticePicks
import domain.word.model.Word
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.practice_hardest
import lexicon.resources.generated.resources.practice_listening
import lexicon.resources.generated.resources.practice_listening_line
import lexicon.resources.generated.resources.practice_partner
import lexicon.resources.generated.resources.practice_partner_line
import lexicon.resources.generated.resources.practice_partner_reason
import lexicon.resources.generated.resources.practice_shaky
import lexicon.resources.generated.resources.practice_word_rush_line
import lexicon.resources.generated.resources.practice_word_rush_reason
import lexicon.resources.generated.resources.word_rush
import lexicon.resources.generated.resources.word_rush_add_words
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** The mode that suits today, large and with its reason; then the others; then the hardest words. */
@Composable
fun PracticeModes(
    picks: PracticePicks,
    /** Enough words for Word Rush. */
    canPlay: Boolean,
    actions: PracticeActions,
    modifier: Modifier = Modifier,
) {
    val modes = buildList {
        add(PracticeMode.WordRush)
        if (actions.onListen != null) add(PracticeMode.Listening)
        if (actions.onTalk != null) add(PracticeMode.Partner)
    }
    val first = picks.suggest(canPlay, hasVoice = actions.onListen != null) ?: modes.first()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        ModeTile(first, picks, canPlay, actions, highlighted = true, Modifier.fillMaxWidth())
        val others = modes - first
        if (others.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            ) {
                others.forEach { mode ->
                    ModeTile(mode, picks, canPlay, actions, highlighted = false, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        if (picks.hardest.isNotEmpty()) {
            HardestRow(picks.hardest, onClick = { actions.onReviewHardest(picks.hardest) })
        }
    }
}

@Composable
private fun ModeTile(
    mode: PracticeMode,
    picks: PracticePicks,
    canPlay: Boolean,
    actions: PracticeActions,
    highlighted: Boolean,
    modifier: Modifier,
) = when (mode) {
    PracticeMode.WordRush -> PracticeTile(
        title = stringResource(Res.string.word_rush),
        line = when {
            !canPlay -> stringResource(Res.string.word_rush_add_words)
            !highlighted -> stringResource(Res.string.practice_word_rush_line)
            picks.shakyCount > 0 ->
                pluralStringResource(Res.plurals.practice_shaky, picks.shakyCount, picks.shakyCount)
            else -> stringResource(Res.string.practice_word_rush_reason)
        },
        onClick = actions.onPlay,
        modifier = modifier,
        enabled = canPlay,
        highlighted = highlighted,
    ) { FallingWords(if (highlighted) picks.samples else picks.samples.take(1), onFilled = highlighted) }

    PracticeMode.Listening -> PracticeTile(
        title = stringResource(Res.string.practice_listening),
        line = stringResource(Res.string.practice_listening_line),
        onClick = { actions.onListen?.invoke() },
        modifier = modifier,
        highlighted = highlighted,
    ) { SoundWave() }

    PracticeMode.Partner -> PracticeTile(
        title = stringResource(Res.string.practice_partner),
        line = stringResource(
            if (highlighted) Res.string.practice_partner_reason else Res.string.practice_partner_line,
        ),
        onClick = { actions.onTalk?.invoke() },
        modifier = modifier,
        highlighted = highlighted,
    ) { SpokenWord(picks.samples.firstOrNull()) }
}

/** One tap into a session of the words forgotten most. */
@Composable
private fun HardestRow(words: List<Word>, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Theme.shapes.large),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(Theme.spacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            AccentIconBadge(icon = Icons.Rounded.TrackChanges, accent = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(Res.plurals.practice_hardest, words.size, words.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = words.joinToString { it.originalWord },
                    style = Theme.word.row.copy(fontWeight = FontWeight.Normal, fontSize = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
