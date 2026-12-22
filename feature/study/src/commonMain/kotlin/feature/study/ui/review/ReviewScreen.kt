package feature.study.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import components.sheet.ConfirmSheetContent
import domain.word.model.CardKind
import expects.BackHandler
import feature.study.CardExample
import feature.study.ReviewState
import feature.study.ReviewViewModel
import feature.study.model.ReviewType
import feature.study.ui.components.CardExampleAction
import feature.study.ui.components.CardTyping
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.continue_reviewing
import lexicon.resources.generated.resources.exit_review
import lexicon.resources.generated.resources.exit_review_message
import lexicon.resources.generated.resources.stop_review
import org.jetbrains.compose.resources.stringResource
import overlay.LocalOverlayHost
import overlay.bottomsheet.showSizeToFitBottomSheet

/**
 * Purely declarative review screen — no mutable `remember` cursors, no
 * `LaunchedEffect` for business logic.  All state lives in [ReviewViewModel].
 *
 * Call [ReviewViewModel.startSession] *before* showing this screen, then
 * call [ReviewViewModel.abandonSession] when the user dismisses without
 * completing.
 */
@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    onDismiss: () -> Unit,
    /** The first session before sign-in: no editing and no AI examples, both need an account. */
    isGuest: Boolean = false,
) {
    val state by viewModel.state()
    val reviewState = state.review
    val overlayHost = LocalOverlayHost.current

    val exitReviewTitle = stringResource(Res.string.exit_review)
    val exitReviewMessage = stringResource(Res.string.exit_review_message)
    val continueText = stringResource(Res.string.continue_reviewing)
    val stopText = stringResource(Res.string.stop_review)

    val showExitConfirmation: () -> Unit = {
        overlayHost.showSizeToFitBottomSheet(tag = "exit-confirmation") { nav ->
            ConfirmSheetContent(
                icon = Icons.Rounded.Pause,
                title = exitReviewTitle,
                message = exitReviewMessage,
                confirmText = continueText,
                onConfirm = { nav.dismiss() },
                dismissText = stopText,
                onDismiss = { nav.dismiss(); onDismiss() },
                onClose = { nav.dismiss() },
            )
        }
    }

    // A review in progress asks first; anything else (browsing, empty, error, the summary) just closes.
    BackHandler {
        when {
            reviewState is ReviewState.Active && reviewState.reviewType == ReviewType.REVIEW -> showExitConfirmation()
            reviewState is ReviewState.Completed -> viewModel.acknowledgeCompletion()
            else -> onDismiss()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        when (reviewState) {
            ReviewState.Idle,
            ReviewState.Loading -> LoadingState()

            is ReviewState.Error -> ErrorState(
                error = reviewState.error,
                onRetry = { viewModel.startSession(reviewState.source) },
            )

            is ReviewState.Empty -> EmptyState(nextDueAt = reviewState.nextDueAt, onDismiss = onDismiss)

            is ReviewState.Active -> ReviewContent(
                active = reviewState,
                actions = ReviewActions(
                    onClose = if (reviewState.reviewType == ReviewType.BROWSE) onDismiss else showExitConfirmation,
                    onFlip = viewModel::flipCard,
                    onReview = viewModel::reviewWord,
                    onUndo = viewModel::undoReview,
                    onMeetNext = viewModel::meetNext,
                    onNavigateBack = viewModel::navigateBack,
                    onNavigateForward = viewModel::navigateForward,
                    onEdit = if (isGuest) null else ({
                        overlayHost.showSizeToFitBottomSheet(tag = "edit-word") { nav ->
                            EditWordSheetContent(
                                word = reviewState.currentWord,
                                navigator = nav,
                                onSave = viewModel::updateWord,
                                onDelete = { viewModel.deleteWord(reviewState.currentWord.id) },
                            )
                        }
                    }),
                    onSpeak = viewModel::speakWord,
                    onSkipListening = viewModel::skipListening,
                    onAutoPlayToggle = viewModel::setAutoPlay,
                    onSpeechRateChanged = viewModel::setTtsSpeechRate,
                ),
                typing = reviewState.currentTyped.let { typed ->
                    CardTyping(
                        text = typed?.text,
                        correct = typed?.correct,
                        onStart = viewModel::startTyping,
                        onChange = viewModel::typeAnswer,
                        onCheck = viewModel::checkAnswer,
                    )
                }.takeIf {
                    // Typing a word you have barely met is a wall; it is offered once the word is settling in.
                    reviewState.reviewType == ReviewType.REVIEW &&
                        reviewState.currentKind == CardKind.Read &&
                        reviewState.currentWord.level >= TYPING_MIN_LEVEL
                },
                example = reviewState.currentExample?.status.let { status ->
                    CardExampleAction(
                        cost = state.exampleCost,
                        loading = status == CardExample.Status.Loading,
                        noCredits = status == CardExample.Status.NoCredits,
                        failed = status == CardExample.Status.Failed,
                        onAdd = viewModel::addExample,
                    )
                }.takeUnless { isGuest },
                ttsState = state.ttsState,
                speechRate = state.speechRate,
            )

            is ReviewState.Completed -> ReviewCompletionContent(
                completed = reviewState,
                onNextRound = viewModel::keepGoing,
                onReviewMissed = viewModel::reviewMissed,
                onDismiss = viewModel::acknowledgeCompletion,
            )
        }
    }
}

private const val TYPING_MIN_LEVEL = 2
