---
name: design-system
description: Use and extend Lexicon's design system — theme tokens, reusable components, brand colors, and rules for when components belong in design-system vs presentation
argument-hint: "<component-description>"
user-invocable: true
allowed-tools: ["Read", "Write", "Edit", "Glob", "Grep"]
---

# Lexicon Design System

Use this skill when creating UI components or working with theming.

## Design System First

Before creating any UI component, **always check the design-system module first** (`design-system/src/commonMain/kotlin/`):
- Search existing components in `components/` — reuse before creating new ones
- Search existing theme tokens in `theme/AppTokens.kt` (spacing, dimensions, shapes, elevation, motion, opacity, breakpoints, gradients) and `theme/AppColors.kt` (semantic colors) — never invent new spacing/color/shape values. `theme/AppTheme.kt` holds the color schemes and the `Theme` accessor object.

## Theme Access

Always use the `Theme` object — never hardcode values. Colors from the M3 scheme come from `MaterialTheme.colorScheme`, text styles from `MaterialTheme.typography`.

```kotlin
val spacing = Theme.spacing       // none(0) xxxs(2dp) xxs(4dp) xs(8dp) sm(12dp) md(16dp) lg(24dp) xl(32dp) xxl(40dp) xxxl(48dp)
                                  // aliases: screenGutter(md) sectionGap(xl) sectionHeaderGap(sm) cardPadding(md) heroPadding(lg)
                                  //          listGap(xs) inlineGap(sm) textGap(xxs) buttonPaddingVertical(sm) buttonPaddingHorizontal(lg)
val dimensions = Theme.dimensions // iconSizeSmall(16dp) iconSizeMedium(20dp) iconSize(24dp) iconSizeLarge(28dp) iconSizeXLarge(32dp)
                                  // iconSizeHuge(48dp) touchTarget(48dp) touchTargetSmall(40dp) buttonHeight(56dp) hairlineThickness(0.5dp) ...
val shapes = Theme.shapes         // extraSmall(4dp) small(8dp) medium(12dp) large(16dp) extraLarge(24dp) wordCard(28dp) pill(100dp)
val elevation = Theme.elevation   // none(0dp) low(1dp) medium(2dp) high(4dp) extraHigh(6dp) overlay(8dp) modal(12dp)
val motion = Theme.motion         // durationXShort(100) durationShort(150) durationShort2(200) durationMedium(300) durationMedium2(400)
                                  // durationLong(500) durationXLong(800) durationXXLong(1200) + easingStandard/Decelerate/Accelerate/Linear/Emphasized
                                  // springs settle() press(); `reduced` = the device asks for less motion
val opacity = Theme.opacity       // hover(0.08) focus/pressed(0.12) dragged(0.16) disabled(0.38) hint(0.60) muted(0.80) dimming(0.32) overlay(0.50)
val colors = Theme.colors         // AppSemanticColors: success/warning (+ on*/container variants), stageNew/Learning/Strong/Known
val word = Theme.word             // the serif (Literata): hero(42) title(28) row(18) example(18), only for words being learned and their examples
val breakpoints = Theme.breakpoints // compact(0) medium(600dp) expanded(840dp) large(1200dp)
val gradients = Theme.gradients   // premiumHero, primaryWash, surfaceFade
```

## Brand Colors

Light / dark, from `LightColorScheme` / `DarkColorScheme` in `theme/AppTheme.kt`. Screens read `MaterialTheme.colorScheme`, never `AppColors.primary`.

- Primary: `#6A45E0` / `#A78BFA` (purple): the one main action and what is selected
- Secondary: green, for right answers and done
- Tertiary: orange, **the streak only**
- Surfaces: page `background`, card `surface`, sheet `surfaceContainerLow`
- Text colours must keep 4.5:1 on all three surfaces; `ThemeContrastTest` checks both themes. For a brand colour used as text, call `.legible()`.

## Word stages

A word has four stages for the learner: New, Learning, Strong, Known (`LearningStage` in domain, `WordStage` in `components/WordStage.kt`, same order). Show one with `StageBadge` or `StageMeter`; never print a level number or another stage name.

## Icons and logo

`Icons.Rounded.*` everywhere; only unselected tabs are `Icons.Outlined`. The logo is `LexiconLogo(size)`, the H split by a wave from the app icon (`scripts/make-logo.py` makes the icon files).

## Catalogue

Debug builds: Settings → Design catalogue shows every token and component in both themes. Add new shared components to `catalogue/DesignCatalogue.kt`.

