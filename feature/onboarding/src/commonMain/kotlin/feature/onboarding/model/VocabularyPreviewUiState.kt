package feature.onboarding.model

import domain.onboarding.model.SuggestedVocabulary
import utils.Language

data class VocabularyPreviewUiState(
    val words: List<SuggestedVocabulary> = emptyList(),
    /** Positions in [words] that are ticked. */
    val selectedWords: Set<Int> = emptySet(),
    /** Language the words are in. */
    val learningLanguage: Language? = null,
    /** Language the translations are in. */
    val nativeLanguage: Language? = null,
)
