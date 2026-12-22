package catalogue

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import components.AccentIconBadge
import components.CounterPill
import components.EmptyScreen
import components.ErrorScreen
import components.GradientProgressBar
import components.GroupedRow
import components.GroupedSection
import components.LabeledSwitch
import components.LexiconLogo
import components.ListSkeleton
import components.Pill
import components.PrimaryButton
import components.SectionHeader
import components.StageBadge
import components.WordStage
import components.haptics.Haptic
import components.haptics.rememberHaptics
import components.scaffold.LexiconColumn
import components.sheet.LevelBars
import components.sheet.RadioDot
import components.sheet.SheetDestructiveIconButton
import components.sheet.SheetTextButton
import components.sheet.SheetTonalButton
import components.sheet.StepProgressBar
import theme.LexiconTheme
import theme.Theme

/**
 * Every token and shared component on one page, in either theme. Opened from Settings in debug
 * builds only, so its texts stay in English.
 */
@Composable
fun DesignCatalogue(onNavigateBack: () -> Unit) {
    val appIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var dark by remember { mutableStateOf(appIsDark) }
    LexiconTheme(darkTheme = dark) {
        LexiconColumn(
            title = "Design catalogue",
            showNavigationIcon = true,
            navigationIconContentDescription = "Back",
            onNavigationClick = onNavigateBack,
        ) {
            Column(
                modifier = Modifier.padding(vertical = Theme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.sectionGap),
            ) {
                LabeledSwitch(title = "Dark theme", checked = dark, onCheckedChange = { dark = it })
                ColourSection()
                TypeSection()
                ShapeSection()
                MotionSection()
                HapticSection()
                StageSection()
                ButtonSection()
                SmallPartsSection()
                StateSection()
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        SectionHeader(title = title)
        content()
    }
}

@Composable
private fun ColourSection() = Section("Colour") {
    val scheme = MaterialTheme.colorScheme
    val colors = Theme.colors
    Swatches(
        Triple("Page", scheme.background, scheme.onBackground),
        Triple("Card", scheme.surface, scheme.onSurface),
        Triple("Sheet", scheme.surfaceContainerLow, scheme.onSurface),
        Triple("Container high", scheme.surfaceContainerHigh, scheme.onSurfaceVariant),
        Triple("Primary", scheme.primary, scheme.onPrimary),
        Triple("Primary container", scheme.primaryContainer, scheme.onPrimaryContainer),
        Triple("Secondary", scheme.secondary, scheme.onSecondary),
        Triple("Tertiary (streak)", scheme.tertiary, scheme.onTertiary),
        Triple("Error", scheme.error, scheme.onError),
        Triple("Error container", scheme.errorContainer, scheme.onErrorContainer),
        Triple("Success", colors.success, colors.onSuccess),
        Triple("Success container", colors.successContainer, colors.onSuccessContainer),
        Triple("Warning", colors.warning, colors.onWarning),
        Triple("Warning container", colors.warningContainer, colors.onWarningContainer),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(vararg swatches: Triple<String, Color, Color>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        swatches.forEach { (name, container, content) ->
            val shape = RoundedCornerShape(Theme.shapes.medium)
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                modifier = Modifier
                    .background(container, shape)
                    .border(Theme.dimensions.borderWidth, MaterialTheme.colorScheme.outlineVariant, shape)
                    .padding(Theme.spacing.sm),
            )
        }
    }
}

@Composable
private fun TypeSection() = Section("Type") {
    val type = MaterialTheme.typography
    val word = Theme.word
    TypeSample("word.hero", word.hero)
    TypeSample("word.title", word.title)
    TypeSample("word.row", word.row)
    TypeSample("word.example", word.example)
    TypeSample("headlineMedium", type.headlineMedium)
    TypeSample("titleLarge", type.titleLarge)
    TypeSample("titleMedium", type.titleMedium)
    TypeSample("bodyLarge", type.bodyLarge)
    TypeSample("bodyMedium", type.bodyMedium)
    TypeSample("labelLarge", type.labelLarge)
    TypeSample("labelMedium", type.labelMedium)
}

@Composable
private fun TypeSample(name: String, style: TextStyle) {
    Column {
        Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("die Straße, łódź 0123", style = style, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShapeSection() = Section("Shape and spacing") {
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        ShapeSample("small", shapes.small)
        ShapeSample("medium", shapes.medium)
        ShapeSample("large", shapes.large)
        ShapeSample("extraLarge", shapes.extraLarge)
        ShapeSample("wordCard", shapes.wordCard)
    }
    listOf("xs" to spacing.xs, "sm" to spacing.sm, "md" to spacing.md, "lg" to spacing.lg, "xl" to spacing.xl)
        .forEach { (name, size) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            ) {
                Box(Modifier.size(width = size, height = 8.dp).background(MaterialTheme.colorScheme.primary))
                Text("$name ${size.value.toInt()}", style = MaterialTheme.typography.labelMedium)
            }
        }
}

@Composable
private fun ShapeSample(name: String, radius: Dp) {
    Surface(shape = RoundedCornerShape(radius), color = MaterialTheme.colorScheme.primaryContainer) {
        Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(Theme.spacing.lg))
    }
}

@Composable
private fun MotionSection() = Section("Motion") {
    var away by remember { mutableStateOf(false) }
    val settle by animateDpAsState(if (away) 200.dp else 0.dp, Theme.motion.settle())
    val press by animateDpAsState(if (away) 200.dp else 0.dp, Theme.motion.press())
    Text(
        text = if (Theme.motion.reduced) "Reduced motion is on: both jump" else "Top: settle. Bottom: press.",
        style = MaterialTheme.typography.bodyMedium,
    )
    listOf(settle, press).forEach { x ->
        Box(
            Modifier
                .offset(x = x)
                .size(Theme.dimensions.iconSizeLarge)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(Theme.shapes.small)),
        )
    }
    SheetTonalButton(text = "Move", onClick = { away = !away })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HapticSection() = Section("Haptics") {
    val haptics = rememberHaptics()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Haptic.entries.forEach { haptic -> SheetTextButton(text = haptic.name, onClick = { haptics(haptic) }) }
    }
}

@Composable
private fun StageSection() = Section("Word stages") {
    listOf(
        0 to WordStage.New,
        2 to WordStage.Learning,
        4 to WordStage.Strong,
        6 to WordStage.Known,
    ).forEach { (level, stage) -> StageBadge(level, stage) }
}

@Composable
private fun ButtonSection() = Section("Buttons") {
    PrimaryButton(text = "Start review", onClick = {}, badge = "12", icon = Icons.Rounded.PlayArrow)
    PrimaryButton(text = "Loading", onClick = {}, isLoading = true)
    PrimaryButton(text = "Disabled", onClick = {}, enabled = false)
    SheetTonalButton(text = "Tonal", onClick = {}, icon = Icons.Rounded.Check)
    SheetTextButton(text = "Text", onClick = {})
    SheetDestructiveIconButton(icon = Icons.Rounded.Delete, contentDescription = "Delete", onClick = {})
}

@Composable
private fun SmallPartsSection() = Section("Small parts") {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        LexiconLogo(size = 64.dp)
        AccentIconBadge(icon = Icons.Rounded.School, accent = scheme.primary)
        Pill(text = "Pill", color = scheme.primary)
        CounterPill(text = "24")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        RadioDot(selected = false)
        RadioDot(selected = true)
        LevelBars(filled = 2, selected = true)
        StepProgressBar(current = 2, total = 4, modifier = Modifier.width(120.dp))
    }
    GradientProgressBar(progress = 0.6f, gradientColors = listOf(scheme.primary, Theme.colors.stageLearning))
    GroupedSection(title = "Grouped list") {
        GroupedRow(title = "Row", subtitle = "Subtitle", value = "Value", icon = Icons.Rounded.School, onClick = {})
        GroupedRow(title = "Last row", onClick = {}, showDivider = false)
    }
}

@Composable
private fun StateSection() = Section("Screen states") {
    val box = Modifier.fillMaxWidth()
    ListSkeleton(label = "Loading", modifier = box, rows = 3)
    EmptyScreen(
        title = "Nothing here yet",
        subtitle = "What to do about it",
        modifier = box,
        actionLabel = "Add",
        onAction = {},
    )
    ErrorScreen(message = "Couldn't load", modifier = box, retryLabel = "Try again", onRetry = {})
}
