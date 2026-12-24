package presentation.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStoreOwner
import components.snackbar.showSuccess
import core.common.UiState
import core.getPlatformName
import domain.word.model.LearningStage
import domain.word.model.ReviewSource
import events.OnEvents
import expects.rememberStoreRatingRequest
import feature.settings.ReminderViewModel
import feature.sharing.ui.SharedListSheet
import feature.study.ReviewEffect
import feature.study.ReviewState
import feature.study.ReviewViewModel
import feature.study.StudyProgressEffect
import feature.study.StudyProgressViewModel
import feature.study.celebration.CelebrationViewModel
import feature.study.conversation.ConversationViewModel
import feature.study.listening.ListeningViewModel
import feature.study.ui.conversation.ConversationScreen
import feature.study.ui.listening.ListeningScreen
import feature.study.ui.review.ReviewScreen
import feature.study.ui.study.DayDoneContent
import feature.study.ui.wordrush.WordRushGameScreen
import feature.study.wordrush.WordRushEffect
import feature.study.wordrush.WordRushViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.shared_list_nothing_new
import lexicon.resources.generated.resources.word_added_title
import lexicon.resources.generated.resources.words_added_title
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import overlay.LocalOverlayHost
import overlay.bottomsheet.BottomSheetProperties
import overlay.bottomsheet.showSizeToFitBottomSheet
import overlay.fullscreen.FullScreenContainer
import overlay.fullscreen.FullScreenProperties
import overlay.fullscreen.showFullScreen
import presentation.navigation.NotificationNavigator
import presentation.ui.LocalSnackbarHostState
import presentation.ui.components.ScopedViewModelStore
import presentation.ui.components.imports.AddWordsSheet
import presentation.ui.components.settings.showNotificationSettingsSheet

/** Non-dismissable sheet configuration reused for import flows. */
internal val LockedSheetProperties = BottomSheetProperties(
    dismissOnTouchOutside = false,
    dismissOnBackPress = false,
    isNavigationBarsPaddingEnabled = true,
    sheetGesturesEnabled = false,
    showDragHandle = false,
)

internal val DismissableSheetProperties = BottomSheetProperties(
    dismissOnBackPress = true,
    dismissOnTouchOutside = true,
)

/** Opens a learning session over the current tab; closing it returns the learner to where they were. */
class StudySessions(
    val review: (ReviewSource) -> Unit,
    val wordRush: () -> Unit,
    val listen: () -> Unit,
    val talk: () -> Unit,
    val addWords: () -> Unit,
    /** Pauses listening mode, before a tab speaks a word itself. */
    val quiet: () -> Unit,
)

/**
 * Hosts every session (review, Word Rush, listening, partner, add words) above the tabs, so any tab can
 * start one, and answers the requests that arrive from notifications. [owner] keeps the ViewModels of the
 * sessions, shared with the tabs that show their state.
 */
