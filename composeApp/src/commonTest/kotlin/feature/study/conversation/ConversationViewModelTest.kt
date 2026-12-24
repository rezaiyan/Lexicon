package feature.study.conversation

import core.common.Try
import core.error.DomainError
import domain.conversation.model.ConversationCorrection
import domain.conversation.model.ConversationRecap
import domain.conversation.model.ConversationSetup
import domain.conversation.model.OpenConversation
import domain.conversation.model.PastTurn
import domain.conversation.model.ConversationLevel
import domain.conversation.model.PartnerMemory
import domain.conversation.model.PartnerReply
import domain.conversation.model.RememberedMistake
import domain.conversation.model.RecapWord
import domain.conversation.model.SpeechEvent
import domain.conversation.usecase.CheckConversationModelsUseCase
import domain.conversation.usecase.ClearPartnerMemoryUseCase
import domain.conversation.usecase.ForgetPartnerMemoryUseCase
import domain.conversation.usecase.GetOpenConversationUseCase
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
import domain.credits.model.CreditAction
import domain.credits.usecase.ObserveCreditsUseCase
import domain.credits.usecase.RefreshCreditsUseCase
import domain.support.usecase.AiAnswerKind
import domain.support.usecase.ReportAiAnswerUseCase
import domain.support.usecase.SendSupportMessageUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.add.usecase.AddWordsUseCase
import domain.word.model.Word
import fakes.FakeConversationRepository
import fakes.FakeCreditsRepository
import fakes.FakeSupportRepository
import fakes.creditBalance
import fakes.FakeSpeechRepository
import fakes.FakeTagRepository
import fakes.FakeTtsRepository
import fakes.FakeWordRepository
import kotlinx.coroutines.CompletableDeferred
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
    private val support = FakeSupportRepository()
    private val credits = FakeCreditsRepository(creditBalance(costs = mapOf(CreditAction.CONVERSATION_BLOCK to 5)))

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
        getOpenConversation = GetOpenConversationUseCase(conversations),
        sendTurn = SendConversationTurnUseCase(conversations),
        endConversation = EndConversationUseCase(conversations),
        saveRecapWords = SaveRecapWordsUseCase(AddWordsUseCase(words, FakeTagRepository(), Clock.System)),
        speak = SpeakWordUseCase(tts),
        stopSpeaking = StopSpeakingUseCase(tts),
        getMemory = GetPartnerMemoryUseCase(conversations),
        forgetMemory = ForgetPartnerMemoryUseCase(conversations),
        clearMemory = ClearPartnerMemoryUseCase(conversations),
        observeCredits = ObserveCreditsUseCase(credits),
        refreshCredits = RefreshCreditsUseCase(credits),
        reportAnswer = ReportAiAnswerUseCase(SendSupportMessageUseCase(support)),
    )

    private fun TestScope.startedViewModel(): ConversationViewModel = viewModel().also { reopenAndStart(it) }

    private fun TestScope.reopenAndStart(vm: ConversationViewModel) {
        vm.open()
        advanceUntilIdle()
        vm.start()
        advanceUntilIdle()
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
    fun `a session that expired after a talk shows its recap`() = runTest {
        speech.say("Hallo")
        speech.say("Noch da")
        conversations.turnResults += Try.success(PartnerReply("Na?"))
        conversations.turnResults += Try.failure(DomainError.Network.ServerError(410))
        conversations.endResult = Try.success(ConversationRecap("Good chat", emptyList(), emptyList()))

        val vm = startedViewModel()

        assertEquals("Good chat", assertIs<ConversationPhase.Recap>(vm.currentState.phase).recap?.summary)
    }

    @Test
    fun `pausing while the partner thinks keeps the answer for later`() = runTest {
        speech.say("Guten Morgen")
        conversations.turnGate = CompletableDeferred()
        val vm = startedViewModel()
        vm.pause()
        advanceUntilIdle()
        assertEquals(TalkState.Paused, vm.currentState.talk)
        conversations.turnGate = null

        vm.resume()
        advanceUntilIdle()

        assertEquals(1, conversations.turns.distinct().size)
        assertEquals(listOf("Hallo!", "Guten Morgen", "Okay."), vm.currentState.lines.map { it.text })
    }

    @Test
    fun `hiding the app pauses and frees the model and continuing loads it again`() = runTest {
        val vm = startedViewModel()
        val released = speech.released

        vm.onAppHidden()
        advanceUntilIdle()
        assertEquals(TalkState.Paused, vm.currentState.talk)
        assertEquals(released + 1, speech.released)
        val prepared = speech.prepared

        vm.resume()
        advanceUntilIdle()

        assertEquals(prepared + 1, speech.prepared)
        assertEquals(TalkState.Listening, vm.currentState.talk)
        assertEquals(emptyList(), conversations.ended)
    }

    @Test
    fun `hiding the app keeps the choice a failed turn left on screen`() = runTest {
        speech.say("Hallo")
        conversations.turnResults += Try.failure(DomainError.Network.NoConnection)
        val vm = startedViewModel()

        vm.onAppHidden()
        advanceUntilIdle()

        assertEquals(TalkState.TurnFailed, vm.currentState.talk)
    }

    @Test
    fun `a microphone failure keeps the conversation and can be retried`() = runTest {
        speech.micFails = true
        val vm = startedViewModel()
        assertEquals(TalkState.MicrophoneFailed, vm.currentState.talk)

        vm.resume()
        advanceUntilIdle()

        assertEquals(TalkState.Listening, vm.currentState.talk)
        assertEquals(ConversationPhase.Talking, vm.currentState.phase)
    }

    @Test
    fun `leaving keeps a used conversation open and gives an unused one back`() = runTest {
        startedViewModel().close()
        advanceUntilIdle()
        assertEquals(listOf(1L), conversations.ended)

        speech.say("Hallo")
        startedViewModel().close()
        advanceUntilIdle()
        assertEquals(listOf(1L), conversations.ended)
    }

    private fun openConversation() = OpenConversation(
        sessionId = 9L,
        setup = ConversationSetup(Language.SPANISH, Language.ENGLISH, ConversationLevel.C1),
        opening = "¡Hola!",
        turns = listOf(PastTurn("Bien", PartnerReply("¿Y hoy?"))),
        turnsLeft = 12,
    )

    @Test
    fun `a conversation left open goes on with its lines and turns`() = runTest {
        conversations.open = openConversation()
        speech.say("Trabajo")
        val vm = viewModel()
        vm.open()
        advanceUntilIdle()
        assertEquals(9L, vm.currentState.resumable?.sessionId)

        vm.continueEarlier()
        advanceUntilIdle()

        assertEquals(emptyList(), conversations.starts)
        assertEquals(listOf("¡Hola!", "Bien", "¿Y hoy?", "Trabajo", "Okay."), vm.currentState.lines.map { it.text })
        assertEquals(listOf("¿Y hoy?" to "es", "Okay." to "es"), tts.spoken.map { it.first to it.second })
        assertEquals(12, vm.currentState.turnsLeft)
    }

    @Test
    fun `starting a new conversation ends the one left open`() = runTest {
        conversations.open = openConversation()

        val vm = startedViewModel()

        assertEquals(listOf(9L), conversations.ended)
        assertEquals(null, vm.currentState.resumable)
    }

    @Test
    fun `a recap that did not arrive can be asked for again`() = runTest {
        conversations.endResult = Try.failure(DomainError.Network.NoConnection)
        val vm = startedViewModel()
        vm.finish()
        advanceUntilIdle()
        assertEquals(ConversationPhase.RecapFailed, vm.currentState.phase)

        conversations.endResult = Try.success(ConversationRecap("Good chat", emptyList(), emptyList()))
        vm.finish()
        advanceUntilIdle()

        assertIs<ConversationPhase.Recap>(vm.currentState.phase)
        assertEquals(listOf(1L, 1L), conversations.ended)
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

    @Test
    fun `a conflict that is not a used-up block offers a plain retry`() = runTest {
        speech.say("Hallo")
        conversations.turnResults += Try.failure(DomainError.Network.ServerError(409))

        val vm = startedViewModel()

        assertEquals(TalkState.TurnFailed, vm.currentState.talk)
    }

    @Test
    fun `starting again after a lost connection asks for the same session`() = runTest {
        conversations.startResults += Try.failure(DomainError.Network.Timeout)
        val vm = startedViewModel()
        assertEquals(ConversationPhase.Failed(ConversationError.Network), vm.currentState.phase)

        reopenAndStart(vm)

        assertEquals(ConversationPhase.Talking, vm.currentState.phase)
        assertEquals(2, conversations.startIds.size)
        assertEquals(1, conversations.startIds.distinct().size)
    }

    @Test
    fun `leaving while the conversation starts and coming back asks for the same session`() = runTest {
        conversations.startGate = CompletableDeferred()
        val vm = startedViewModel()
        vm.close()
        advanceUntilIdle()
        conversations.startGate = null

        reopenAndStart(vm)

        assertEquals(ConversationPhase.Talking, vm.currentState.phase)
        assertEquals(1, conversations.startIds.distinct().size)
    }

    @Test
    fun `another setup after a lost start is a new session`() = runTest {
        conversations.startResults += Try.failure(DomainError.Network.Timeout)
        val vm = startedViewModel()

        vm.open()
        advanceUntilIdle()
        vm.setCorrections(!vm.currentState.options.corrections)
        vm.start()
        advanceUntilIdle()

        assertEquals(2, conversations.startIds.distinct().size)
    }

    @Test
    fun `a lost session the server closed meanwhile is replaced by a new one`() = runTest {
        conversations.startResults += Try.failure(DomainError.Network.Timeout)
        conversations.startResults += Try.failure(DomainError.Network.ServerError(410))
        val vm = startedViewModel()

        reopenAndStart(vm)

        assertEquals(ConversationPhase.Talking, vm.currentState.phase)
        assertEquals(3, conversations.startIds.size)
        assertEquals(2, conversations.startIds.distinct().size)
    }

    @Test
    fun `a conversation after a finished one is a new session`() = runTest {
        val vm = startedViewModel()

        reopenAndStart(vm)

        assertEquals(2, conversations.startIds.distinct().size)
    }

    @Test
    fun `a used-up block waits for the learner and keep talking resends the same turn with extend`() = runTest {
        speech.say("Noch einen Kaffee")
        conversations.turnResults += Try.failure(DomainError.Commerce.ConversationBlockUsedUp)
        conversations.turnResults += Try.success(PartnerReply("Gern!", turnsLeft = 19))

        val vm = startedViewModel()
        assertEquals(TalkState.BlockUsedUp, vm.currentState.talk)
        vm.resume() // a plain retry never buys a block
        advanceUntilIdle()
        assertEquals(1, conversations.turns.size)

        vm.keepTalking()
        advanceUntilIdle()

        assertEquals(conversations.turns[0], conversations.turns[1])
        assertEquals(listOf(conversations.turns[0].first), conversations.extended)
        assertEquals("Gern!", vm.currentState.lines.last().text)
        assertEquals(19, vm.currentState.turnsLeft)
    }

    @Test
    fun `without credits for the next block only ending is left`() = runTest {
        speech.say("Weiter")
        conversations.turnResults += Try.failure(DomainError.Commerce.ConversationBlockUsedUp)
        conversations.turnResults += Try.failure(DomainError.Commerce.InsufficientCredits)
        val vm = startedViewModel()

        vm.keepTalking()
        advanceUntilIdle()

        assertEquals(TalkState.OutOfCredits, vm.currentState.talk)
        assertEquals(ConversationPhase.Talking, vm.currentState.phase)
    }

    @Test
    fun `a balance below the block price keeps the conversation from starting`() = runTest {
        credits.serverBalance = creditBalance(
            allowanceRemaining = 0,
            bonusBalance = 2,
            costs = mapOf(CreditAction.CONVERSATION_BLOCK to 5),
        )

        val vm = startedViewModel()

        assertEquals(false, vm.currentState.canAffordBlock)
        assertEquals(false, vm.currentState.copy(modelsReady = false).offersDownload)
        assertEquals(true, vm.currentState.copy(modelsReady = false, download = 0.4f).offersDownload)
        assertEquals(ConversationPhase.Setup, vm.currentState.phase)
        assertEquals(emptyList(), conversations.starts)
    }

    @Test
    fun `the first conversation can start without credits`() = runTest {
        credits.serverBalance = creditBalance(
            allowanceRemaining = 0,
            bonusBalance = 0,
            costs = mapOf(CreditAction.CONVERSATION_BLOCK to 5),
        )
        conversations.memory = PartnerMemory(firstConversationFree = true)

        val vm = startedViewModel()

        assertEquals(true, vm.currentState.canAffordBlock)
        assertEquals(1, conversations.starts.size)
    }

    @Test
    fun `a refused start shows the out-of-credits error`() = runTest {
        conversations.startResult = Try.failure(DomainError.Commerce.InsufficientCredits)

        val vm = startedViewModel()

        assertEquals(ConversationPhase.Failed(ConversationError.NoCredits), vm.currentState.phase)
    }

    @Test
    fun `report sends the partners line to support and keeps the conversation going`() = runTest {
        val vm = startedViewModel()
        val talk = vm.currentState.talk

        vm.report(AiAnswerKind.PartnerReply, "Hallo!")
        advanceUntilIdle()

        assertEquals(listOf("[Report] Partner reply\n\nHallo!"), support.sent)
        assertEquals(talk, vm.currentState.talk)
    }
}
