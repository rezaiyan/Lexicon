package feature.study.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import components.BrandFilterChip
import components.BrandSegmentedRow
import components.PrimaryButton
import components.WordStage
import components.sheet.SheetSectionLabel
import domain.listening.model.ListeningOptions
import domain.listening.model.ListeningOrder
import domain.listening.model.ListeningSelection
import domain.listening.model.ListeningSettings
import domain.listening.model.ListeningSource
import feature.study.listening.ListeningState
import feature.study.ui.components.FoldedGroup
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.listening_all_summary
import lexicon.resources.generated.resources.listening_estimate
import lexicon.resources.generated.resources.listening_order_translation_first
import lexicon.resources.generated.resources.listening_order_word_first
import lexicon.resources.generated.resources.listening_pause_summary
import lexicon.resources.generated.resources.listening_setup_how_many
import lexicon.resources.generated.resources.listening_setup_intro
import lexicon.resources.generated.resources.listening_setup_playback
import lexicon.resources.generated.resources.listening_setup_words
import lexicon.resources.generated.resources.listening_shuffle
import lexicon.resources.generated.resources.listening_source_all
import lexicon.resources.generated.resources.listening_source_level
import lexicon.resources.generated.resources.listening_source_tag
import lexicon.resources.generated.resources.listening_source_today
import lexicon.resources.generated.resources.listening_start
import lexicon.resources.generated.resources.listening_times
import lexicon.resources.generated.resources.listening_today_summary
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L

/** The four kinds of source, one segment each; the specific level or tag is picked with chips below. */
private enum class SourceKind(val label: StringResource) {
    TODAY(Res.string.listening_source_today),
    ALL(Res.string.listening_source_all),
    LEVEL(Res.string.listening_source_level),
    TAG(Res.string.listening_source_tag),
}

private val ListeningSource.kind: SourceKind
    get() = when (this) {
        ListeningSource.Today -> SourceKind.TODAY
        ListeningSource.All -> SourceKind.ALL
        is ListeningSource.Level -> SourceKind.LEVEL
        is ListeningSource.Tag -> SourceKind.TAG
    }

/** Pre-session step: which words, how many, and how they are played. */
@Composable
internal fun SetupContent(state: ListeningState, actions: ListeningActions) {
    val selection = state.selection
    val available = state.options.count(selection.source)
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = Theme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
            Text(
                text = stringResource(Res.string.listening_setup_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            SetupSection(stringResource(Res.string.listening_setup_words)) {
                SourcePicker(state.options, selection.source, actions.onSourceSelected)
            }
            SetupSection(
                title = stringResource(Res.string.listening_setup_how_many),
                trailing = {
                    ShuffleToggle(checked = selection.shuffle, onCheckedChange = actions.onShuffleChanged)
                },
            ) {
                LimitPicker(selection, available, actions.onLimitSelected)
            }
            PlaybackSection(state.settings, state.speechRate, actions)
        }

        SetupFooter(state, actions)
    }
}

// ---------------------------------------------------------------------------
// Words
// ---------------------------------------------------------------------------

@Composable
private fun SourcePicker(
    options: ListeningOptions,
    source: ListeningSource,
    onSourceSelected: (ListeningSource) -> Unit,
) {
    val kinds = SourceKind.entries.filter { kind ->
        when (kind) {
            SourceKind.TODAY, SourceKind.ALL -> true
            SourceKind.LEVEL -> options.levels.isNotEmpty()
            SourceKind.TAG -> options.tags.isNotEmpty()
        }
    }
    BrandSegmentedRow(
        labels = kinds.map { stringResource(it.label) },
        selectedIndex = kinds.indexOf(source.kind),
        enabled = { index -> kinds[index] != SourceKind.TODAY || options.todayCount > 0 },
        onSelect = { index ->
            // Switching kind lands on its first option (levels lowest first, tags alphabetical).
            when (kinds[index]) {
                SourceKind.TODAY -> onSourceSelected(ListeningSource.Today)
                SourceKind.ALL -> onSourceSelected(ListeningSource.All)
                SourceKind.LEVEL -> if (source !is ListeningSource.Level) {
                    options.levels.firstOrNull()?.let { onSourceSelected(ListeningSource.Level(it.stage)) }
                }
                SourceKind.TAG -> if (source !is ListeningSource.Tag) {
                    options.tags.firstOrNull()?.let { onSourceSelected(ListeningSource.Tag(it.tagId)) }
                }
            }
        },
    )

    when (source) {
        ListeningSource.Today -> SourceHint(stringResource(Res.string.listening_today_summary, options.todayCount))
        ListeningSource.All -> SourceHint(stringResource(Res.string.listening_all_summary, options.allCount))
        is ListeningSource.Level -> ChipFlow {
            options.levels.forEach { level ->
                CountChip(
                    text = stringResource(WordStage.entries[level.stage.ordinal].label),
                    count = level.count,
                    selected = source.stage == level.stage,
                    onClick = { onSourceSelected(ListeningSource.Level(level.stage)) },
                )
            }
        }
        is ListeningSource.Tag -> ChipFlow {
            options.tags.forEach { tag ->
                CountChip(
                    text = tag.name,
                    count = tag.count,
                    selected = source.tagId == tag.tagId,
                    onClick = { onSourceSelected(ListeningSource.Tag(tag.tagId)) },
                )
            }
        }
    }
}

