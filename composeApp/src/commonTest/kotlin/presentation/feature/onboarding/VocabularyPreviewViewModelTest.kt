package presentation.feature.onboarding

import domain.onboarding.model.SuggestedVocabulary
import feature.onboarding.VocabularyPreviewViewModel
import feature.onboarding.model.VocabularyPreviewEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import presentation.ViewModelTestBase
import utils.Language

class VocabularyPreviewViewModelTest : ViewModelTestBase() {

    private fun testWords() = listOf(
        SuggestedVocabulary("hola", "hello", "greeting", Language.ENGLISH, Language.SPANISH),
        SuggestedVocabulary("gato", "cat", "animal", Language.ENGLISH, Language.SPANISH),
        SuggestedVocabulary("casa", "house", "building", Language.ENGLISH, Language.SPANISH),
    )

    @Test
    fun `init holds the words and their language pair`() {
        val words = testWords()

        val vm = VocabularyPreviewViewModel(words)

        assertEquals(words, vm.currentState.words)
        assertEquals(Language.SPANISH, vm.currentState.learningLanguage)
        assertEquals(Language.ENGLISH, vm.currentState.nativeLanguage)
    }

    @Test
    fun `init with no words has no language pair`() {
        val vm = VocabularyPreviewViewModel(emptyList())

        assertEquals(emptyList(), vm.currentState.words)
        assertNull(vm.currentState.learningLanguage)
        assertNull(vm.currentState.nativeLanguage)
    }

    @Test
    fun `addWords emits AddWords with every word`() = runTest(UnconfinedTestDispatcher()) {
        val words = testWords()
        val vm = VocabularyPreviewViewModel(words)

        vm.addWords()

        val effect = vm.effects.first()
        assertIs<VocabularyPreviewEffect.AddWords>(effect)
        assertEquals(words, effect.words)
    }

    @Test
    fun `addWords leaves out unticked words`() = runTest(UnconfinedTestDispatcher()) {
        val words = testWords()
        val vm = VocabularyPreviewViewModel(words)
        vm.toggleWord(1)

        vm.addWords()

        assertEquals(listOf(words[0], words[2]), assertIs<VocabularyPreviewEffect.AddWords>(vm.effects.first()).words)
    }

    @Test
    fun `startEmpty emits StartEmpty`() = runTest(UnconfinedTestDispatcher()) {
        val vm = VocabularyPreviewViewModel(testWords())

        vm.startEmpty()

        assertEquals(VocabularyPreviewEffect.StartEmpty, vm.effects.first())
    }
}
