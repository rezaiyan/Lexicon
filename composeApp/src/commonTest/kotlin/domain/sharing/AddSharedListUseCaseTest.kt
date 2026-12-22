package domain.sharing

import core.common.getOrThrow
import domain.sharing.model.SharedList
import domain.sharing.model.SharedWord
import domain.sharing.usecase.AddSharedListUseCase
import domain.word.add.model.LanguagePair
import domain.word.add.usecase.AddWordsUseCase
import fakes.FakeTagRepository
import fakes.FakeWordRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import utils.Language

class AddSharedListUseCaseTest {

    private val german = LanguagePair(learning = Language.GERMAN, native = Language.ENGLISH)
    private val spanish = LanguagePair(learning = Language.SPANISH, native = Language.ENGLISH)
    private val words = FakeWordRepository()
    private val tags = FakeTagRepository()
    private val addSharedList = AddSharedListUseCase(AddWordsUseCase(words, tags, Clock.System))

    @Test
    fun `a mixed list lands in its languages under one tag with its name`() = runTest {
        val list = SharedList(
            "Restaurant",
            listOf(SharedWord("die Rechnung", "the bill", german), SharedWord("la cuenta", "the bill", spanish)),
        )

        val outcome = addSharedList(list).getOrThrow()

        assertEquals(2, outcome.added)
        assertEquals(listOf("Restaurant"), tags.createdNames)
        assertEquals(
            mapOf("die Rechnung" to Language.GERMAN, "la cuenta" to Language.SPANISH),
            words.addedWords.associate { it.originalWord to it.targetLanguage },
        )
        assertEquals(1, words.addedWords.flatMap { it.tagIds }.distinct().size)
    }

    @Test
    fun `words the learner has or the app can't store are skipped`() = runTest {
        val list = SharedList(
            "Mix",
            listOf(
                SharedWord("satt", "full", german),
                SharedWord("satt", "full", german),
                SharedWord("", "blank", german),
                SharedWord("ord", "word", languages = null),
            ),
        )

        val outcome = addSharedList(list).getOrThrow()

        assertEquals(1, outcome.added)
        assertEquals(1, outcome.duplicates)
    }
}
