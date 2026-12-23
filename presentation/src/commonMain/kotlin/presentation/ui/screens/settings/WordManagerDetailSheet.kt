package presentation.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.ReportTextButton
import components.StageBadge
import components.sheet.SheetGroup
import components.sheet.SheetOptionRow
import components.sheet.SheetPage
import domain.common.util.EpochDateFormatter
import domain.tag.model.Tag
import domain.tts.model.TtsState
import domain.word.model.DueIn
import domain.word.model.ExampleSentence
import domain.word.model.LearningStage
import domain.word.model.Word
import feature.study.ui.components.CardExampleAction
import feature.study.ui.components.ExampleButton
import feature.study.ui.components.ExampleNote
import feature.study.ui.components.SpeakerButton
import feature.words.model.ExampleRequest
import feature.words.model.WordPageState
import kotlin.time.Clock
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.assign_tags
import lexicon.resources.generated.resources.delete
import lexicon.resources.generated.resources.edit
import lexicon.resources.generated.resources.filter_tag
import lexicon.resources.generated.resources.report_word
import lexicon.resources.generated.resources.word_languages_added
import lexicon.resources.generated.resources.word_next_review
import lexicon.resources.generated.resources.word_not_started
import lexicon.resources.generated.resources.word_practise
import lexicon.resources.generated.resources.word_ready_now
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.localizedName

/** A word's page: how it sounds, what it means, an example, and where it stands. */
@Composable
internal fun WordDetailSheetContent(word: Word, tags: List<Tag>, page: WordPageState, actions: WordSheetActions) {
    val assignedTags = tags.filter { it.id in word.tagIds }

    SheetPage(
        title = word.originalWord,
        // Its own language, so a long word breaks at a syllable with a hyphen.
        titleStyle = Theme.word.title.copy(
            hyphens = Hyphens.Auto,
            localeList = LocaleList(word.targetLanguage.code),
        ),
        titleAction = actions.onSpeak?.let { { WordSpeaker(page.ttsOf(word.id), it) } },
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.word_practise),
                onClick = actions.onPractise,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Text(
            text = word.translation,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        SheetCard {
            if (word.description.isNotBlank()) {
                val sentence = remember(word.originalWord, word.description) { ExampleSentence.of(word) }
                ExampleNote(word.description, sentence, TextAlign.Start)
            } else {
                val status = page.exampleStatusOf(word.id)
                ExampleButton(
                    CardExampleAction(
                        cost = page.exampleCost,
                        loading = status == ExampleRequest.Status.Loading,
                        noCredits = status == ExampleRequest.Status.NoCredits,
                        failed = status == ExampleRequest.Status.Failed,
                        onAdd = actions.onAddExample,
                    ),
                )
            }
        }

        SheetCard {
            StageBadge(level = word.level, stage = LearningStage.fromLevel(word.level).look)
            Text(
                text = nextReviewText(word),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    Res.string.word_languages_added,
                    word.targetLanguage.localizedName,
                    word.sourceLanguage.localizedName,
                    EpochDateFormatter.toShortDate(word.dateAdded),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SheetGroup {
            SheetOptionRow(
                icon = Icons.AutoMirrored.Rounded.Label,
                title = stringResource(if (assignedTags.isEmpty()) Res.string.assign_tags else Res.string.filter_tag),
                subtitle = assignedTags.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.name },
                onClick = actions.onAssignTags,
                showDivider = true,
            )
            SheetOptionRow(
                icon = Icons.Rounded.Edit,
                title = stringResource(Res.string.edit),
                onClick = actions.onEdit,
                showDivider = true,
            )
            SheetOptionRow(
                icon = Icons.Rounded.DeleteOutline,
                title = stringResource(Res.string.delete),
                titleColor = MaterialTheme.colorScheme.error,
                onClick = actions.onDelete,
                showDivider = false,
                showChevron = false,
            )
        }

        ReportTextButton(
            text = stringResource(Res.string.report_word),
            onReport = actions.onReport,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun WordSpeaker(ttsState: TtsState, onSpeak: () -> Unit) = SpeakerButton(ttsState, size = 48.dp, onSpeak)

@Composable
private fun SheetCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(Theme.shapes.large))
            .padding(Theme.spacing.md),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        content = content,
    )
}

/** A word not started yet has no review date of its own; the daily pace starts it. */
@Composable
private fun nextReviewText(word: Word): String {
    val isDue = DueIn.of(word.nextReviewDate, Clock.System.now().toEpochMilliseconds()) == DueIn.Now
    return when {
        word.lastReviewDate <= 0L -> stringResource(Res.string.word_not_started)
        isDue -> stringResource(Res.string.word_ready_now)
        else -> stringResource(Res.string.word_next_review, EpochDateFormatter.toShortDate(word.nextReviewDate))
    }
}
