---
name: navigation-overlays
description: Handle navigation, dialogs, and bottom sheets using Lexicon's type-safe routes, OverlayHost pattern, and NavHost conventions
argument-hint: "<navigation-or-dialog-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Navigation & Overlays

Use this skill when adding navigation destinations, dialogs, or bottom sheets.

## Navigation

### Type-Safe Routes

```kotlin
@Serializable
object FeatureDestination  // no params

@Serializable
data class DetailDestination(val itemId: String)  // with params
```

### Tabs

The bottom bar (`presentation/ui/AppShell.kt`, enum `TabItem`) has four tabs, routed by two kinds of destinations:

| Tab | Route | Defined in |
|---|---|---|
| Today (start destination) | `TabDestination.Today` | `presentation/model/Tab.kt` |
| Practice | `TabDestination.Practice` | `presentation/model/Tab.kt` |
| Words | `TabDestination.Words` | `presentation/model/Tab.kt` |
| You | `YouRoute` | `:feature:insights` (`feature/insights/navigation/YouRoute.kt`) |

`SettingsRoute` (also in `Tab.kt`), `ProfileRoute` (Account) and `SubscriptionRoute` are pushed on top of a tab, not tabs; the bar keeps the tab they were opened from highlighted.

`Today` and `YouRoute` keep their old names through `@SerialName`: a back stack saved before an update must still restore. Never change those, and do the same when renaming a route.

### Registering a Screen

