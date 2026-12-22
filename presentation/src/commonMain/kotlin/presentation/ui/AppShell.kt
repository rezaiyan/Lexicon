package presentation.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import components.snackbar.LexiconSnackbarHost
import domain.credits.usecase.RefreshCreditsUseCase
import domain.notifications.usecase.SendPendingNotificationOpensUseCase
import domain.settings.usecase.SyncDeviceTimezoneUseCase
import domain.subscription.usecase.RefreshFeatureAccessUseCase
import domain.support.usecase.SyncSupportRepliesUseCase
import domain.word.usecase.RefreshWordsUseCase
import feature.insights.navigation.YouRoute
import feature.study.listening.ListeningMiniPlayerViewModel
import feature.study.ui.listening.ListeningMiniPlayer
import feature.support.SupportBadgeViewModel
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.study_practice
import lexicon.resources.generated.resources.today_title
import lexicon.resources.generated.resources.words_tab
import lexicon.resources.generated.resources.you_tab
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import presentation.model.TabDestination
import presentation.navigation.NotificationNavigator
import presentation.ui.screens.isVoiceSupported
import theme.Theme

@Composable
internal fun AppContent(
    navController: NavHostController,
) {
    val snackbarHostState = LocalSnackbarHostState.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val layoutType = currentNavigationSuiteType()

    // Pick up grants, expirations and purchases made elsewhere when the app comes back to the
    // foreground. Throttled in the data layer, so frequent resumes don't hit the network.
    // Same for the AI credit balance: a renewal reset or a purchase on another device changes it.
    // And the device timezone (the user may have travelled), so pushes arrive at local hours.
    // And support replies, so the unread dots show without opening the chat.
    // And words changed elsewhere (another device, an AI client), so the lists are current.
    // And notification taps that didn't reach the server, so those pushes don't count as ignored.
    val refreshFeatureAccess = koinInject<RefreshFeatureAccessUseCase>()
    val refreshCredits = koinInject<RefreshCreditsUseCase>()
    val syncDeviceTimezone = koinInject<SyncDeviceTimezoneUseCase>()
    val syncSupportReplies = koinInject<SyncSupportRepliesUseCase>()
    val refreshWords = koinInject<RefreshWordsUseCase>()
    val sendPendingNotificationOpens = koinInject<SendPendingNotificationOpensUseCase>()
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(
        refreshFeatureAccess, refreshCredits, syncDeviceTimezone, syncSupportReplies, refreshWords,
        sendPendingNotificationOpens,
    ) {
        scope.launch { refreshFeatureAccess() }
        scope.launch { refreshCredits() }
        scope.launch { syncDeviceTimezone() }
        scope.launch { syncSupportReplies(Unit) }
        scope.launch { refreshWords(Unit) }
        scope.launch { sendPendingNotificationOpens(Unit) }
        onPauseOrDispose { }
    }

    val selectedColor = MaterialTheme.colorScheme.primary
    val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val indicatorColor = selectedColor.copy(alpha = Theme.opacity.focus)
    val itemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = selectedColor,
            selectedTextColor = selectedColor,
            indicatorColor = indicatorColor,
            unselectedIconColor = unselectedColor,
            unselectedTextColor = unselectedColor,
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = selectedColor,
            selectedTextColor = selectedColor,
            indicatorColor = indicatorColor,
            unselectedIconColor = unselectedColor,
            unselectedTextColor = unselectedColor,
        ),
    )

    // Settings, Account and Subscription are pushed on top of a tab: keep the tab they were opened from.
    var activeTab by rememberSaveable { mutableStateOf(TabItem.Today) }
    LaunchedEffect(currentDestination) {
        TabItem.entries.firstOrNull { currentDestination?.hasRoute(it.destination::class) == true }
            ?.let { activeTab = it }
    }
    // A support reply waits behind You → Settings; the dot leads there.
    val supportUnread by koinViewModel<SupportBadgeViewModel>().state()

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surface,
            navigationRailContainerColor = MaterialTheme.colorScheme.surface,
        ),
        navigationSuiteItems = {
            TabItem.entries.forEach { tab ->
                val isSelected = tab == activeTab
                item(
                    selected = isSelected,
                    onClick = { navController.selectTab(tab.destination, isSelected) },
                    icon = { TabIcon(tab.outlined, tab.filled, isSelected) },
                    label = { TabLabel(stringResource(tab.label), isSelected) },
                    badge = if (tab == TabItem.You && supportUnread.onSettings) {
                        { Badge() }
                    } else {
                        null
                    },
                    colors = itemColors,
                )
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = if (layoutType != NavigationSuiteType.NavigationBar) {
                WindowInsets.navigationBars
            } else {
                WindowInsets(0)
            },
            // A collapsed listening session keeps playing here, above the bottom bar.
            bottomBar = { if (isVoiceSupported) ListeningMiniPlayerBar() },
            snackbarHost = {
                LexiconSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (layoutType != NavigationSuiteType.NavigationBar) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    },
                )
            }
        ) { innerPadding ->
            NavigationGraph(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
                navController = navController,
            )
        }
    }
}

/** The four tabs, in order. */
private enum class TabItem(
    val destination: Any,
    val label: StringResource,
    val outlined: ImageVector,
    val filled: ImageVector,
) {
    Today(TabDestination.Today, Res.string.today_title, Icons.Outlined.Today, Icons.Rounded.Today),
    Practice(
        TabDestination.Practice,
        Res.string.study_practice,
        Icons.Outlined.SportsEsports,
        Icons.Rounded.SportsEsports,
    ),
    Words(
        TabDestination.Words,
        Res.string.words_tab,
        Icons.AutoMirrored.Outlined.List,
        Icons.AutoMirrored.Rounded.List,
    ),
    You(YouRoute, Res.string.you_tab, Icons.Outlined.Person, Icons.Rounded.Person),
}

@Composable
private fun ListeningMiniPlayerBar() {
    val navigator = koinInject<NotificationNavigator>()
    ListeningMiniPlayer(
        viewModel = koinViewModel<ListeningMiniPlayerViewModel>(),
        onOpen = navigator::openListening,
    )
}

@Composable
private fun TabIcon(outlined: ImageVector, filled: ImageVector, selected: Boolean) {
    // Label already names the tab
    Icon(
        imageVector = if (selected) filled else outlined,
        contentDescription = null,
        modifier = Modifier.size(Theme.dimensions.iconSize),
    )
}

@Composable
private fun TabLabel(text: String, selected: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
}
