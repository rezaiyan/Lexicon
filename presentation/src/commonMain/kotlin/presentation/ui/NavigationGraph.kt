package presentation.ui

import analytics.IAnalyticsTracker
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import catalogue.DesignCatalogue
import components.snackbar.showSuccess
import core.isDebugMode
import domain.word.model.ReviewSource
import events.OnEvents
import feature.insights.navigation.InsightsRoute
import feature.insights.navigation.insightsGraph
import feature.leaderboard.navigation.showLeaderboard
import feature.profile.navigation.profileGraph
import feature.subscription.navigation.SubscriptionRoute
import feature.subscription.navigation.subscriptionGraph
import feature.support.navigation.showSupport
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.insights_coach_reminder_on
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import overlay.LocalOverlayHost
import presentation.model.DesignCatalogueRoute
import presentation.model.SettingsRoute
import presentation.model.TabDestination
import presentation.navigation.NotificationDestination
import presentation.navigation.NotificationNavigator
import presentation.ui.components.settings.ServerStatusNotice
import presentation.ui.components.settings.showNotificationSettingsSheet
import presentation.ui.screens.SettingsScreen
import presentation.ui.screens.StudyScreen
import presentation.ui.screens.settings.WordManagerScreen
import theme.Theme

@Composable
internal fun NavigationGraph(
    modifier: Modifier,
    navController: NavHostController,
) {
    val motion = Theme.motion
    val snackbarHostState = LocalSnackbarHostState.current
    val overlayHost = LocalOverlayHost.current
    val analyticsTracker = koinInject<IAnalyticsTracker>()
    val scope = rememberCoroutineScope()
    val reminderOnMessage = stringResource(Res.string.insights_coach_reminder_on)

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val screenName = destination.route
                ?.substringAfterLast('.')
                ?.substringBefore('/')
                ?: "unknown"
            analyticsTracker.logScreenView(screenName)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    // Taps on actionable notifications (a failed renewal, due cards, an insight...) open the screen they're about
    val notificationNavigator = koinInject<NotificationNavigator>()
    OnEvents(notificationNavigator.destinations) { destination ->
        when (destination) {
            NotificationDestination.Subscription -> navController.navigate(SubscriptionRoute) {
                launchSingleTop = true
            }
            NotificationDestination.Study -> navController.navigateToTab(TabDestination.Study)
            NotificationDestination.Insights -> navController.navigateToTab(InsightsRoute)
            NotificationDestination.Words -> navController.navigateToTab(TabDestination.Words)
            NotificationDestination.Support -> overlayHost.showSupport()
        }
    }

    NavHost(
        navController = navController,
        startDestination = TabDestination.Study,
        modifier = modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(motion.durationMedium)) },
        exitTransition = { fadeOut(animationSpec = tween(motion.durationMedium)) },
        popEnterTransition = { fadeIn(animationSpec = tween(motion.durationMedium)) },
        popExitTransition = { fadeOut(animationSpec = tween(motion.durationMedium)) }
    ) {
        // Feature-owned subgraphs
        profileGraph(
            snackbarHostState = snackbarHostState,
            onOpenSubscription = { navController.navigate(SubscriptionRoute) },
            onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
            connectionNotice = { ServerStatusNotice() },
        )

        subscriptionGraph(
            snackbarHostState = snackbarHostState,
            onNavigateBack = { navController.navigateUp() },
        )

        insightsGraph(
            onShowLeaderboard = { overlayHost.showLeaderboard() },
            onStartReview = notificationNavigator::openReview,
            onStartWordRush = notificationNavigator::openWordRush,
            onNavigateToNotificationSettings = { overlayHost.showNotificationSettingsSheet() },
            onReminderEnabled = { scope.launch { snackbarHostState.showSuccess(reminderOnMessage) } },
        )

        // Presentation-owned routes (screens still in :presentation)
        composable<TabDestination.Study> {
            StudyScreen(
                onNavigateToSettings = { navController.navigate(SettingsRoute) },
                onOpenSubscription = { navController.navigate(SubscriptionRoute) { launchSingleTop = true } },
            )
        }

        composable<TabDestination.Words> {
            WordManagerScreen(
                onStartReview = { notificationNavigator.openReview(ReviewSource.DueCards) },
                onOpenSubscription = { navController.navigate(SubscriptionRoute) { launchSingleTop = true } },
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onNavigateBack = { navController.navigateUp() },
                onOpenCatalogue = { navController.navigate(DesignCatalogueRoute) },
            )
        }

        if (isDebugMode()) {
            composable<DesignCatalogueRoute> {
                DesignCatalogue(onNavigateBack = { navController.navigateUp() })
            }
        }
    }
}

/** Reselecting the active tab pops back to its root; otherwise switches tabs preserving their stacks. */
internal fun NavHostController.selectTab(destination: Any, isSelected: Boolean) {
    if (isSelected) {
        popBackStack(destination, inclusive = false)
    } else {
        navigateToTab(destination)
    }
}

internal fun NavHostController.navigateToTab(destination: Any) {
    navigate(destination) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
