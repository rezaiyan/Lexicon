package feature.study.ui.conversation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import components.ErrorScreen
import components.LoadingScreen
import domain.conversation.model.ConversationLevel
import domain.conversation.model.ConversationScenario
import domain.support.usecase.AiAnswerKind
import expects.BackHandler
import feature.study.conversation.ConversationError
import feature.study.conversation.ConversationPhase
import feature.study.conversation.ConversationState
import feature.study.conversation.ConversationViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.close
import lexicon.resources.generated.resources.conversation_ending
import lexicon.resources.generated.resources.conversation_error_download
import lexicon.resources.generated.resources.conversation_error_expired
import lexicon.resources.generated.resources.conversation_error_generic
import lexicon.resources.generated.resources.conversation_error_network
import lexicon.resources.generated.resources.conversation_error_no_credits
import lexicon.resources.generated.resources.conversation_recap_failed
import lexicon.resources.generated.resources.conversation_retry
import lexicon.resources.generated.resources.conversation_starting
import lexicon.resources.generated.resources.conversation_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.Language
import utils.rememberMicrophonePermission

@Composable
fun ConversationScreen(
    viewModel: ConversationViewModel,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state()
    val askMicrophone = rememberMicrophonePermission { granted ->
        if (granted) viewModel.start() else viewModel.onMicrophoneDenied()
    }
    val askToContinue = rememberMicrophonePermission { granted ->
        if (granted) viewModel.continueEarlier() else viewModel.onMicrophoneDenied()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAppHidden() }
    ConversationContent(
        state = state,
        actions = ConversationActions(
            onLanguage = viewModel::selectLanguage,
            onLevel = viewModel::selectLevel,
            onScenario = viewModel::selectScenario,
            onCorrections = viewModel::setCorrections,
            onDueWords = viewModel::setDueWords,
            onRecap = viewModel::setRecap,
            onDownload = viewModel::downloadModels,
            onForgetFact = viewModel::forgetFact,
            onForgetMistake = viewModel::forgetMistake,
            onClearMemory = viewModel::clearMemory,
            onStart = askMicrophone,
            onContinueEarlier = askToContinue,
            onPause = viewModel::pause,
            onResume = viewModel::resume,
            onKeepTalking = viewModel::keepTalking,
            onFinish = viewModel::finish,
            onSaveWords = viewModel::saveRecapWords,
            onReport = viewModel::report,
            onRestart = viewModel::open,
            onDismiss = {
                viewModel.close()
                onDismiss()
            },
        ),
    )
}

/** Event sink lambdas for [ConversationContent]. */
@Suppress("LongParameterList") // one lambda per event-sink entry point of ConversationViewModel
class ConversationActions(
    val onLanguage: (Language) -> Unit,
    val onLevel: (ConversationLevel) -> Unit,
    val onScenario: (ConversationScenario) -> Unit,
    val onCorrections: (Boolean) -> Unit,
    val onDueWords: (Boolean) -> Unit,
    val onRecap: (Boolean) -> Unit,
    val onDownload: () -> Unit,
    val onForgetFact: (String) -> Unit,
    val onForgetMistake: (String) -> Unit,
    val onClearMemory: () -> Unit,
    val onStart: () -> Unit,
    /** Picks up the conversation left open earlier. */
    val onContinueEarlier: () -> Unit,
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    /** Buys the next block of turns. */
    val onKeepTalking: () -> Unit,
    val onFinish: () -> Unit,
    val onSaveWords: () -> Unit,
    val onReport: (AiAnswerKind, String) -> Unit,
    /** Back to setup for another conversation, also the retry after an error. */
    val onRestart: () -> Unit,
    val onDismiss: () -> Unit,
)

@Composable
fun ConversationContent(state: ConversationState, actions: ConversationActions) {
    BackHandler { actions.onDismiss() }
    // Opaque, tap-absorbing root: the overlay sits above the Study tab, which must not receive touches.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
        ) {
            TopBar(onDismiss = actions.onDismiss)
            AnimatedContent(
                targetState = state,
                contentKey = { it.phase::class },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.fillMaxSize(),
                label = "conversation-phase",
            ) { phaseState ->
                Phase(phaseState, actions)
            }
        }
    }
}

@Composable
private fun Phase(state: ConversationState, actions: ConversationActions) {
    when (val phase = state.phase) {
        ConversationPhase.Loading -> LoadingScreen()
        ConversationPhase.Setup -> ConversationSetupContent(state, actions)
        ConversationPhase.Starting -> LoadingScreen(message = stringResource(Res.string.conversation_starting))
        ConversationPhase.Talking -> ConversationTalkContent(state, actions)
        ConversationPhase.Ending -> LoadingScreen(message = stringResource(Res.string.conversation_ending))
        ConversationPhase.RecapFailed -> ErrorScreen(
            message = stringResource(Res.string.conversation_recap_failed),
            retryLabel = stringResource(Res.string.conversation_retry),
            onRetry = actions.onFinish,
        )
        is ConversationPhase.Recap -> ConversationRecapContent(phase, actions)
        is ConversationPhase.Failed -> ErrorScreen(
            message = stringResource(phase.error.message()),
            retryLabel = stringResource(Res.string.conversation_retry),
            onRetry = actions.onRestart,
        )
    }
}

private fun ConversationError.message() = when (this) {
    ConversationError.Network -> Res.string.conversation_error_network
    ConversationError.Download -> Res.string.conversation_error_download
    ConversationError.Expired -> Res.string.conversation_error_expired
    ConversationError.NoCredits -> Res.string.conversation_error_no_credits
    ConversationError.Generic -> Res.string.conversation_error_generic
}

@Composable
private fun TopBar(onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.close))
        }
        Text(
            text = stringResource(Res.string.conversation_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        // Balances the close button so the title stays centred.
        Box(modifier = Modifier.size(Theme.dimensions.touchTarget))
    }
}
