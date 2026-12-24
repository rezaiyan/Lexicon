package presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import components.AccentIconBadge
import components.ErrorScreen
import components.PrimaryButton
import components.Skeleton
import components.scaffold.LexiconColumn
import core.common.UiState
import domain.focus.model.LearningFocus
import feature.study.StudyProgressState
import feature.study.StudyProgressViewModel
import feature.study.celebration.CelebrationViewModel
import feature.study.ui.celebration.WeeklyRecapCard
import feature.study.ui.focus.CreditsIntroCard
import feature.study.ui.focus.FocusIntroCard
import feature.study.ui.focus.FocusLanguageIcon
import feature.study.ui.focus.FocusNudgeCard
import feature.study.ui.focus.LanguageSwitcherSheetContent
import feature.study.ui.focus.MovedNoteCard
import feature.study.ui.today.TodayContent
import feature.study.ui.today.TodayHeader
import feature.study.wordrush.WordRushViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.focus_all_languages
import lexicon.resources.generated.resources.focus_current
import lexicon.resources.generated.resources.import_words
import lexicon.resources.generated.resources.no_connection
import lexicon.resources.generated.resources.offline_changes_will_sync
import lexicon.resources.generated.resources.pace_subtitle
import lexicon.resources.generated.resources.pace_title
import lexicon.resources.generated.resources.retry
import lexicon.resources.generated.resources.study_error_title
import lexicon.resources.generated.resources.study_load_failed
import lexicon.resources.generated.resources.study_loading
import lexicon.resources.generated.resources.today_empty_body
import lexicon.resources.generated.resources.today_empty_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import overlay.LocalOverlayHost
import overlay.bottomsheet.showSizeToFitBottomSheet
import presentation.ui.components.DailyGoalContent
import theme.Theme

/** The Today tab: the state of the day, one number, one button. Everything else lives in another tab. */
@Composable
fun TodayScreen(owner: ViewModelStoreOwner, sessions: StudySessions) {
    val progressViewModel = koinViewModel<StudyProgressViewModel>(viewModelStoreOwner = owner)
    val wordRushViewModel = koinViewModel<WordRushViewModel>(viewModelStoreOwner = owner)
    val overlayHost = LocalOverlayHost.current
    val state by progressViewModel.state()
    val celebrationViewModel = koinViewModel<CelebrationViewModel>(viewModelStoreOwner = owner)
    val wordRush = wordRushViewModel.state()
    val canPlay by remember { derivedStateOf { wordRush.value.hasEnoughWords } }

    val openFocusSwitcher: () -> Unit = {
        overlayHost.showSizeToFitBottomSheet(
            tag = "focus-switcher",
            properties = DismissableSheetProperties,
        ) { nav ->
            val sheetProgressState by progressViewModel.state()
            LanguageSwitcherSheetContent(
                focus = sheetProgressState.focus,
                languages = sheetProgressState.languages,
                onSelect = { focus ->
                    progressViewModel.selectFocus(focus)
                    nav.dismiss()
                },
            )
        }
    }

    val openPaceSheet: () -> Unit = {
        overlayHost.showSizeToFitBottomSheet(
            tag = "daily-pace",
            properties = DismissableSheetProperties,
        ) { nav ->
            val sheetProgressState by progressViewModel.state()
            DailyGoalContent(
                selectedGoal = sheetProgressState.dailyGoal,
                onGoalSelected = { words ->
                    progressViewModel.setPace(words)
                    nav.dismiss()
                },
                onClose = { nav.dismiss() },
                title = stringResource(Res.string.pace_title),
                subtitle = stringResource(Res.string.pace_subtitle),
            )
        }
    }

    LexiconColumn {
        Column(Modifier.padding(bottom = Theme.spacing.lg)) {
            // An empty library has nothing left either, but that is no finished day.
            val hasWords = ((state.progress as? UiState.Loaded)?.value?.totalWords ?: 0) > 0
            TodayHeader(isDayDone = hasWords && state.path?.isDayDone == true, streak = state.streak) {
                if (state.showFocusSwitcher) FocusButton(state.focus, onClick = openFocusSwitcher)
            }
            when (val progress = state.progress) {
                is UiState.Loading -> Skeleton(
                    label = stringResource(Res.string.study_loading),
                    blocks = TodaySkeleton,
                )

                is UiState.Error -> LoadError(progress.message, onRetry = progressViewModel::refreshStats)

                is UiState.Loaded -> {
                    TodayNotice(state, progressViewModel, celebrationViewModel, onAddWords = sessions.addWords)
                    val path = state.path
                    if (progress.value.totalWords == 0 || path == null) {
                        EmptyLibrary(onAddWords = sessions.addWords)
                    } else {
                        TodayContent(
                            path = path,
                            streak = state.streak,
                            coveredDays = state.coveredDays,
                            todaysWords = state.todaysWords,
                            reward = state.credits?.studyReward,
                            onPlay = sessions.wordRush.takeIf { canPlay },
                            onStudy = sessions.review,
                            onChangePace = openPaceSheet,
                        )
                    }
                }
            }
        }
    }
}