@Composable
fun rememberStudySessions(owner: ViewModelStoreOwner, onOpenSubscription: () -> Unit): StudySessions {
    val progressViewModel = koinViewModel<StudyProgressViewModel>(viewModelStoreOwner = owner)
    val reviewViewModel = koinViewModel<ReviewViewModel>(viewModelStoreOwner = owner)
    val wordRushViewModel = koinViewModel<WordRushViewModel>(viewModelStoreOwner = owner)
    val listeningViewModel = koinViewModel<ListeningViewModel>(viewModelStoreOwner = owner)
    val conversationViewModel = koinViewModel<ConversationViewModel>(viewModelStoreOwner = owner)
    val celebrationViewModel = koinViewModel<CelebrationViewModel>(viewModelStoreOwner = owner)
    val navigator = koinInject<NotificationNavigator>()
    val overlayHost = LocalOverlayHost.current
    val currentOnOpenSubscription by rememberUpdatedState(onOpenSubscription)
    var isReviewing by remember { mutableStateOf(false) }
    // From a review closing until its milestone, if any, was shown
    var isSettling by remember { mutableStateOf(false) }

    // Single entry point for all review flows.
    val openReviewScreen: (ReviewSource) -> Unit = { source ->
        // Reviews speak words too: don't talk over them.
        listeningViewModel.pauseForOtherAudio()
        reviewViewModel.startSession(source)
        celebrationViewModel.onReviewOpened()
        overlayHost.showFullScreen(
            tag = "review-${source::class.simpleName}",
            // ReviewScreen paints its background edge to edge and applies the system-bar insets itself.
            properties = FullScreenProperties(
                dismissOnBackPress = false,
                isStatusBarsPaddingEnabled = false,
                isNavigationBarsPaddingEnabled = false,
                container = FullScreenContainer.Background,
                growsFromTouch = true,
            ),
        ) { navigator ->
            var wentWell by remember { mutableStateOf(false) }
            DisposableEffect(Unit) {
                isReviewing = true
                onDispose {
                    isReviewing = false
                    isSettling = true
                    celebrationViewModel.onReviewClosed(wentWell)
                }
            }
            OnEvents(reviewViewModel.effects) { effect ->
                when (effect) {
                    is ReviewEffect.SessionComplete -> {
                        wentWell = effect.wentWell
                        progressViewModel.refreshStats()
                        navigator.dismiss()
                    }
                }
            }
            ReviewScreen(
                viewModel = reviewViewModel,
                onDismiss = { reviewViewModel.abandonSession(); navigator.dismiss() },
            )
        }
    }

    val showListeningPlayer: () -> Unit = {
        overlayHost.showFullScreen(
            tag = "listening",
            properties = FullScreenProperties(
                dismissOnBackPress = false,
                isNavigationBarsPaddingEnabled = true,
                container = FullScreenContainer.Background,
            ),
        ) { navigator ->
            ListeningScreen(
                viewModel = listeningViewModel,
                onDismiss = {
                    // Playing: collapse into the mini player and keep going. Otherwise: stop.
                    if (!listeningViewModel.currentState.isPlaying) listeningViewModel.abandon()
                    navigator.dismiss()
                },
            )
        }
    }
    val openListening: () -> Unit = {
        listeningViewModel.open()
        showListeningPlayer()
    }
    val openConversation: () -> Unit = {
        // The partner talks and the mic listens: nothing else may play meanwhile.
        listeningViewModel.pauseForOtherAudio()
        conversationViewModel.open()
        overlayHost.showFullScreen(
            tag = "conversation",
            properties = FullScreenProperties(
                dismissOnBackPress = false,
                isNavigationBarsPaddingEnabled = true,
                container = FullScreenContainer.Background,
            ),
        ) { navigator ->
            ConversationScreen(viewModel = conversationViewModel, onDismiss = navigator::dismiss)
        }
    }

    val openWordRush: () -> Unit = {
        wordRushViewModel.startGame()
        overlayHost.showFullScreen(
            tag = "word-rush",
            properties = FullScreenProperties(
                dismissOnBackPress = false,
                isNavigationBarsPaddingEnabled = true,
                container = FullScreenContainer.Background,
            ),
        ) { navigator ->
            // No `by` — stateHolder is passed directly to WordRushGameScreen,
            // which uses derivedStateOf internally. This overlay composable
            // itself does not recompose on every 50 ms timer tick.
            val gameStateHolder = wordRushViewModel.state()
            OnEvents(wordRushViewModel.effects) { effect ->
                when (effect) {
                    WordRushEffect.GameComplete -> {
                        progressViewModel.refreshStats()
                    }
                }
            }
            WordRushGameScreen(
                stateHolder = gameStateHolder,
                onSelectAnswer = wordRushViewModel::selectAnswer,
                onUsePowerUp = wordRushViewModel::usePowerUp,
                onPlayAgain = wordRushViewModel::startGame,
                onPause = wordRushViewModel::pause,
                onResume = wordRushViewModel::resume,
                onSwitchTimer = wordRushViewModel::switchTimer,
                onReviewMissed = { wordIds ->
                    wordRushViewModel.dismiss()
                    navigator.dismiss()
                    openReviewScreen(ReviewSource.ByWords(wordIds))
                },
                onDismiss = {
                    wordRushViewModel.dismiss()
                    navigator.dismiss()
                },
            )
        }
    }

    val openImportSheet: (String) -> Unit = { term ->
        overlayHost.showSizeToFitBottomSheet(
            tag = "import",
            properties = LockedSheetProperties,
        ) { sheetNav ->
            AddWordsSheet(
                onClose = { sheetNav.dismiss() },
                initialTerm = term,
                onWordsAdded = progressViewModel::refreshStats,
                onStartReview = {
                    sheetNav.dismiss()
                    openReviewScreen(ReviewSource.DueCards)
                },
                onOpenSubscription = {
                    sheetNav.dismiss()
                    currentOnOpenSubscription()
                },
            )
        }
    }

    // Reminders and links: start the review, unless one is already running
    // (restarting it would drop the user's place and orphan the session's analytics)
    OnEvents(navigator.reviewRequests) { source ->
        if (reviewViewModel.currentState.review !is ReviewState.Active) openReviewScreen(source)
    }
    // Media notification, lock screen and mini player taps: back to the live session.
    OnEvents(navigator.listeningRequests) {
        if (isVoiceSupported && !listeningViewModel.isPlayerVisible) {
            listeningViewModel.reveal()
            showListeningPlayer()
        }
    }
    OnEvents(navigator.addWordsRequests) { term -> openImportSheet(term) }
    SharedListRequests(navigator, onWordsAdded = progressViewModel::refreshStats)
    OnEvents(navigator.recapRequests) { celebrationViewModel.openRecapFromPush() }

    CelebrationMoments(celebrationViewModel, onSettled = { isSettling = false })
    var isDayDoneOpen by remember { mutableStateOf(false) }
    var finishedStreak by remember { mutableStateOf<Int?>(null) }
    DayDoneMoment(
        progressViewModel,
        canShow = !isReviewing && !isSettling,
        onOpenSubscription = onOpenSubscription,
        onMoveOn = celebrationViewModel::dropRatingWin,
        onOpenChange = { isOpen, streak ->
            isDayDoneOpen = isOpen
            finishedStreak = streak
        },
    )

    // Last of all, when nothing else is on screen any more
    val requestRating = rememberStoreRatingRequest()
    LaunchedEffect(isReviewing, isSettling, isDayDoneOpen) {
        if (isReviewing || isSettling || isDayDoneOpen) return@LaunchedEffect
        delay(RATING_DELAY_MS)
        if (celebrationViewModel.takeRatingWin(finishedStreak)) requestRating()
        finishedStreak = null
    }

    return remember(owner) {
        StudySessions(
            review = openReviewScreen,
            wordRush = openWordRush,
            listen = openListening,
            talk = openConversation,
            addWords = { openImportSheet("") },
            quiet = listeningViewModel::pauseForOtherAudio,
        )
    }
}

