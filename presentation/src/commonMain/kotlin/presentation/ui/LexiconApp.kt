package presentation.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import domain.auth.session.ISessionManager
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import events.OnEvents
import expects.LocalSystemBarsController
import expects.SetSystemBarsColor
import expects.SystemBarsController
import expects.SystemBarsState
import expects.isSystemInDarkTheme
import feature.auth.AuthPhase
import feature.auth.AuthViewModel
import feature.auth.ui.AuthExperienceScreen
import feature.onboarding.OnboardingViewModel
import feature.onboarding.VocabularyPreviewViewModel
import feature.onboarding.model.OnboardingEffect
import feature.onboarding.model.VocabularyPreviewEffect
import feature.onboarding.ui.OnboardingScreen
import feature.onboarding.ui.VocabularyPreviewScreen
import feature.words.VocabularyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.kodein.emoji.compose.EmojiService
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import overlay.OverlayHostContainer
import presentation.model.AppUiState
import presentation.model.TabDestination
import presentation.viewmodel.AppNavigationViewModel
import theme.LexiconTheme
import theme.Theme

val LocalSnackbarHostState = compositionLocalOf<SnackbarHostState> {
    error("No SnackbarHostState provided")
}

@Composable
fun LexiconApp() {
    val motion = Theme.motion
    val appNavigationViewModel = koinViewModel<AppNavigationViewModel>()
    val vocabularyViewModel = koinViewModel<VocabularyViewModel>()
    val authViewModel = koinViewModel<AuthViewModel>()
    val settingsRepository = koinInject<ISettingsRepository>()

    val appUiState by appNavigationViewModel.state()
    val authState by authViewModel.state()

    val systemInDarkTheme = isSystemInDarkTheme()
    val themeMode by settingsRepository.getThemeMode().collectAsState(ThemeMode.AUTO)
    val darkMode = when (themeMode) {
        ThemeMode.AUTO -> systemInDarkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    remember { EmojiService.initialize() }
    val isBottomNavLayout = currentNavigationSuiteType() == NavigationSuiteType.NavigationBar

    val sessionManager = koinInject<ISessionManager>()
    LaunchedEffect(Unit) {
        val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        sessionManager.initialize(scope)
    }

    // Handle logout: navigate to AuthGate when user becomes unauthenticated
    LaunchedEffect(authState.isAuthenticated, appUiState) {
        if (!authState.isAuthenticated && appUiState is AppUiState.Ready) {
            // Reset tab back stack to start destination so the next login lands on Study
            navController.navigate(TabDestination.Study) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
            appNavigationViewModel.onLogout()
        }
    }

    LexiconTheme(darkTheme = darkMode) {
        // Same colour as the bottom navigation bar container (AppShell), so the system bar continues it
        val defaultNavBarColor = if (appUiState is AppUiState.Ready && isBottomNavLayout) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.background
        }
        val controller = remember {
            SystemBarsController(
                SystemBarsState(
                    statusBarColor = defaultNavBarColor,
                    navigationBarColor = defaultNavBarColor,
                    darkIcons = !darkMode
                )
            )
        }
        val defaultStatusBarColor = MaterialTheme.colorScheme.background
        SideEffect {
            controller.defaultState = SystemBarsState(
                statusBarColor = defaultStatusBarColor,
                navigationBarColor = defaultNavBarColor,
                darkIcons = !darkMode
            )
        }

        val bars = controller.currentState
        SetSystemBarsColor(bars.statusBarColor, bars.navigationBarColor, bars.darkIcons)

        Surface(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalSystemBarsController provides controller,
            LocalSnackbarHostState provides snackbarHostState
        ) {
            HandleVocabularyEffects(
                vocabularyViewModel = vocabularyViewModel,
            )

            OverlayHostContainer {
                AnimatedContent(
                    targetState = appUiState,
                    modifier = Modifier.fillMaxSize(),
                    // Auth(Verifying) and Auth(LoginRequired) share the same content key so the
                    // composable — and its single LottieGradientBackground — stays alive across
                    // the phase transition without restarting the animation.
                    contentKey = { if (it is AppUiState.Auth) AppUiState.Auth::class else it },
                    transitionSpec = {
                        val initial = initialState
                        val target = targetState
                        val toPreview = target is AppUiState.VocabularyPreview && initial is AppUiState.Onboarding
                        val isLogout = initial is AppUiState.Ready && target is AppUiState.Auth
                        // Entering the app from sign-in or from the end of onboarding
                        val isAuthToReady = target is AppUiState.Ready && initial !is AppUiState.Ready
                        val slideForward = toPreview
                        when {
                            isLogout -> ContentTransform(
                                targetContentEnter = fadeIn(animationSpec = tween(motion.durationMedium2)),
                                initialContentExit = fadeOut(animationSpec = tween(motion.durationMedium))
                            )
                            isAuthToReady -> ContentTransform(
                                targetContentEnter = EnterTransition.None,
                                initialContentExit = fadeOut(animationSpec = tween(motion.durationMedium)),
                                targetContentZIndex = 1f
                            )
                            else -> ContentTransform(
                                targetContentEnter = slideInHorizontally(
                                    animationSpec = tween(motion.durationMedium2),
                                    initialOffsetX = { if (slideForward) it else -it }
                                ) + fadeIn(animationSpec = tween(motion.durationMedium2)),
                                initialContentExit = slideOutHorizontally(
                                    animationSpec = tween(motion.durationMedium2),
                                    targetOffsetX = { if (slideForward) -it else it }
                                ) + fadeOut(animationSpec = tween(motion.durationMedium2))
                            )
                        }
                    },
                    label = "onboarding_flow"
                ) { state ->
                when (state) {
                    is AppUiState.Auth -> {
                        val needsOnboardingCheck = state.needsOnboardingCheck

                        AuthExperienceScreen(
                            phase = state.phase,
                            onVerifySession = { onComplete ->
                                authViewModel.verifyAndRestoreSession(onComplete = onComplete)
                            },
                            onSessionVerified = {
                                appNavigationViewModel.onSessionVerified(authState.isAuthenticated)
                            },
                            onLoginWithGoogle = { idToken ->
                                authViewModel.loginWithGoogle(idToken)
                            },
                            onLoginWithApple = { idToken, fullName, appleUserId, authorizationCode ->
                                authViewModel.loginWithApple(idToken, fullName, appleUserId, authorizationCode)
                            },
                            isLoading = authState.isLoading,
                            error = authState.error,
                            onLoginWithPasskey = if (authState.passkeySignInAvailable) {
                                authViewModel::loginWithPasskey
                            } else {
                                null
                            },
                            effects = authViewModel.effects,
                        )

                        if (state.phase == AuthPhase.LoginRequired) {
                            LaunchedEffect(authState.isAuthenticated, authState.isLoading) {
                                if (authState.isAuthenticated && !authState.isLoading) {
                                    if (needsOnboardingCheck) {
                                        appNavigationViewModel.onAuthCompleteCheckingData()
                                    } else {
                                        appNavigationViewModel.onAuthComplete()
                                    }
                                }
                            }
                        }
                    }

                    is AppUiState.Onboarding -> {
                        val onboardingViewModel: OnboardingViewModel = koinViewModel()
                        val onboardingState by onboardingViewModel.state()

                        OnEvents(onboardingViewModel.effects) { effect ->
                            when (effect) {
                                is OnboardingEffect.NavigateToPreview ->
                                    appNavigationViewModel.onNavigateToVocabularyPreview(effect.words)
                                is OnboardingEffect.NavigateToMain ->
                                    appNavigationViewModel.onOnboardingFinished(words = emptyList())
                            }
                        }

                        OnboardingScreen(
                            state = onboardingState,
                            onTargetLanguageSelected = onboardingViewModel::selectTargetLanguage,
                            onNativeLanguageSelected = onboardingViewModel::selectNativeLanguage,
                            onLevelSelected = onboardingViewModel::selectLevel,
                            onDailyGoalSelected = onboardingViewModel::selectDailyGoal,
                            onNext = onboardingViewModel::next,
                            onBack = onboardingViewModel::back,
                            onRetry = onboardingViewModel::retry,
                            onSkip = onboardingViewModel::skip,
                        )
                    }

                    is AppUiState.VocabularyPreview -> {
                        val previewWords = state.words
                        val vocabularyPreviewViewModel: VocabularyPreviewViewModel =
                            koinViewModel { parametersOf(previewWords) }
                        val previewState by vocabularyPreviewViewModel.state()

                        OnEvents(vocabularyPreviewViewModel.effects) { effect ->
                            when (effect) {
                                is VocabularyPreviewEffect.AddWords ->
                                    appNavigationViewModel.onOnboardingFinished(effect.words)
                                is VocabularyPreviewEffect.StartEmpty ->
                                    appNavigationViewModel.onOnboardingFinished(words = emptyList())
                            }
                        }

                        VocabularyPreviewScreen(
                            state = previewState,
                            onAddWords = vocabularyPreviewViewModel::addWords,
                            onStartEmpty = vocabularyPreviewViewModel::startEmpty,
                        )
                    }

                    is AppUiState.Ready -> {
                        AppContent(navController = navController)
                    }
                }
                }
            }
        }
        }
    }
}
