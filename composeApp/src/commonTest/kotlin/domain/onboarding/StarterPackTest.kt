package domain.onboarding

import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.StarterPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import utils.Language

class StarterPackTest {

    @Test
    fun `every supported pair and level has a full pack of different words`() {
        val languages = OnboardingPreferences.SupportedLanguages
        for (level in ProficiencyLevel.entries) for (learning in languages) for (native in languages - learning) {
            val words = StarterPack.words(learning, native, level)
            val where = "$learning from $native at $level"
            assertEquals(StarterPack.SIZE, words.size, where)
            assertEquals(StarterPack.SIZE, words.map { it.originalWord.lowercase() }.toSet().size, where)
            assertTrue(words.all { it.originalWord.isNotBlank() && it.originalWord == it.originalWord.trim() }, where)
            assertTrue(words.all { it.targetLanguage == learning && it.sourceLanguage == native }, where)
        }
    }

    @Test
    fun `a language without a pack has no words`() {
        assertTrue(StarterPack.words(Language.HINDI, Language.ENGLISH, ProficiencyLevel.BEGINNER).isEmpty())
    }
}