/** Number line, card, button, week: the shape of a normal day. */
private val TodaySkeleton = listOf(32.dp, 200.dp, 56.dp, 88.dp)

/** At most one note above the day, so Today never turns into a stack of cards. */
@Composable
private fun TodayNotice(
    state: StudyProgressState,
    viewModel: StudyProgressViewModel,
    celebrationViewModel: CelebrationViewModel,
    onAddWords: () -> Unit,
) {
    val celebration by celebrationViewModel.state()
    val modifier = Modifier.padding(bottom = Theme.spacing.md)
    val nudge = state.nudge
    val creditsIntro = state.creditsIntro
    when {
        state.showMovedNote && (state.progress as? UiState.Loaded)?.value?.totalWords != 0 ->
            MovedNoteCard(onGotIt = viewModel::dismissMovedNote, modifier = modifier)
        celebration.recap != null -> WeeklyRecapCard(
            onOpen = celebrationViewModel::openRecap,
            onDismiss = celebrationViewModel::dismissRecap,
            modifier = modifier,
        )
        state.showFocusSwitcher && state.showIntro -> FocusIntroCard(
            languageCount = state.languages.size,
            onGotIt = viewModel::acknowledgeIntro,
            modifier = modifier,
        )
        nudge != null -> FocusNudgeCard(
            summary = nudge,
            onSwitch = { viewModel.selectFocus(LearningFocus.Single(nudge.language)) },
            onDismiss = viewModel::dismissNudge,
            modifier = modifier,
        )
        creditsIntro != null -> CreditsIntroCard(
            credits = creditsIntro,
            onTry = {
                viewModel.dismissCreditsIntro(used = true)
                onAddWords()
            },
            onDismiss = { viewModel.dismissCreditsIntro(used = false) },
            modifier = modifier,
        )
    }
}

@Composable
private fun FocusButton(focus: LearningFocus, onClick: () -> Unit) {
    val current = when (focus) {
        is LearningFocus.Single -> focus.language.nativeName
        LearningFocus.All -> stringResource(Res.string.focus_all_languages)
    }
    IconButton(onClick = onClick) {
        Icon(
            imageVector = FocusLanguageIcon,
            contentDescription = stringResource(Res.string.focus_current, current),
            tint = with(MaterialTheme.colorScheme) { if (focus is LearningFocus.Single) primary else onSurfaceVariant },
        )
    }
}

@Composable
internal fun LoadError(message: String, onRetry: () -> Unit) {
    val isNetworkError = NetworkErrorHints.any { message.contains(it, ignoreCase = true) }
    ErrorScreen(
        message = when {
            isNetworkError -> stringResource(Res.string.offline_changes_will_sync)
            message.isNotEmpty() -> message
            else -> stringResource(Res.string.study_load_failed)
        },
        title = stringResource(if (isNetworkError) Res.string.no_connection else Res.string.study_error_title),
        icon = if (isNetworkError) Icons.Rounded.WifiOff else null,
        retryLabel = stringResource(Res.string.retry),
        onRetry = onRetry,
    )
}

private val NetworkErrorHints = listOf("timeout", "connect", "network", "internet")

/** No words yet: the only useful step is adding some. */
@Composable
internal fun EmptyLibrary(onAddWords: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        AccentIconBadge(icon = Icons.Rounded.Style, accent = MaterialTheme.colorScheme.primary, size = 88.dp)
        Text(
            text = stringResource(Res.string.today_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.today_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = Theme.spacing.xs),
        )
        PrimaryButton(text = stringResource(Res.string.import_words), onClick = onAddWords)
    }
}
