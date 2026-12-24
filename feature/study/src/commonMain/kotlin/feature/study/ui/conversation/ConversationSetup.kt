package feature.study.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import components.BrandFilterChip
import components.BrandSegmentedRow
import components.PrimaryButton
import components.sheet.SheetGroup
import components.sheet.SheetSectionLabel
import components.sheet.SheetSwitchRow
import domain.conversation.model.ConversationLevel
import domain.conversation.model.ConversationScenario
import domain.conversation.model.OpenConversation
import feature.study.conversation.ConversationState
import feature.study.ui.components.FoldedGroup
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.conversation_continue_title
import lexicon.resources.generated.resources.conversation_cost
import lexicon.resources.generated.resources.conversation_cost_short
import lexicon.resources.generated.resources.conversation_download_action
import lexicon.resources.generated.resources.conversation_download_body
import lexicon.resources.generated.resources.conversation_download_failed
import lexicon.resources.generated.resources.conversation_download_title
import lexicon.resources.generated.resources.conversation_downloading
import lexicon.resources.generated.resources.conversation_first_free
import lexicon.resources.generated.resources.conversation_mic_denied
import lexicon.resources.generated.resources.conversation_option_corrections
import lexicon.resources.generated.resources.conversation_option_corrections_hint
import lexicon.resources.generated.resources.conversation_option_due_words
import lexicon.resources.generated.resources.conversation_option_due_words_hint
import lexicon.resources.generated.resources.conversation_option_recap
import lexicon.resources.generated.resources.conversation_option_recap_hint
import lexicon.resources.generated.resources.conversation_resume
import lexicon.resources.generated.resources.conversation_scenario_cafe
import lexicon.resources.generated.resources.conversation_scenario_doctor
import lexicon.resources.generated.resources.conversation_scenario_free_talk
import lexicon.resources.generated.resources.conversation_scenario_job_interview
import lexicon.resources.generated.resources.conversation_scenario_shopping
import lexicon.resources.generated.resources.conversation_scenario_small_talk
import lexicon.resources.generated.resources.conversation_scenario_travel
import lexicon.resources.generated.resources.conversation_setup_helpers
import lexicon.resources.generated.resources.conversation_setup_intro
import lexicon.resources.generated.resources.conversation_setup_language
import lexicon.resources.generated.resources.conversation_setup_level
import lexicon.resources.generated.resources.conversation_setup_options
import lexicon.resources.generated.resources.conversation_setup_topic
import lexicon.resources.generated.resources.conversation_start
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConversationSetupContent(state: ConversationState, actions: ConversationActions) {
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
                text = stringResource(Res.string.conversation_setup_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            state.resumable?.let { ContinueCard(it, actions.onContinueEarlier) }
            // First, not under the options: it is why Start is greyed out until the voices are on the phone.
            // Not offered to a learner who cannot afford a talk: 400 MB would buy them nothing.
            if (state.offersDownload) DownloadCard(state, actions.onDownload)
            Section(stringResource(Res.string.conversation_setup_topic)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
                    ConversationScenario.entries.forEach { scenario ->
                        BrandFilterChip(
                            label = stringResource(scenario.label()),
                            selected = scenario == state.scenario,
                            onClick = { actions.onScenario(scenario) },
                        )
                    }
                }
            }
            SetupOptions(state, actions)
        }
        if (state.microphoneDenied) {
            Text(
                text = stringResource(Res.string.conversation_mic_denied),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = Theme.spacing.xs),
            )
        }
        PrimaryButton(
            text = stringResource(Res.string.conversation_start),
            onClick = actions.onStart,
            enabled = state.modelsReady && state.canAffordBlock,
            modifier = Modifier.fillMaxWidth().padding(top = Theme.spacing.sm),
        )
        CostLine(state)
    }
}