/** Shows a word list opened from a link over the current tab. */
@Composable
private fun SharedListRequests(navigator: NotificationNavigator, onWordsAdded: () -> Unit) {
    val overlayHost = LocalOverlayHost.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    OnEvents(navigator.sharedListRequests) { token ->
        overlayHost.showSizeToFitBottomSheet(tag = "shared-list", properties = DismissableSheetProperties) { nav ->
            ScopedViewModelStore {
                SharedListSheet(
                    token = token,
                    onAdded = { added ->
                        nav.dismiss()
                        onWordsAdded()
                        scope.launch { snackbarHostState.showSuccess(addedMessage(added)) }
                    },
                    onClose = nav::dismiss,
                )
            }
        }
    }
}

private suspend fun addedMessage(added: Int): String = when (added) {
    0 -> getString(Res.string.shared_list_nothing_new)
    1 -> getString(Res.string.word_added_title)
    else -> getString(Res.string.words_added_title, added)
}

/** Celebrates a finished day once. The last card finishes it, so this waits for the review to close. */
@Composable
private fun DayDoneMoment(
    progressViewModel: StudyProgressViewModel,
    canShow: Boolean,
    onOpenSubscription: () -> Unit,
    onMoveOn: () -> Unit,
    onOpenChange: (isOpen: Boolean, streak: Int?) -> Unit,
) {
    val currentOnOpenSubscription by rememberUpdatedState(onOpenSubscription)
    val currentOnOpenChange by rememberUpdatedState(onOpenChange)
    val overlayHost = LocalOverlayHost.current
    var isDue by remember { mutableStateOf(false) }
    OnEvents(progressViewModel.effects) { effect ->
        when (effect) {
            StudyProgressEffect.DayDone -> isDue = true
        }
    }
    LaunchedEffect(isDue, canShow) {
        if (!isDue || !canShow) return@LaunchedEffect
        isDue = false
        overlayHost.showSizeToFitBottomSheet(tag = "day-done", properties = DismissableSheetProperties) { nav ->
            val sheetState by progressViewModel.state()
            val reminder by koinViewModel<ReminderViewModel>().state()
            DisposableEffect(Unit) {
                currentOnOpenChange(true, null)
                onDispose { currentOnOpenChange(false, progressViewModel.currentState.streak) }
            }
            val stats = (sheetState.progress as? UiState.Loaded)?.value
            DayDoneContent(
                plan = sheetState.plan,
                streak = sheetState.streak,
                coveredDays = sheetState.coveredDays,
                knownWords = stats?.countFor(LearningStage.KNOWN) ?: 0,
                reward = sheetState.credits?.studyReward,
                onClose = { nav.dismiss() },
                onSeePremium = {
                    onMoveOn()
                    nav.dismiss()
                    currentOnOpenSubscription()
                }.takeIf { sheetState.offerPremium },
                onPickReminderTime = {
                    onMoveOn()
                    nav.dismiss()
                    overlayHost.showNotificationSettingsSheet()
                }.takeIf { reminder.hour == null && getPlatformName() != "Web" },
            )
        }
    }
}

/** Lets the last sheet leave the screen, and a following one arrive. */
private const val RATING_DELAY_MS = 1_200L

/** WasmJs has no on-device speech, so listening and the conversation partner are mobile-only. */
internal val isVoiceSupported = getPlatformName() != "Web"
