package feature.study.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.ReportIconButton
import components.sheet.SheetTextButton
import domain.support.usecase.AiAnswerKind
import feature.study.conversation.ConversationLine
import feature.study.conversation.ConversationState
import feature.study.conversation.TalkState
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.conversation_better
import lexicon.resources.generated.resources.conversation_block_used_up
import lexicon.resources.generated.resources.conversation_done
import lexicon.resources.generated.resources.conversation_error_microphone
import lexicon.resources.generated.resources.conversation_focus_words
import lexicon.resources.generated.resources.conversation_hearing
import lexicon.resources.generated.resources.conversation_keep_talking
import lexicon.resources.generated.resources.conversation_listening
import lexicon.resources.generated.resources.conversation_out_of_credits
import lexicon.resources.generated.resources.conversation_partner_speaking
import lexicon.resources.generated.resources.conversation_partner_thinking
import lexicon.resources.generated.resources.conversation_pause
import lexicon.resources.generated.resources.conversation_paused
import lexicon.resources.generated.resources.conversation_resume
import lexicon.resources.generated.resources.conversation_retry
import lexicon.resources.generated.resources.conversation_transcribing
import lexicon.resources.generated.resources.conversation_turn_failed
import lexicon.resources.generated.resources.conversation_turns_left
import org.jetbrains.compose.resources.stringResource
import theme.Theme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConversationTalkContent(state: ConversationState, actions: ConversationActions) {
    Column(modifier = if (state.talk.isHandsFree) Modifier.fillMaxSize().keepScreenOn() else Modifier.fillMaxSize()) {
        if (state.focusWords.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.conversation_focus_words),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
                modifier = Modifier.padding(top = Theme.spacing.xxs, bottom = Theme.spacing.xs),
            ) {
                state.focusWords.forEach { word -> WordPill(word) }
            }
        }
        val listState = rememberLazyListState()
        // Keep the newest line in view as the conversation grows.
        LaunchedEffect(state.lines.size) {
            if (state.lines.isNotEmpty()) listState.animateScrollToItem(state.lines.lastIndex)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            itemsIndexed(state.lines, key = { index, _ -> index }) { _, line -> Bubble(line, actions.onReport) }
        }
        TalkControls(state, actions)
    }
}

@Composable
private fun WordPill(word: String) {
    Text(
        text = word,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(Theme.shapes.pill))
            .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
    )
}

@Composable
private fun Bubble(line: ConversationLine, onReport: (AiAnswerKind, String) -> Unit) {
    val partner = line.fromPartner
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (partner) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Column(horizontalAlignment = if (partner) Alignment.Start else Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (partner) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.primary,
                    contentColor = if (partner) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(Theme.shapes.large),
                    // The flag keeps its place on narrow phones; the text gives way.
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = BUBBLE_MAX_WIDTH),
                ) {
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
                    )
                }
                if (partner) ReportIconButton(onReport = { onReport(AiAnswerKind.PartnerReply, line.text) })
            }
            line.correction?.let { correction ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ReportIconButton(
                        onReport = {
                            onReport(
                                AiAnswerKind.PartnerCorrection,
                                listOf(line.text, correction.corrected, correction.note)
                                    .filter { it.isNotBlank() }.joinToString("\n"),
                            )
                        },
                    )
                    Text(
                        text = stringResource(Res.string.conversation_better, correction.corrected),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f, fill = false).widthIn(max = BUBBLE_MAX_WIDTH),
                    )
                }
                if (correction.note.isNotBlank()) {
                    Text(
                        text = correction.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = BUBBLE_MAX_WIDTH),
                    )
                }
            }
        }
    }
}

@Composable
private fun TalkControls(state: ConversationState, actions: ConversationActions) {
    val talk = state.talk
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        TurnShape(talk, state.voiceLevel)
        Text(
            text = stringResource(talk.label()),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        state.turnsLeft?.takeIf { it in 1..FEW_TURNS_LEFT }?.let { left ->
            Text(
                text = stringResource(Res.string.conversation_turns_left, left),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (talk) {
            TalkState.Paused -> PrimaryButton(
                text = stringResource(Res.string.conversation_resume),
                onClick = actions.onResume,
                modifier = Modifier.fillMaxWidth(),
            )
            TalkState.TurnFailed, TalkState.MicrophoneFailed -> PrimaryButton(
                text = stringResource(Res.string.conversation_retry),
                onClick = actions.onResume,
                modifier = Modifier.fillMaxWidth(),
            )
            TalkState.BlockUsedUp -> PrimaryButton(
                text = stringResource(Res.string.conversation_keep_talking, state.blockCost ?: 0),
                onClick = actions.onKeepTalking,
                modifier = Modifier.fillMaxWidth(),
            )
            TalkState.OutOfCredits -> Unit
            else -> SheetTextButton(text = stringResource(Res.string.conversation_pause), onClick = actions.onPause)
        }
        SheetTextButton(
            text = stringResource(Res.string.conversation_done),
            onClick = actions.onFinish,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun TalkState.label() = when (this) {
    TalkState.PartnerThinking -> Res.string.conversation_partner_thinking
    TalkState.PartnerSpeaking -> Res.string.conversation_partner_speaking
    TalkState.Listening -> Res.string.conversation_listening
    TalkState.Hearing -> Res.string.conversation_hearing
    TalkState.Transcribing -> Res.string.conversation_transcribing
    TalkState.Paused -> Res.string.conversation_paused
    TalkState.TurnFailed -> Res.string.conversation_turn_failed
    TalkState.MicrophoneFailed -> Res.string.conversation_error_microphone
    TalkState.BlockUsedUp -> Res.string.conversation_block_used_up
    TalkState.OutOfCredits -> Res.string.conversation_out_of_credits
}

/** The talk runs by itself, without a touch that would keep the screen from locking. */
private val TalkState.isHandsFree: Boolean
    get() = when (this) {
        TalkState.PartnerThinking, TalkState.PartnerSpeaking,
        TalkState.Listening, TalkState.Hearing, TalkState.Transcribing -> true
        else -> false
    }

private val BUBBLE_MAX_WIDTH = 300.dp

/** The turns-left counter appears only near the end of a block. */
private const val FEW_TURNS_LEFT = 5