/** Good defaults behind one line: the topic is the only thing to choose before talking. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupOptions(state: ConversationState, actions: ConversationActions) {
    FoldedGroup(
        title = stringResource(Res.string.conversation_setup_options),
        summary = "${state.language.nativeName} · ${state.level.name}",
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Theme.spacing.md).padding(bottom = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
            Section(stringResource(Res.string.conversation_setup_language)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
                    state.languages.forEach { language ->
                        BrandFilterChip(
                            label = language.nativeName,
                            selected = language == state.language,
                            onClick = { actions.onLanguage(language) },
                        )
                    }
                }
            }
            Section(stringResource(Res.string.conversation_setup_level)) {
                val levels = ConversationLevel.entries
                BrandSegmentedRow(
                    labels = levels.map { it.name },
                    selectedIndex = levels.indexOf(state.level),
                    onSelect = { actions.onLevel(levels[it]) },
                )
            }
            Section(stringResource(Res.string.conversation_setup_helpers)) {
                SheetGroup {
                    SheetSwitchRow(
                        title = stringResource(Res.string.conversation_option_corrections),
                        subtitle = stringResource(Res.string.conversation_option_corrections_hint),
                        checked = state.options.corrections,
                        onCheckedChange = actions.onCorrections,
                        showDivider = true,
                    )
                    SheetSwitchRow(
                        title = stringResource(Res.string.conversation_option_due_words),
                        subtitle = stringResource(Res.string.conversation_option_due_words_hint),
                        checked = state.options.dueWords,
                        onCheckedChange = actions.onDueWords,
                        showDivider = true,
                    )
                    SheetSwitchRow(
                        title = stringResource(Res.string.conversation_option_recap),
                        subtitle = stringResource(Res.string.conversation_option_recap_hint),
                        checked = state.options.recap,
                        onCheckedChange = actions.onRecap,
                        showDivider = false,
                    )
                }
            }
            if (!state.memory.isEmpty) MemorySection(state.memory, actions)
        }
    }
}

@Composable
private fun CostLine(state: ConversationState) {
    if (state.firstConversationFree) {
        Text(
            text = stringResource(Res.string.conversation_first_free),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = Theme.spacing.xxs, bottom = Theme.spacing.sm),
        )
        return
    }
    val cost = state.blockCost?.takeIf { it > 0 } ?: return
    val balance = state.credits?.balance ?: return
    val affordable = state.canAffordBlock
    Text(
        text = stringResource(
            if (affordable) Res.string.conversation_cost else Res.string.conversation_cost_short,
            cost,
            balance,
        ),
        style = MaterialTheme.typography.bodySmall,
        color = if (affordable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = Theme.spacing.xxs, bottom = Theme.spacing.sm),
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        SheetSectionLabel(title)
        content()
    }
}

@Composable
private fun ContinueCard(open: OpenConversation, onContinue: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(Theme.shapes.large),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Theme.spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text(
                text = stringResource(Res.string.conversation_continue_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${open.setup.language.nativeName} · ${stringResource(open.setup.scenario.label())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = open.lastPartnerLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            PrimaryButton(
                text = stringResource(Res.string.conversation_resume),
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DownloadCard(state: ConversationState, onDownload: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(Theme.shapes.large),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Theme.spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text(
                text = stringResource(Res.string.conversation_download_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(
                    if (state.downloadFailed) Res.string.conversation_download_failed
                    else Res.string.conversation_download_body,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.downloadFailed) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val progress = state.download
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    text = stringResource(Res.string.conversation_downloading, (progress * PERCENT).toInt()),
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                PrimaryButton(
                    text = stringResource(Res.string.conversation_download_action),
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private const val PERCENT = 100

private fun ConversationScenario.label(): StringResource = when (this) {
    ConversationScenario.FreeTalk -> Res.string.conversation_scenario_free_talk
    ConversationScenario.Cafe -> Res.string.conversation_scenario_cafe
    ConversationScenario.Travel -> Res.string.conversation_scenario_travel
    ConversationScenario.Shopping -> Res.string.conversation_scenario_shopping
    ConversationScenario.Doctor -> Res.string.conversation_scenario_doctor
    ConversationScenario.JobInterview -> Res.string.conversation_scenario_job_interview
    ConversationScenario.SmallTalk -> Res.string.conversation_scenario_small_talk
}
