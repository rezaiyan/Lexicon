package feature.onboarding.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalInspectionMode
import components.SpeakerIconButton
import domain.onboarding.model.SuggestedVocabulary
import domain.tts.model.TtsState
import feature.onboarding.StarterAudioViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.word_hear
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Hear a starter word; nothing where the device has no voice for its language. */
@Composable
internal fun StarterWordSpeaker(word: SuggestedVocabulary) {
    if (LocalInspectionMode.current) return
    val viewModel = koinViewModel<StarterAudioViewModel>()
    val state by viewModel.state()
    if (!state.canSpeak(word)) return
    val tts = state.ttsOf(word)
    SpeakerIconButton(
        contentDescription = stringResource(Res.string.word_hear),
        isLoading = tts is TtsState.Loading || tts is TtsState.Downloading,
        isSpeaking = tts is TtsState.Speaking,
        onClick = { viewModel.speak(word) },
    )
}