## Visual Style Philosophy

### Content-First

The UI chrome stays calm and neutral — user content (words, progress, achievements) is the visual focus:
- Accent colors used **sparingly** — primary color appears almost exclusively on the single primary CTA per screen
- Background and surface colors do the heavy lifting; color is reserved for meaning
- Let imagery, data, and user content carry the visual richness — not the interface frame

### Whitespace as Design Element

Whitespace is a first-class design element, not empty filler. Every content block needs breathing room:
- `Theme.spacing.sectionGap` (32dp) between content sections
- `Theme.spacing.cardPadding` (16dp) within cards; `Theme.spacing.listGap` (8dp) between related items
- Screen horizontal margins: `Theme.spacing.screenGutter` (16dp) on phone, `Theme.spacing.lg` (24dp) on tablet
- Between heading and its content: `Theme.spacing.sectionHeaderGap` (12dp)
- Generous spacing reduces cognitive load — users scan content quickly without fatigue

### Surface Hierarchy

Layer surfaces with distinct background/elevation to communicate depth:

| Layer | Background | Elevation | Usage |
|-------|-----------|-----------|-------|
| **Base** | `colorScheme.background` | none | Page background |
| **Surface** | `colorScheme.surface` | `Theme.elevation.low` (1dp) | Cards, content areas |
| **Raised** | `colorScheme.surface` | `Theme.elevation.high` (4dp) | Bottom sheets, floating search |
| **Overlay** | `colorScheme.surface` | `Theme.elevation.modal` (12dp) | Modals, dialogs |
| **Scrim** | Black at `Theme.opacity.dimming` (32%) | — | Behind modals/sheets |

Shadows are **soft and subtle** — never harsh or dramatic. Cards at rest use very subtle shadows (1dp). Shadows deepen on interaction (press/focus) to provide feedback.

### Card Design

Cards are the primary content container — the signature building block:

```kotlin
Card(
    shape = RoundedCornerShape(Theme.shapes.medium),     // 12dp — friendly, consistent
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = Theme.elevation.low),
    modifier = Modifier.padding(horizontal = Theme.spacing.md),
) {
    Column(modifier = Modifier.padding(Theme.spacing.md)) {   // 16dp internal padding
        // content
    }
}
```

Rules:
- Internal padding: `Theme.spacing.md` (16dp)
- Border radius: `Theme.shapes.medium` (12dp) — all cards use the same radius
- Shadow: `Theme.elevation.low` (1dp) at rest — subtle, not dramatic
- Space between cards in lists: `Theme.spacing.md` (16dp) to `Theme.spacing.lg` (24dp)
- Images inside cards: clip with same 12dp radius, `ContentScale.Crop`
- Pressed state: slight scale reduction (0.96-0.98x) via `graphicsLayer` for tactile feedback

### Button Hierarchy

| Type | Style | When |
|------|-------|------|
| **Primary** | `PrimaryButton` (filled pill, optional icon, badge, loading) | Single most important action per screen |
| **Secondary** | Outlined, pill shape, `onSurface` border | Alternative actions |
| **Tertiary** | Filled tonal, pill shape | Less prominent actions |
| **Text** | Underlined or plain text, no background | Inline links, minor actions |

Rules:
- **Only ONE primary (filled) CTA per screen** — color scarcity directs attention
- Minimum touch target: `Theme.dimensions.touchTarget` (48dp)
- Pill shape (`Theme.shapes.pill`) for all buttons — visually distinct from content cards
- Padding: `Theme.spacing.buttonPaddingVertical` (12dp) / `Theme.spacing.buttonPaddingHorizontal` (24dp); height `Theme.dimensions.buttonHeight` (56dp)
- Pressed state: darken + scale(0.97f) via `graphicsLayer`

### Typography Usage

Use hierarchy through weight and color, not excessive size jumps. Styles are `MaterialTheme.typography.*` (there is no `Theme.typography`):

| Role | Style | Weight | Color | Max per screen |
|------|-------|--------|-------|---------------|
| **Page title** | `headlineLarge`/`headlineMedium` | Bold/ExtraBold | `onSurface` | 1 |
| **Section header** | `titleLarge`/`titleMedium` | Bold | `onSurface` | 2-3 |
| **Card title** | `titleSmall`/`bodyLarge` | SemiBold/Medium | `onSurface` | Per card |
| **Body text** | `bodyLarge` (16sp) / `bodyMedium` (14sp) | Normal | `onSurface` | — |
| **Secondary text** | `bodySmall`/`labelMedium` | Normal | `onSurfaceVariant` | — |
| **Caption** | `labelSmall` (11sp) | Normal | `onSurfaceVariant` | — |

