package presentation.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import components.Skeleton
import components.scaffold.LexiconColumn
import components.sheet.SheetBadge
import components.sheet.SheetGroup
import components.sheet.SheetOptionRow
import components.sheet.SheetPage
import components.sheet.SheetSwitchRow
import core.common.UiState
import domain.tag.model.Tag
import domain.word.model.ReviewSource
import feature.study.StudyProgressViewModel
import feature.study.ui.practice.PracticeActions
import feature.study.ui.practice.PracticeModes
import feature.study.ui.study.LearningStagesSection
import feature.study.ui.study.TagsSection
import feature.study.wordrush.WordRushViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.filter_tag
import lexicon.resources.generated.resources.review_all_in_stage
import lexicon.resources.generated.resources.skip_tag_selector_label
import lexicon.resources.generated.resources.study_loading
import lexicon.resources.generated.resources.study_practice
import lexicon.resources.generated.resources.word_count_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import overlay.LocalOverlayHost
import overlay.bottomsheet.showSizeToFitBottomSheet
import theme.Theme

/** The Practice tab: the fun part, plus studying by tag or stage. All of it is optional. */
@Composable
fun PracticeScreen(owner: ViewModelStoreOwner, sessions: StudySessions) {
    val progressViewModel = koinViewModel<StudyProgressViewModel>(viewModelStoreOwner = owner)
    val wordRushViewModel = koinViewModel<WordRushViewModel>(viewModelStoreOwner = owner)
    val overlayHost = LocalOverlayHost.current
    val state by progressViewModel.state()
    val wordRush = wordRushViewModel.state()
    val canPlay by remember { derivedStateOf { wordRush.value.hasEnoughWords } }

    /**
     * Opens the review directly, or — when [tags] narrow it further and the user hasn't opted
     * out — asks first whether to review everything or a single tag.
     */
    val reviewWithOptionalTagChoice: (ReviewChoice) -> Unit = { choice ->
        if (choice.tags.isEmpty() || state.skipTagSelector) {
            sessions.review(choice.allSource)
        } else {
            overlayHost.showSizeToFitBottomSheet(
                tag = "review-selector-${choice.allSource}",
                properties = DismissableSheetProperties,
            ) { nav ->
                val sheetProgressState by progressViewModel.state()
                ReviewSelectorSheetContent(
                    title = choice.title(),
                    allLabel = choice.allLabel(),
                    allCount = choice.allCount,
                    tags = choice.tags,
                    skipTagSelector = sheetProgressState.skipTagSelector,
                    onSkipTagSelectorChanged = progressViewModel::setSkipTagSelector,
                    onAllSelected = {
                        nav.dismiss()
                        sessions.review(choice.allSource)
                    },
                    onTagSelected = { tag ->
                        nav.dismiss()
                        sessions.review(choice.tagSource(tag))
                    },
                    onClose = { nav.dismiss() },
                )
            }
        }
    }

    LexiconColumn(title = stringResource(Res.string.study_practice)) {
        Column(Modifier.padding(top = Theme.spacing.xs, bottom = Theme.spacing.sectionGap)) {
            when (val progress = state.progress) {
                is UiState.Loading -> Skeleton(
                    label = stringResource(Res.string.study_loading),
                    blocks = PracticeSkeleton,
                )

                is UiState.Error -> LoadError(progress.message, onRetry = progressViewModel::refreshStats)

                is UiState.Loaded -> if (progress.value.totalWords == 0) {
                    EmptyLibrary(onAddWords = sessions.addWords)
                } else {
                    val stats = progress.value
                    PracticeModes(
                        picks = state.practice,
                        canPlay = canPlay,
                        actions = remember(sessions) {
                            PracticeActions(
                                onPlay = sessions.wordRush,
                                onListen = sessions.listen.takeIf { isVoiceSupported },
                                onTalk = sessions.talk.takeIf { isVoiceSupported },
                                onReviewHardest = { words ->
                                    sessions.review(ReviewSource.ByWords(words.map { it.id.toLong() }))
                                },
                            )
                        },
                    )
                    TagsSection(
                        tags = state.tags,
                        onTagClick = { tag -> sessions.review(ReviewSource.ByTag(tag.id)) },
                    )
                    LearningStagesSection(
                        stats = stats,
                        onStageLongClick = { stage, _ -> sessions.review(ReviewSource.ByStage(stage)) },
                        onStageClick = { stage, stageName ->
                            reviewWithOptionalTagChoice(
                                ReviewChoice(
                                    title = { stageName },
                                    allLabel = { stringResource(Res.string.review_all_in_stage, stageName) },
                                    allCount = stats.countFor(stage),
                                    tags = state.stageTagsMap[stage].orEmpty(),
                                    allSource = ReviewSource.ByStage(stage),
                                    tagSource = { tag -> ReviewSource.ByStageAndTag(stage, tag.id) },
                                )
                            )
                        },
                    )
                }
            }
        }
    }
}

/** The big tile, the two beside each other, the list. */
private val PracticeSkeleton = listOf(180.dp, 140.dp, 72.dp, 240.dp)

/** What a tap on "Start Review" or a stage card can review: everything, or one of [tags]. */
private class ReviewChoice(
    val title: @Composable () -> String,
    val allLabel: @Composable () -> String,
    val allCount: Int,
    val tags: List<Tag>,
    val allSource: ReviewSource,
    val tagSource: (Tag) -> ReviewSource,
)

@Composable
private fun ReviewSelectorSheetContent(
    title: String,
    allLabel: String,
    allCount: Int,
    tags: List<Tag>,
    skipTagSelector: Boolean,
    onSkipTagSelectorChanged: (Boolean) -> Unit,
    onAllSelected: () -> Unit,
    onTagSelected: (Tag) -> Unit,
    onClose: () -> Unit,
) {
    SheetPage(title = title, onClose = onClose) {
        SheetGroup {
            SheetOptionRow(
                icon = Icons.Rounded.MenuBook,
                title = allLabel,
                onClick = onAllSelected,
                showDivider = tags.isNotEmpty(),
                trailingContent = { CountBadge(allCount) },
            )
            tags.forEachIndexed { index, tag ->
                SheetOptionRow(
                    icon = Icons.Rounded.Sell,
                    title = tag.name,
                    subtitle = stringResource(Res.string.filter_tag),
                    onClick = { onTagSelected(tag) },
                    showDivider = index < tags.lastIndex,
                    trailingContent = { CountBadge(tag.wordCount.toInt()) },
                )
            }
        }
        SheetGroup {
            SheetSwitchRow(
                title = stringResource(Res.string.skip_tag_selector_label),
                checked = skipTagSelector,
                onCheckedChange = onSkipTagSelectorChanged,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun CountBadge(count: Int) {
    SheetBadge(
        text = pluralStringResource(Res.plurals.word_count_label, count, count),
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = Theme.opacity.focus),
        contentColor = MaterialTheme.colorScheme.primary,
    )
}
