package feature.study.ui.conversation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import components.animation.animateLoop
import components.haptics.Haptic
import components.haptics.rememberHaptics
import feature.study.conversation.TalkState

/** Whose turn it is, seen across the room. */
private enum class Turn { Partner, Learner, Nobody }

private val TalkState.turn: Turn
    get() = when (this) {
        TalkState.PartnerThinking, TalkState.PartnerSpeaking, TalkState.Transcribing -> Turn.Partner
        TalkState.Listening, TalkState.Hearing -> Turn.Learner
        TalkState.Paused, TalkState.TurnFailed, TalkState.MicrophoneFailed,
        TalkState.BlockUsedUp, TalkState.OutOfCredits -> Turn.Nobody
    }

private val TalkState.icon: ImageVector
    get() = when (this) {
        TalkState.PartnerSpeaking -> Icons.AutoMirrored.Rounded.VolumeUp
        TalkState.PartnerThinking, TalkState.Transcribing -> Icons.Rounded.MoreHoriz
        TalkState.Listening, TalkState.Hearing -> Icons.Rounded.MicNone
        else -> Icons.Rounded.Pause
    }

/**
 * One large shape for the turn: pale and slowly breathing while the partner has the floor, solid and
 * following the learner's [voiceLevel] on theirs, with a light tap in the hand when it passes to them.
 */
@Composable
internal fun TurnShape(talk: TalkState, voiceLevel: Float, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val turn = talk.turn
    val haptics = rememberHaptics()
    LaunchedEffect(turn) { if (turn == Turn.Learner) haptics(Haptic.Light) }

    val core by animateColorAsState(
        when (turn) {
            Turn.Learner -> scheme.primary
            Turn.Partner -> scheme.primaryContainer
            Turn.Nobody -> scheme.surfaceVariant
        },
        label = "turn-core",
    )
    val onCore by animateColorAsState(
        when (turn) {
            Turn.Learner -> scheme.onPrimary
            Turn.Partner -> scheme.onPrimaryContainer
            Turn.Nobody -> scheme.onSurfaceVariant
        },
        label = "turn-icon",
    )
    val breath = animateLoop(from = 0f, to = 1f, durationMillis = BREATH_MS)
    val voice = animateFloatAsState(
        targetValue = if (talk == TalkState.Hearing) voiceLevel else 0f,
        animationSpec = spring(stiffness = VOICE_STIFFNESS),
        label = "turn-voice",
    )

    Box(
        modifier = modifier
            .size(SHAPE_SIZE)
            // Read while drawing only: neither the breath nor the voice recomposes anything.
            .drawBehind {
                val rest = size.minDimension / 2 * REST_FRACTION
                val room = size.minDimension / 2 - rest
                val reach = when (turn) {
                    Turn.Learner -> HALO_IDLE + (1f - HALO_IDLE) * voice.value
                    Turn.Partner -> breath.value * PARTNER_BREATH
                    Turn.Nobody -> 0f
                }
                drawCircle(core.copy(alpha = HALO_ALPHA), radius = rest + room * reach)
                drawCircle(core, radius = rest + room * voice.value * CORE_SHARE)
            },
        contentAlignment = Alignment.Center,
    ) {
        // The line below says the same in words.
        Icon(talk.icon, contentDescription = null, tint = onCore, modifier = Modifier.size(ICON_SIZE))
    }
}

private val SHAPE_SIZE = 168.dp
private val ICON_SIZE = 36.dp
private const val BREATH_MS = 1800
private const val VOICE_STIFFNESS = 300f

/** The shape at rest, as a share of the room it may grow into. */
private const val REST_FRACTION = 0.6f
private const val PARTNER_BREATH = 0.45f
private const val HALO_IDLE = 0.25f
private const val HALO_ALPHA = 0.25f
private const val CORE_SHARE = 0.5f