@Composable
private fun SourceHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Theme.spacing.xxs),
    )
}

// ---------------------------------------------------------------------------
// How many
// ---------------------------------------------------------------------------

/** Preset sizes below what is available, then "All" (the count is in the hint above); a cap that plays everything reads as All. */
@Composable
private fun LimitPicker(selection: ListeningSelection, available: Int, onLimitSelected: (Int) -> Unit) {
    val presets = ListeningSelection.LIMIT_OPTIONS.filter { it < available }
    val playsAll = selection.sessionSize(available) == available
    val labels = presets.map(Int::toString) + stringResource(Res.string.listening_source_all)
    BrandSegmentedRow(
        labels = labels,
        selectedIndex = if (playsAll) presets.size else presets.indexOf(selection.limit),
        onSelect = { index -> onLimitSelected(presets.getOrNull(index) ?: ListeningSelection.LIMIT_ALL) },
    )
}

@Composable
private fun ShuffleToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    BrandFilterChip(
        label = stringResource(Res.string.listening_shuffle),
        selected = checked,
        onClick = { onCheckedChange(!checked) },
        leadingIcon = {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize),
            )
        },
    )
}

// ---------------------------------------------------------------------------
// Playback
// ---------------------------------------------------------------------------

@Composable
private fun PlaybackSection(settings: ListeningSettings, speechRate: Float, actions: ListeningActions) {
    FoldedGroup(
        title = stringResource(Res.string.listening_setup_playback),
        summary = playbackSummary(settings, speechRate),
    ) {
        ListeningSettingsRows(
            settings = settings,
            speechRate = speechRate,
            actions = actions,
            modifier = Modifier
                .padding(horizontal = Theme.spacing.sm)
                .padding(bottom = Theme.spacing.sm),
        )
    }
}

@Composable
private fun playbackSummary(settings: ListeningSettings, speechRate: Float): String = listOf(
    stringResource(Res.string.listening_pause_summary, (settings.pauseMs / MS_PER_SECOND).toInt()),
    stringResource(
        when (settings.order) {
            ListeningOrder.WORD_FIRST -> Res.string.listening_order_word_first
            ListeningOrder.TRANSLATION_FIRST -> Res.string.listening_order_translation_first
        }
    ),
    stringResource(Res.string.listening_times, settings.repeatCount),
    "${speechRate}×",
).joinToString(" · ")

// ---------------------------------------------------------------------------
// Footer
// ---------------------------------------------------------------------------

@Composable
private fun SetupFooter(state: ListeningState, actions: ListeningActions) {
    val size = state.sessionSize
    val minutes = ((state.settings.estimatedDurationMs(size) + MS_PER_MINUTE / 2) / MS_PER_MINUTE)
        .toInt()
        .coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrimaryButton(
            text = stringResource(Res.string.listening_start, size),
            onClick = actions.onStart,
            enabled = size > 0,
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(Res.string.listening_estimate, minutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

@Composable
private fun SetupSection(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetSectionLabel(title, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        content()
    }
}

@Composable
private fun CountChip(text: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    OptionChip(text = "$text  $count", selected = selected, onClick = onClick)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        content()
    }
}