Add to the `NavHost` block in `presentation/ui/NavigationGraph.kt` (or the feature's subgraph):

```kotlin
composable<FeatureDestination> {
    FeatureScreen(
        onNavigateBack = { navController.navigateUp() },
        onNavigateTo = { dest -> navController.navigate(dest) }
    )
}
```

### Feature Subgraphs

Feature modules export a typed `NavGraphBuilder` extension that `NavigationGraph.kt` calls. Existing ones: `profileGraph` (`:feature:profile`), `subscriptionGraph` (`:feature:subscription`), `youGraph` (`:feature:insights`). Leaderboard and support are sheets, opened with `OverlayHost.showLeaderboard()` / `OverlayHost.showSupport()`. Today, Practice and Words screens are still `composable<…>` entries in `:presentation`.

```kotlin
// feature/profile/.../navigation/ProfileRoute.kt
@Serializable
data object ProfileRoute

fun NavGraphBuilder.profileGraph(
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onOpenSubscription: () -> Unit,
) {
    composable<ProfileRoute> { /* ProfileScreen(...) */ }
}

// presentation/ui/NavigationGraph.kt
NavHost(navController = navController, startDestination = TabDestination.Today, ...) {
    profileGraph(snackbarHostState = snackbarHostState, onNavigateBack = { navController.navigateUp() }, onOpenSubscription = { ... })
    subscriptionGraph(snackbarHostState = snackbarHostState, onNavigateBack = { navController.navigateUp() })
    youGraph(onShowLeaderboard = { overlayHost.showLeaderboard() }, ...)
    composable<TabDestination.Today> { TodayScreen(...) }
    composable<TabDestination.Practice> { PracticeScreen(...) }
    composable<TabDestination.Words> { WordManagerScreen(...) }
    composable<SettingsRoute> { SettingsScreen(...) }
}
```

### Navigation Files (`presentation/src/commonMain/kotlin/presentation/ui/`)

| File | Responsibility |
|---|---|
| `LexiconApp.kt` | App root: `AppUiState` transitions (Auth, Onboarding, FirstSession, VocabularyPreview, Ready); defines `LocalSnackbarHostState` |
| `AppShell.kt` | Scaffold, bottom nav, snackbar host |
| `NavigationGraph.kt` | Top-level NavHost, calls feature subgraphs; `selectTab` / `navigateToTab` helpers |
| `GlobalEffectHandler.kt` | `HandleVocabularyEffects` — global snackbars for import / review effects |

### Rules

- Pass navigation callbacks as lambdas — **never pass `NavController` to screens**
- Switch tabs with `navController.selectTab(destination, isSelected)` (reselect pops to the tab root; otherwise `navigateToTab`, which uses `popUpTo(graph.findStartDestination().id) { saveState = true }`, `launchSingleTop = true`, `restoreState = true`)

## Sheets & Prompts

**Every prompt is a bottom sheet.** No dialogs: `AlertDialog` / `BasicAlertDialog` imports are banned by detekt
(`ForbiddenImport`), and `showDialog` / `LexiconDialogContent` were removed. Build content from the sheet kit in
`design-system/src/commonMain/kotlin/components/sheet/` (see the `design-system` skill for the component list).

### Confirm / destructive prompt

```kotlin
overlayHost.showSizeToFitBottomSheet(tag = "delete-tag") { nav ->
    ConfirmSheetContent(
        icon = Icons.Default.DeleteOutline,
        title = stringResource(Res.string.delete_tag),
        message = stringResource(Res.string.delete_tag_message, name),
        confirmText = stringResource(Res.string.delete),
        onConfirm = { nav.dismiss(); viewModel.deleteTag(id) },
        dismissText = stringResource(Res.string.cancel),
        onDismiss = { nav.dismiss() },
        tone = ConfirmTone.Danger,          // Brand for non-destructive
        onClose = { nav.dismiss() },        // standalone sheet -> show X
    )
}
```

`ConfirmDialog(...)` (same parameters) is the only centered-dialog escape hatch — use it only where a sheet
is already open underneath and a nested sheet would stack (e.g. discard-changes inside a locked flow).

### Single page (form / picker)

```kotlin
overlayHost.showSizeToFitBottomSheet(tag = "rename-tag") { nav ->
    SheetPage(
        title = stringResource(Res.string.rename_tag),
        onClose = { nav.dismiss() },
        footer = {
            SheetFooterRow(
                secondary = { SheetTonalButton(text = cancel, onClick = { nav.dismiss() }, modifier = it) },
                primary = { PrimaryButton(text = save, onClick = ..., enabled = canSave, modifier = it) },
            )
        },
    ) {
        SheetField(label = ..., value = name, onValueChange = { name = it })
    }
}
```

Single-choice pickers (theme, daily goal, language) **apply on tap and dismiss** — no Save footer.

### Multi-page flows — `BottomSheetPages`

Sub-steps (pickers, edit, confirm) are **pages in the same sheet**, never a second stacked sheet.
Never call `showSizeToFitBottomSheet` from inside sheet content.

```kotlin
private sealed interface DetailPage {
    data object Detail : DetailPage
    data object Edit : DetailPage
    data object ConfirmDelete : DetailPage
}

overlayHost.showSizeToFitBottomSheet(tag = "word-detail") { sheetNav ->
    val pages = rememberBottomSheetPageNavigator<DetailPage>(DetailPage.Detail)
    BottomSheetPages(navigator = pages, onClose = { sheetNav.dismiss() }, label = "wordDetailPages") { page ->
        when (page) {
            DetailPage.Detail -> WordDetailSheetContent(onEdit = { pages.navigateTo(DetailPage.Edit) }, ...)
            DetailPage.Edit -> EditWordContent(onDismiss = { pages.navigateBack() }, ...)
            DetailPage.ConfirmDelete -> DeleteConfirmationContent(onDismiss = { pages.navigateBack() }, ...)
        }
    }
}
```

- The pager draws the toolbar (back when stack > 1, close when `onClose` is passed) — pages inside it leave
  `SheetPage(onBack, onClose)` **null**. Standalone sheets pass `onClose`.
- System back pops a page before dismissing the sheet. A page that needs custom back (e.g. discard prompt)
  composes its own `expects.BackHandler` — it outranks the pager's handler.
- Flows holding unsaved input use locked `BottomSheetProperties` (no drag-to-dismiss); everything else keeps the handle.
  `LockedSheetProperties` is `internal` to `:presentation` (`presentation/src/commonMain/kotlin/presentation/ui/screens/StudySessions.kt`): reuse it there;
  in a `:feature:*` module build the same value: `BottomSheetProperties(dismissOnTouchOutside = false,
  dismissOnBackPress = false, isNavigationBarsPaddingEnabled = true, sheetGesturesEnabled = false, showDragHandle = false)`.

### Fullscreen sheets

```kotlin
overlayHost.showFullscreenBottomSheet(tag = "detail", properties = LockedSheetProperties) { nav ->
    DetailSheetContent(onDismiss = { nav.dismiss() })
}
```

## Snackbar

```kotlin
// In :presentation: LocalSnackbarHostState.current. In :feature:* modules: the SnackbarHostState parameter.
snackbarHostState.showSnackbar("Done!")   // neutral
snackbarHostState.showSuccess("Saved")    // success tone
snackbarHostState.showError("Couldn't save")  // error tone + dismiss action
```

`showSuccess` / `showError` are in `design-system/.../components/snackbar/LexiconSnackbar.kt` (they pass a `LexiconSnackbarVisuals` with a `SnackbarTone`).

## Animations

Existing utilities in `design-system/src/commonMain/kotlin/components/animation/StaggeredFadeSlide.kt`:
- `Modifier.staggeredFadeSlide(index, baseDelayMs = 55)` — staggered list entrance
- `rememberPulseScale(stopAfterMs = 0)` — pulsing CTA effect
- `rememberAnimatedCounter(target, durationMillis = 700)` — number counting
- Screen transitions (300 ms fade in / fade out) already configured on the NavHost

## Bottom Sheet Visual Style

- Rounded top corners `Theme.shapes.large`; `SheetPage` owns content padding, title hierarchy and sticky footer
- Scrim: black at 32% opacity
- Footer: `PrimaryButton` (pill, full width) alone, or `SheetFooterRow` (tonal/destructive secondary + primary)
- Never hand-roll sheet headers, footers, list rows or text fields — use the kit

## Search Bar Pattern

For screens with search/filter:
```kotlin
// Pill-shaped search bar — prominent at top, collapses on scroll
OutlinedTextField(
    shape = RoundedCornerShape(Theme.shapes.pill),  // fully rounded
    colors = OutlinedTextFieldDefaults.colors(
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    ),
    modifier = Modifier.fillMaxWidth().height(48.dp),
)
```

## Filter Chips

Horizontal scrolling row for filter categories:
```kotlin
LazyRow(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    contentPadding = PaddingValues(horizontal = Theme.spacing.md),
) {
    items(filters) { filter ->
        FilterChip(
            selected = filter.isSelected,
            onClick = { onFilterToggle(filter) },
            label = { Text(filter.name) },
            shape = RoundedCornerShape(Theme.shapes.pill),  // pill-shaped chips
        )
    }
}
```

## Checklist

1. Routes defined as `@Serializable` data classes/objects
2. Screen registered in the NavHost in `presentation/ui/NavigationGraph.kt` (or the feature's `NavGraphBuilder` extension)
3. Navigation via callback lambdas — no `NavController` in screens
4. Prompts are sheets via `OverlayHost` built from `components.sheet` — no dialogs, no raw `ModalBottomSheet`
5. Sub-steps are `BottomSheetPages` pages, never nested sheets
6. Each overlay has a unique `tag` string