Rule: Maximum 3 distinct font sizes per visible screen section. Create hierarchy through **weight** and **color** before reaching for size changes.

### Dividers

- Hairline: `Theme.dimensions.hairlineThickness` (0.5dp) (or `dividerThickness`, 1dp), `outlineVariant` color
- Space above and below: `Theme.spacing.lg` (24dp) — dividers are visual breaths, not just lines
- Never stack heavy visual elements — dividers are subtle separators between content sections

### Image Treatment

- Clip all images: `Modifier.clip(RoundedCornerShape(Theme.shapes.medium))` (12dp)
- Use `ContentScale.Crop` for card/listing images
- Preferred aspect ratios: 3:2 (cards), 16:9 (hero/cover)
- Loading state: shimmer placeholder animation (see motion skill)

### Loading & Empty States

- Shimmer placeholders match the shape of the content they replace (cards, text lines)
- Empty states: centered icon + title + subtitle — never bare text
- Loading spinners: centered with optional message, no jarring layout shifts
- Skeleton screens preferred over spinners for content-heavy screens

## Available Components

- `PrimaryButton(text, onClick, isLoading?, icon?, badge?)` — the one main button
- `Skeleton(label, blocks)` / `ListSkeleton(label)` — loading placeholder for a page or list
- `StageBadge(level, stage)` / `StageMeter(level, stage)` — where a word stands
- `rememberHaptics()` — `Haptic.Soft/Light/Medium/Success/Reject`
- `LoadingScreen(modifier, message?)` — centered spinner, for waits that need a message (`components/StatusScreen.kt`)
- `ErrorScreen(message, title?, icon?, retryLabel?, onRetry?)` — full error with retry
- `EmptyScreen(title, subtitle?, icon?, actionLabel?, onAction?)` — empty state
- `Pill(text, color)` / `CounterPill(text, color?)` — badges (`components/Pill.kt`)
- `GradientProgressBar(progress, gradientColors)` — progress (`components/AnimatedProgressBar.kt`)
- `SectionHeader(title)` — section dividers

### Sheet kit — `components/sheet/` (all sheets & prompts)

| Need | Component |
|---|---|
| Page scaffold (toolbar, eyebrow/title/subtitle, scroll, sticky footer) | `SheetPage` |
| Confirm / destructive prompt | `ConfirmSheetContent` (+ `ConfirmTone.Brand/Danger`); `ConfirmDialog` only over an open sheet |
| Footer buttons | `PrimaryButton`, `SheetTonalButton`, `SheetTextButton`, `SheetDestructiveIconButton`, `SheetFooterRow` |
| Grouped rows container | `SheetGroup` |
| Rows | `SheetOptionRow` (nav/action), `SheetRadioRow`, `SheetCheckboxRow`, `SheetSwitchRow`, `SheetInfoRow` (read-only) |
| Leading icon / selectable card | `IconTile`, `SelectableCard` |
| Inputs | `SheetField` (label above, `readOnly`, `supportingText`, `isError`), `SheetSearchField` |
| Misc | `SheetSectionLabel`, `SheetBadge`, `StepProgressBar`, `WordFormSheetPage` (word/translation/description form) |

Previews: `design-system/src/androidMain/kotlin/components/sheet/SheetGalleryPreview.kt`.

## When to Add to design-system

Add to `design-system/src/commonMain/kotlin/components/` when:
- Component is **reusable across 2+ screens**
- Takes content/data via parameters with no domain knowledge
- References `Theme.*` tokens but never imports from `domain/` or `data/`
- Examples: buttons, cards, inputs, badges, progress indicators, status screens

## When to Keep in presentation

Keep in the screen's package under `presentation/` when:
- Component is tightly coupled to a specific ViewModel or domain model
- Composable calls `koinViewModel` or accesses `OverlayHost`
- One-off layout only used in a single screen

## Platform

- Window insets: `Modifier.safeContentPadding()`, `.navigationBarsPadding()`
- Platform fonts: `platformFontFamily()` — already handled by theme
- Touch targets: minimum 48dp (`Theme.dimensions.touchTarget`)

## Checklist

1. Checked existing components before creating new ones
2. All values from `Theme.*` — no hardcoded dp/colors/durations
3. Shared components in `design-system/` — not duplicated in presentation
4. No `domain/` or `data/` imports in design-system components
