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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import components.snackbar.LexiconSnackbarHost
import core.getPlatformName
import domain.credits.usecase.RefreshCreditsUseCase
import domain.settings.usecase.SyncDeviceTimezoneUseCase
import domain.subscription.usecase.RefreshFeatureAccessUseCase
import domain.support.usecase.SyncSupportRepliesUseCase
import domain.word.usecase.RefreshWordsUseCase
import feature.insights.navigation.InsightsRoute
import feature.profile.navigation.ProfileRoute
import feature.study.listening.ListeningMiniPlayerViewModel
import feature.study.ui.listening.ListeningMiniPlayer
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.insights_tab
import lexicon.resources.generated.resources.profile
import lexicon.resources.generated.resources.study
import lexicon.resources.generated.resources.words_tab
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import presentation.model.SettingsRoute
import presentation.model.TabDestination
import presentation.navigation.NotificationNavigator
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
    val refreshFeatureAccess = koinInject<RefreshFeatureAccessUseCase>()
    val refreshCredits = koinInject<RefreshCreditsUseCase>()
    val syncDeviceTimezone = koinInject<SyncDeviceTimezoneUseCase>()
    val syncSupportReplies = koinInject<SyncSupportRepliesUseCase>()
    val refreshWords = koinInject<RefreshWordsUseCase>()
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(refreshFeatureAccess, refreshCredits, syncDeviceTimezone, syncSupportReplies, refreshWords) {
        scope.launch { refreshFeatureAccess() }
        scope.launch { refreshCredits() }
        scope.launch { syncDeviceTimezone() }
        scope.launch { syncSupportReplies(Unit) }
        scope.launch { refreshWords(Unit) }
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

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surface,
            navigationRailContainerColor = MaterialTheme.colorScheme.surface,
        ),
        navigationSuiteItems = {
            // Settings is pushed on top of a tab; highlight the tab it was opened from
            val tabDestination = if (currentDestination?.hasRoute<SettingsRoute>() == true) {
                navController.previousBackStackEntry?.destination
            } else {
                currentDestination
            }
            val studySelected = tabDestination?.hasRoute<TabDestination.Study>() == true
            val insightsSelected = tabDestination?.hasRoute<InsightsRoute>() == true
            val wordsSelected = tabDestination?.hasRoute<TabDestination.Words>() == true
            val profileSelected = tabDestination?.hasRoute<ProfileRoute>() == true

            item(
                selected = studySelected,
                onClick = { navController.selectTab(TabDestination.Study, studySelected) },
                icon = { TabIcon(Icons.Outlined.School, Icons.Rounded.School, studySelected) },
                label = { TabLabel(stringResource(Res.string.study), studySelected) },
                colors = itemColors,
            )
            item(
                selected = wordsSelected,
                onClick = { navController.selectTab(TabDestination.Words, wordsSelected) },
                icon = { TabIcon(Icons.AutoMirrored.Outlined.List, Icons.AutoMirrored.Rounded.List, wordsSelected) },
                label = { TabLabel(stringResource(Res.string.words_tab), wordsSelected) },
                colors = itemColors,
            )
            item(
                selected = insightsSelected,
                onClick = { navController.selectTab(InsightsRoute, insightsSelected) },
                icon = { TabIcon(Icons.Outlined.BarChart, Icons.Rounded.BarChart, insightsSelected) },
                label = { TabLabel(stringResource(Res.string.insights_tab), insightsSelected) },
                colors = itemColors,
            )
            item(
                selected = profileSelected,
                onClick = { navController.selectTab(ProfileRoute, profileSelected) },
                icon = { TabIcon(Icons.Outlined.Person, Icons.Rounded.Person, profileSelected) },
                label = { TabLabel(stringResource(Res.string.profile), profileSelected) },
                colors = itemColors,
            )
        }
    ) {
        Scaffold(
            contentWindowInsets = if (layoutType != NavigationSuiteType.NavigationBar) {
                WindowInsets.navigationBars
            } else {
                WindowInsets(0)
            },
            // A collapsed listening session keeps playing here, above the bottom bar.
            bottomBar = { if (isListeningSupported) ListeningMiniPlayerBar() },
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

/** WasmJs has no on-device TTS engine, so listening mode (and its mini player) is mobile-only. */
private val isListeningSupported = getPlatformName() != "Web"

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
