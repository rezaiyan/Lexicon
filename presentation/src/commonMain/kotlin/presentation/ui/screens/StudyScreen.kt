package presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import components.ErrorScreen
import components.SectionHeader
import components.Skeleton
import components.scaffold.ActionIconConfig
import components.scaffold.LexiconColumn
import components.sheet.SheetBadge
import components.sheet.SheetGroup
import components.sheet.SheetOptionRow
import components.sheet.SheetPage
import components.sheet.SheetSwitchRow
import core.common.UiState
import core.getPlatformName
import domain.focus.model.LearningFocus
import domain.tag.model.Tag
import domain.word.model.ProgressTier
import domain.word.model.LearningStage
import domain.word.model.ReviewSource
import events.OnEvents
import feature.study.ReviewEffect
import feature.study.ReviewState
import feature.study.ReviewViewModel
import feature.study.StudyProgressEffect
import feature.study.StudyProgressViewModel
import feature.study.conversation.ConversationViewModel
import feature.study.listening.ListeningViewModel
import feature.study.ui.conversation.ConversationCard
import feature.study.ui.conversation.ConversationScreen
import feature.study.ui.focus.FocusIntroCard
import feature.study.ui.focus.FocusLanguageIcon
import feature.study.ui.focus.FocusNudgeCard
import feature.study.ui.focus.LanguageSwitcherSheetContent
import feature.study.ui.listening.ListeningCard
import feature.study.ui.listening.ListeningScreen
import feature.study.ui.review.ReviewScreen
import feature.study.ui.study.CollapsedStatsBar
import feature.study.ui.study.DayDoneContent
import feature.study.ui.study.LearningStagesSection
import feature.study.ui.study.StatsSection
import feature.study.ui.study.TagsSection
import feature.study.ui.study.TodaySection
import feature.study.ui.wordrush.WordRushCard
import feature.study.ui.wordrush.WordRushGameScreen
import feature.study.wordrush.WordRushEffect
import feature.study.wordrush.WordRushViewModel
import feature.support.SupportBadgeViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.filter_tag
import lexicon.resources.generated.resources.focus_all_languages
import lexicon.resources.generated.resources.focus_current
import lexicon.resources.generated.resources.import_words
import lexicon.resources.generated.resources.no_connection
import lexicon.resources.generated.resources.offline_changes_will_sync
import lexicon.resources.generated.resources.pace_subtitle
import lexicon.resources.generated.resources.pace_title
import lexicon.resources.generated.resources.retry
import lexicon.resources.generated.resources.review_all_in_stage
import lexicon.resources.generated.resources.settings
import lexicon.resources.generated.resources.skip_tag_selector_label
import lexicon.resources.generated.resources.study_error_title
import lexicon.resources.generated.resources.study_load_failed
import lexicon.resources.generated.resources.study_loading
import lexicon.resources.generated.resources.study_practice
import lexicon.resources.generated.resources.word_count_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import overlay.LocalOverlayHost
import overlay.bottomsheet.BottomSheetProperties
import overlay.bottomsheet.showSizeToFitBottomSheet
import overlay.fullscreen.FullScreenContainer
import overlay.fullscreen.FullScreenProperties
import overlay.fullscreen.showFullScreen
import presentation.navigation.NotificationNavigator
import presentation.ui.components.DailyGoalContent
import presentation.ui.components.imports.AddWordsSheet
import theme.Theme

/** Non-dismissable sheet configuration reused for import flows (Study and Words). */
internal val LockedSheetProperties = BottomSheetProperties(
    dismissOnTouchOutside = false,
    dismissOnBackPress = false,
    isNavigationBarsPaddingEnabled = true,
    sheetGesturesEnabled = false,
    showDragHandle = false,
)

private val DismissableSheetProperties = BottomSheetProperties(
    dismissOnBackPress = true,
    dismissOnTouchOutside = true,
)

private val NetworkErrorHints = listOf("timeout", "connect", "network", "internet")

