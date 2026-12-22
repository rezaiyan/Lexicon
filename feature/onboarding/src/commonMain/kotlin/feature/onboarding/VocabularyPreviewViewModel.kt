package feature.onboarding

import core.base.BaseViewModel
import domain.onboarding.model.SuggestedVocabulary
import feature.onboarding.model.VocabularyPreviewEffect
import feature.onboarding.model.VocabularyPreviewUiState

/** More words for the onboarding answers: add the ticked ones, or none. */
class VocabularyPreviewViewModel(
    words: List<SuggestedVocabulary>,
) : BaseViewModel<VocabularyPreviewUiState, VocabularyPreviewEffect>() {

    override fun initialState() = VocabularyPreviewUiState()

    init {
        val first = words.firstOrNull()
        updateState {
            copy(
                words = words,
                selectedWords = words.indices.toSet(),
                learningLanguage = first?.targetLanguage,
                nativeLanguage = first?.sourceLanguage,
            )
        }
    }

    fun toggleWord(index: Int) = updateState {
        copy(selectedWords = if (index in selectedWords) selectedWords - index else selectedWords + index)
    }

    fun addWords() {
        val picked = currentState.words.filterIndexed { index, _ -> index in currentState.selectedWords }
        emitEffect(VocabularyPreviewEffect.AddWords(picked))
    }

    fun startEmpty() {
        emitEffect(VocabularyPreviewEffect.StartEmpty)
    }
}
