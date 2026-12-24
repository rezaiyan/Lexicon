package domain.conversation

import core.common.Try
import domain.conversation.model.CONVERSATION_LANGUAGES
import domain.conversation.usecase.GetConversationDefaultsUseCase
import domain.word.model.Word
import fakes.FakeWordRepository
import kotlinx.coroutines.test.runTest
import utils.Language
import kotlin.test.Test
import kotlin.test.assertEquals

class GetConversationDefaultsUseCaseTest {

    private val words = FakeWordRepository()

    private fun word(id: Int, learning: Language, native: Language = Language.ENGLISH) = Word(
        id = id,
        originalWord = "w$id",
        translation = "t$id",
        description = "",
        sourceLanguage = native,
        targetLanguage = learning,
        nextReviewDate = 0L,
    )

    @Test
    fun `invoke offers supported learning languages with the most words first`() = runTest {
        words.storedWords = mutableListOf(
            word(1, Language.SPANISH, Language.PERSIAN),
            word(2, Language.GERMAN, Language.PERSIAN),
            word(3, Language.GERMAN, Language.PERSIAN),
            // Hindi is not reliable enough for speech recognition yet, so it is not offered.
            word(4, Language.HINDI),
        )

        val defaults = (GetConversationDefaultsUseCase(words)(Unit) as Try.Success).value

        assertEquals(listOf(Language.GERMAN, Language.SPANISH), defaults.languages)
        assertEquals(Language.GERMAN, defaults.selected)
        assertEquals(Language.PERSIAN, defaults.nativeFor(Language.GERMAN))
    }

    @Test
    fun `invoke without words offers every supported language`() = runTest {
        val defaults = (GetConversationDefaultsUseCase(words)(Unit) as Try.Success).value

        assertEquals(CONVERSATION_LANGUAGES, defaults.languages.toSet())
        assertEquals(Language.ENGLISH, defaults.nativeFor(Language.GERMAN))
    }

    @Test
    fun `the native language is never the one being practised`() = runTest {
        words.storedWords = mutableListOf(
            word(1, Language.GERMAN, Language.ENGLISH),
            word(2, Language.GERMAN, Language.ENGLISH),
            word(3, Language.ENGLISH, Language.PERSIAN),
        )

        val defaults = (GetConversationDefaultsUseCase(words)(Unit) as Try.Success).value

        assertEquals(Language.ENGLISH, defaults.nativeFor(Language.GERMAN))
        assertEquals(Language.PERSIAN, defaults.nativeFor(Language.ENGLISH))
    }
}