@Composable
fun StudyScreen(
    onNavigateToSettings: () -> Unit,
    onOpenSubscription: () -> Unit,
) {
    val progressViewModel = koinViewModel<StudyProgressViewModel>()
    val reviewViewModel = koinViewModel<ReviewViewModel>()
    val wordRushViewModel = koinViewModel<WordRushViewModel>()
    val listeningViewModel = koinViewModel<ListeningViewModel>()
    val conversationViewModel = koinViewModel<ConversationViewModel>()
    val supportBadgeViewModel = koinViewModel<SupportBadgeViewModel>()
    val supportUnread by supportBadgeViewModel.state()
    val overlayHost = LocalOverlayHost.current

    val progressState by progressViewModel.state()
    val uiState = progressState.progress
    val skipTagSelector = progressState.skipTagSelector

    // WasmJs has no on-device TTS engine, so listening mode is mobile-only.
    val isListeningSupported = remember { getPlatformName() != "Web" }

    val scrollState = rememberScrollState()
    var statsSectionBottom by remember { mutableIntStateOf(0) }
    val isStatsSectionScrolledAway by remember {
        derivedStateOf { statsSectionBottom > 0 && scrollState.value > statsSectionBottom }
    }

    val loadedProgress = (uiState as? UiState.Loaded)?.value

    // Single entry point for all review flows.
    val openReviewScreen: (ReviewSource) -> Unit = { source ->
        // Reviews speak words too: don't talk over them.
        listeningViewModel.pauseForOtherAudio()
        reviewViewModel.startSession(source)
        overlayHost.showFullScreen(
            tag = "review-${source::class.simpleName}",
            // ReviewScreen paints its background edge to edge and applies the system-bar insets itself.
            properties = FullScreenProperties(
                dismissOnBackPress = false,
                isStatusBarsPaddingEnabled = false,
                isNavigationBarsPaddingEnabled = false,
                container = FullScreenContainer.Background,
            ),
        ) { navigator ->
            OnEvents(reviewViewModel.effects) { effect ->
                when (effect) {
                    ReviewEffect.SessionComplete -> {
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

    val studyLauncher = koinInject<NotificationNavigator>()
    // Review requests from reminders and other tabs: start the review, unless one is already running
    // (restarting it would drop the user's place and orphan the session's analytics)
    OnEvents(studyLauncher.reviewRequests) { source ->
        if (reviewViewModel.currentState.review !is ReviewState.Active) {
            openReviewScreen(source)
        }
    }

    /**
     * Opens the review directly, or — when [tags] narrow it further and the user hasn't opted
     * out — asks first whether to review everything or a single tag.
     */
    val reviewWithOptionalTagChoice: (ReviewChoice) -> Unit = { choice ->
        if (choice.tags.isEmpty() || skipTagSelector) {
            openReviewScreen(choice.allSource)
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
                        openReviewScreen(choice.allSource)
                    },
                    onTagSelected = { tag ->
                        nav.dismiss()
                        openReviewScreen(choice.tagSource(tag))
                    },
                    onClose = { nav.dismiss() },
                )
            }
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
    // Media notification, lock screen and mini player taps: back to the live session.
    OnEvents(studyLauncher.listeningRequests) {
        if (isListeningSupported && !listeningViewModel.isPlayerVisible) {
            listeningViewModel.reveal()
            showListeningPlayer()
        }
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
            ),
        ) { navigator ->
            // No `by` — stateHolder is passed directly to WordRushGameScreen,
            // which uses derivedStateOf internally. This overlay composable
            // itself does not recompose on every 50 ms timer tick.
            val gameStateHolder = wordRushViewModel.state()
            OnEvents(wordRushViewModel.effects) { effect ->
                when (effect) {
                    WordRushEffect.GameComplete -> {
                        // A round of Word Rush is today's "use them" step.
                        progressViewModel.markUsed()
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
                onDismiss = {
                    wordRushViewModel.dismiss()
                    navigator.dismiss()
                },
            )
        }
    }

    OnEvents(studyLauncher.wordRushRequests) { openWordRush() }

    val openImportSheet: () -> Unit = {
        overlayHost.showSizeToFitBottomSheet(
            tag = "import",
            properties = LockedSheetProperties,
        ) { sheetNav ->
            AddWordsSheet(
                onClose = { sheetNav.dismiss() },
                onWordsAdded = progressViewModel::refreshStats,
                onStartReview = {
                    sheetNav.dismiss()
                    openReviewScreen(ReviewSource.DueCards)
                },
                onOpenSubscription = {
                    sheetNav.dismiss()
                    onOpenSubscription()
                },
            )
        }
    }

    // "Start your word list" tap: open the add-words sheet
    OnEvents(studyLauncher.addWordsRequests) { openImportSheet() }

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

    OnEvents(progressViewModel.effects) { effect ->
        when (effect) {
            StudyProgressEffect.DayDone -> overlayHost.showSizeToFitBottomSheet(
                tag = "day-done",
                properties = DismissableSheetProperties,
            ) { nav ->
                val sheetState by progressViewModel.state()
                val stats = (sheetState.progress as? UiState.Loaded)?.value?.progressStats
                DayDoneContent(
                    plan = sheetState.plan,
                    streak = sheetState.streak,
                    knownWords = stats?.countFor(LearningStage.KNOWN) ?: 0,
                    onClose = { nav.dismiss() },
                )
            }
        }
    }

    LexiconColumn(
        title = null,
        scrollState = scrollState,
        collapsedContent = {
            CollapsedStatsBar(
                visible = isStatsSectionScrolledAway && loadedProgress != null,
                stats = loadedProgress?.progressStats ?: return@LexiconColumn,
                evaluation = loadedProgress.progressEvaluation,
            )
        },
        actionIcon1 = ActionIconConfig(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(Res.string.import_words),
            onClick = openImportSheet,
            size = Theme.dimensions.iconSize,
        ),
        actionIcon2 = ActionIconConfig(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(Res.string.settings),
            onClick = onNavigateToSettings,
            size = Theme.dimensions.iconSize,
            showBadge = supportUnread.onSettings,
        ),
        actionIcon3 = if (progressState.showFocusSwitcher) {
            ActionIconConfig(
                icon = FocusLanguageIcon,
                contentDescription = stringResource(
                    Res.string.focus_current,
                    when (val focus = progressState.focus) {
                        is LearningFocus.Single -> focus.language.nativeName
                        LearningFocus.All -> stringResource(Res.string.focus_all_languages)
                    },
                ),
                onClick = openFocusSwitcher,
                tint = if (progressState.focus is LearningFocus.Single) MaterialTheme.colorScheme.primary else null,
                size = Theme.dimensions.iconSize,
            )
        } else {
            null
        },
        scrollable = true,
    ) {
        Column(Modifier.padding(bottom = Theme.spacing.sectionGap)) {
            when (uiState) {
                is UiState.Loading -> Skeleton(
                    label = stringResource(Res.string.study_loading),
                    blocks = StudySkeleton,
                )

                is UiState.Error -> {
                    val isNetworkError = NetworkErrorHints.any { uiState.message.contains(it, ignoreCase = true) }
                    ErrorScreen(
                        message = when {
                            isNetworkError -> stringResource(Res.string.offline_changes_will_sync)
                            uiState.message.isNotEmpty() -> uiState.message
                            else -> stringResource(Res.string.study_load_failed)
                        },
                        title = stringResource(
                            if (isNetworkError) Res.string.no_connection else Res.string.study_error_title
                        ),
                        icon = if (isNetworkError) Icons.Rounded.WifiOff else null,
                        retryLabel = stringResource(Res.string.retry),
                        onRetry = progressViewModel::refreshStats,
                    )
                }

                is UiState.Loaded -> {
                    val stats = uiState.value.progressStats
                    val evaluation = uiState.value.progressEvaluation
                    val hasWords = evaluation.tier != ProgressTier.EMPTY

                    if (progressState.showFocusSwitcher && progressState.showIntro) {
                        FocusIntroCard(
                            languageCount = progressState.languages.size,
                            onGotIt = progressViewModel::acknowledgeIntro,
                            modifier = Modifier.padding(bottom = Theme.spacing.sm),
                        )
                    }

                    val heroModifier = Modifier.onGloballyPositioned { coordinates ->
                        statsSectionBottom = (coordinates.positionInParent().y + coordinates.size.height).toInt()
                    }
                    val path = progressState.path
                    if (hasWords && path != null) {
                        TodaySection(
                            path = path,
                            streak = progressState.streak,
                            onStudy = openReviewScreen,
                            onUse = openWordRush,
                            onSkipUse = progressViewModel::markUsed,
                            onChangePace = openPaceSheet,
                            modifier = heroModifier,
                        )
                    } else {
                        StatsSection(
                            modifier = heroModifier,
                            evaluation = evaluation,
                            dueCards = stats.dueCards,
                            onImportWords = openImportSheet,
                            onStartReview = { openReviewScreen(ReviewSource.DueCards) },
                        )
                    }

                    progressState.nudge?.let { nudge ->
                        FocusNudgeCard(
                            summary = nudge,
                            onSwitch = { progressViewModel.selectFocus(LearningFocus.Single(nudge.language)) },
                            onDismiss = progressViewModel::dismissNudge,
                            modifier = Modifier.padding(top = Theme.spacing.sm),
                        )
                    }

                    // A brand-new library has nothing to practise or sort into stages; the hero's
                    // import button is the only useful action, so keep the screen focused on it.
                    if (hasWords) {
                        PracticeSection(
                            wordRushViewModel = wordRushViewModel,
                            listeningViewModel = listeningViewModel.takeIf { isListeningSupported },
                            onPlayWordRush = openWordRush,
                            onListen = openListening,
                            onConverse = openConversation.takeIf { isListeningSupported },
                        )

                        LearningStagesSection(
                            stats = stats,
                            onStageLongClick = { stage, _ -> openReviewScreen(ReviewSource.ByStage(stage)) },
                            onStageClick = { stage, stageName ->
                                reviewWithOptionalTagChoice(
                                    ReviewChoice(
                                        title = { stageName },
                                        allLabel = { stringResource(Res.string.review_all_in_stage, stageName) },
                                        allCount = stats.countFor(stage),
                                        tags = progressState.stageTagsMap[stage].orEmpty(),
                                        allSource = ReviewSource.ByStage(stage),
                                        tagSource = { tag -> ReviewSource.ByStageAndTag(stage, tag.id) },
                                    )
                                )
                            },
                        )

                        TagsSection(
                            tags = progressState.tags,
                            onTagClick = { tag -> openReviewScreen(ReviewSource.ByTag(tag.id)) },
                        )
                    }
                }
            }
        }
    }
}

/** The Today card, two practice tiles' height, the stage list. */
private val StudySkeleton = listOf(220.dp, 120.dp, 240.dp)

/** What a tap on "Start Review" or a stage card can review: everything, or one of [tags]. */
private class ReviewChoice(
    val title: @Composable () -> String,
    val allLabel: @Composable () -> String,
    val allCount: Int,
    val tags: List<Tag>,
    val allSource: ReviewSource,
    val tagSource: (Tag) -> ReviewSource,
)

/** Word Rush and Listening side by side, then the conversation partner. Null modes are unavailable here. */
@Composable
private fun PracticeSection(
    wordRushViewModel: WordRushViewModel,
    listeningViewModel: ListeningViewModel?,
    onPlayWordRush: () -> Unit,
    onListen: () -> Unit,
    /** Null where on-device speech is unavailable (web). */
    onConverse: (() -> Unit)?,
) {
    val wordRushStateHolder = wordRushViewModel.state()
    val wordRushBestStreak by remember { derivedStateOf { wordRushStateHolder.value.bestStreak } }
    val wordRushHasEnoughWords by remember { derivedStateOf { wordRushStateHolder.value.hasEnoughWords } }

    Column(
        modifier = Modifier.padding(top = Theme.spacing.sectionGap),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sectionHeaderGap),
    ) {
        SectionHeader(title = stringResource(Res.string.study_practice))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.listGap),
        ) {
            WordRushCard(
                bestStreak = wordRushBestStreak,
                hasEnoughWords = wordRushHasEnoughWords,
                onPlay = onPlayWordRush,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            if (listeningViewModel != null) {
                val listeningStateHolder = listeningViewModel.state()
                val listeningHasWords by remember { derivedStateOf { listeningStateHolder.value.hasWords } }
                ListeningCard(
                    hasWords = listeningHasWords,
                    onListen = onListen,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        if (onConverse != null) ConversationCard(onClick = onConverse, modifier = Modifier.fillMaxWidth())
    }
}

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
