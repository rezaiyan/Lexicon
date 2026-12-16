package feature.study.conversation

import core.common.Try
import core.error.DomainError
import domain.conversation.model.ConversationCorrection
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationLevel
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.RememberedMistake
import domain.conversation.model.RecapWord
import domain.conversation.model.SpeechEvent
import domain.conversation.usecase.CheckConversationModelsUseCase
import domain.conversation.usecase.ClearPartnerMemoryUseCase
import domain.conversation.usecase.ForgetPartnerMemoryUseCase
import domain.conversation.usecase.GetPartnerMemoryUseCase
import domain.conversation.usecase.DownloadConversationModelsUseCase
import domain.conversation.usecase.EndConversationUseCase
import domain.conversation.usecase.GetConversationDefaultsUseCase
import domain.conversation.usecase.ListenForUtteranceUseCase
import domain.conversation.usecase.PrepareSpeechUseCase
import domain.conversation.usecase.ReleaseSpeechUseCase
import domain.conversation.usecase.SaveRecapWordsUseCase
import domain.conversation.usecase.SendConversationTurnUseCase
import domain.conversation.usecase.StartConversationUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.add.usecase.AddWordsUseCase
import domain.word.model.Word
import fakes.FakeConversationRepository
import fakes.FakeSpeechRepository
import fakes.FakeTagRepository
import fakes.FakeTtsRepository
import fakes.FakeWordRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import utils.Language
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock

class ConversationViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val conversations = FakeConversationRepository()
    private val speech = FakeSpeechRepository()
    private val tts = FakeTtsRepository()
    private val words = FakeWordRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        words.storedWords = mutableListOf(word(1))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun word(id: Int) = Word(
        id = id,
        originalWord = "Hund$id",
        translation = "dog$id",
        description = "",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = Language.GERMAN,
        nextReviewDate = 0L,
    )

    private fun viewModel() = ConversationViewModel(
        getDefaults = GetConversationDefaultsUseCase(words),
        checkModels = CheckConversationModelsUseCase(speech, tts),
        downloadModels = DownloadConversationModelsUseCase(speech, tts),
        prepareSpeech = PrepareSpeechUseCase(speech),
        releaseSpeech = ReleaseSpeechUseCase(speech),
        listen = ListenForUtteranceUseCase(speech),
        startConversation = StartConversationUseCase(conversations),
        sendTurn = SendConversationTurnUseCase(conversations),
        endConversation = EndConversationUseCase(conversations),
        saveRecapWords = SaveRecapWordsUseCase(AddWordsUseCase(words, FakeTagRepository(), Clock.System)),
        speak = SpeakWordUseCase(tts),
        stopSpeaking = StopSpeakingUseCase(tts),
        getMemory = GetPartnerMemoryUseCase(conversations),
        forgetMemory = ForgetPartnerMemoryUseCase(conversations),
        clearMemory = ClearPartnerMemoryUseCase(conversations),
    )

    private fun TestScope.startedViewModel(): ConversationViewModel {
        val vm = viewModel()
        vm.open()
        advanceUntilIdle()
        vm.start()
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `open offers the languages of the learners words`() = runTest {
        val vm = viewModel()
        vm.open()
        advanceUntilIdle()

        val state = vm.currentState
        assertEquals(ConversationPhase.Setup, state.phase)
        assertEquals(Language.GERMAN, state.language)
        assertEquals(Language.ENGLISH, state.nativeLanguage)
        assertEquals(true, state.modelsReady)
    }

    @Test
    fun `a heard utterance is sent and the reply is spoken with its correction on the learner line`() = runTest {
        val correction = ConversationCorrection("Ich habe Hunger nicht", "Ich habe keinen Hunger", "kein")
        speech.say("Ich habe Hunger nicht")
        conversations.turnResults += Try.success(PartnerReply("Dann essen wir!", correction))

        val vm = startedViewModel()

        val state = vm.currentState
        assertEquals(ConversationPhase.Talking, state.phase)
        assertEquals(listOf("Hallo!", "Ich habe Hunger nicht", "Dann essen wir!"), state.lines.map { it.text })
        assertEquals(correction, state.lines[1].correction)
        assertEquals(listOf("Hallo!", "Dann essen wir!"), tts.spoken.map { it.first })
        assertEquals("de", tts.lastSpokenLanguageCode)
        // Back to the learner: the mic is open again.
        assertEquals(TalkState.Listening, state.talk)
    }

    @Test
    fun `silence pauses the conversation without sending anything`() = runTest {
        speech.utterances += listOf(SpeechEvent.Listening, SpeechEvent.Silence)

        val vm = startedViewModel()

        assertEquals(TalkState.Paused, vm.currentState.talk)
        assertEquals(emptyList(), conversations.turns)
    }

    @Test
    fun `a failed turn is retried with the same turn id on resume`() = runTest {
        speech.say("Guten Morgen")
        conversations.turnResults += Try.failure(DomainError.Network.NoConnection)

        val vm = startedViewModel()
        assertEquals(TalkState.TurnFailed, vm.currentState.talk)

        vm.resume()
        advanceUntilIdle()

        assertEquals(2, conversations.turns.size)
        assertEquals(conversations.turns[0], conversations.turns[1])
        assertEquals("Okay.", vm.currentState.lines.last().text)
    }

    @Test
    fun `an expired session shows the expired error`() = runTest {
        speech.say("Hallo")
        conversations.turnResults += Try.failure(DomainError.Network.ServerError(410))

        val vm = startedViewModel()

        assertEquals(ConversationPhase.Failed(ConversationError.Expired), vm.currentState.phase)
    }

    @Test
    fun `finish shows the recap and saves its new words`() = runTest {
        conversations.endResult = Try.success(
            ConversationRecap("Good chat", emptyList(), listOf(RecapWord("die Rechnung", "the bill"))),
        )
        val vm = startedViewModel()
        val releasedBefore = speech.released

        vm.finish()
        advanceUntilIdle()
        vm.saveRecapWords()
        advanceUntilIdle()

        val phase = assertIs<ConversationPhase.Recap>(vm.currentState.phase)
        assertEquals(1, phase.savedWords)
        assertEquals(listOf(1L), conversations.ended)
        assertEquals(releasedBefore + 1, speech.released)
    }

    @Test
    fun `open shows what the partner remembers and starts from the remembered level`() = runTest {
        conversations.memory = PartnerMemory(level = ConversationLevel.B2, facts = listOf("Has a dog"))
        val vm = viewModel()

        vm.open()
        advanceUntilIdle()

        assertEquals(listOf("Has a dog"), vm.currentState.memory.facts)
        assertEquals(ConversationLevel.B2, vm.currentState.level)
    }

    @Test
    fun `forgetting a fact or a mistake removes it and clearing erases everything`() = runTest {
        conversations.memory = PartnerMemory(
            facts = listOf("Has a dog", "Lives in Vienna"),
            mistakes = listOf(RememberedMistake("Verb second", "Heute ich -> Heute habe ich", 3)),
        )
        val vm = viewModel()
        vm.open()
        advanceUntilIdle()

        vm.forgetFact("Has a dog")
        vm.forgetMistake("Verb second")
        advanceUntilIdle()
        assertEquals(listOf("Lives in Vienna"), vm.currentState.memory.facts)
        assertEquals(emptyList(), vm.currentState.memory.mistakes)

        vm.clearMemory()
        advanceUntilIdle()
        assertEquals(true, vm.currentState.memory.isEmpty)
    }
}
