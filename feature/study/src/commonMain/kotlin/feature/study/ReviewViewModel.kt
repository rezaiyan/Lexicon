package feature.study

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.getOrNull
import core.common.onFailure
import core.common.onSuccess
import domain.analytics.model.ReviewEventParams
import domain.analytics.usecase.EndStudySessionUseCase
import domain.analytics.usecase.RecordReviewEventUseCase
import domain.analytics.usecase.StartStudySessionUseCase
import domain.notifications.usecase.ReportRescueCompletedUseCase
import domain.settings.usecase.ObserveSpeechRateUseCase
import domain.settings.usecase.SetTtsSpeechRateUseCase
import domain.streak.usecase.RecordStreakActivityUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import domain.word.model.ReviewSource
import domain.word.model.ReviewWordResult
import domain.word.model.Word
import domain.study.usecase.GenerateSessionIdUseCase
import domain.study.usecase.ResolveCardLanguageUseCase
import domain.word.usecase.DeleteWordUseCase
import domain.word.usecase.FlushReviewSyncQueueUseCase
import domain.word.usecase.GetNextDueDateUseCase
import domain.word.usecase.LoadReviewQueueUseCase
import domain.word.usecase.ReviewWordUseCase
import domain.word.usecase.UpdateWordUseCase
import domain.word.usecase.AddExampleSentenceUseCase
import domain.credits.usecase.ObserveCreditsUseCase
import domain.credits.model.CreditAction
import domain.word.model.AnswerCheck
import core.error.DomainError
import feature.study.model.ReviewError
import feature.study.model.ReviewType
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Clock

@Suppress(
    "TooManyFunctions",   // each public method is a distinct event-sink entry point required by the screen
    "LongParameterList",  // all parameters are mandatory use-case dependencies injected by Koin
)
class ReviewViewModel(
    private val loadQueueUseCase: LoadReviewQueueUseCase,
    private val reviewWordUseCase: ReviewWordUseCase,
    private val flushReviewSyncQueueUseCase: FlushReviewSyncQueueUseCase,
    private val updateWordUseCase: UpdateWordUseCase,
    private val deleteWordUseCase: DeleteWordUseCase,
    private val startSessionUseCase: StartStudySessionUseCase,
    private val endSessionUseCase: EndStudySessionUseCase,
    private val recordEventUseCase: RecordReviewEventUseCase,
    private val recordStreakUseCase: RecordStreakActivityUseCase,
    private val speakWordUseCase: SpeakWordUseCase,
    private val stopSpeakingUseCase: StopSpeakingUseCase,
    observeTtsState: ObserveTtsStateUseCase,
    observeSpeechRate: ObserveSpeechRateUseCase,
    private val setSpeechRateUseCase: SetTtsSpeechRateUseCase,
    private val analyticsTracker: IAnalyticsTracker,
    private val generateSessionIdUseCase: GenerateSessionIdUseCase,
    private val resolveCardLanguageUseCase: ResolveCardLanguageUseCase,
    private val getNextDueDateUseCase: GetNextDueDateUseCase,
    private val reportRescueCompletedUseCase: ReportRescueCompletedUseCase,
    private val cardUseCases: ReviewCardUseCases,
) : BaseViewModel<ReviewViewModelState, ReviewEffect>() {

    override fun initialState() = ReviewViewModelState()

    // ---------------------------------------------------------------------------
    // Private session state — immutable copy pattern, not a mutable manager
    // ---------------------------------------------------------------------------

    private data class SessionContext(
        val sessionId: String,
        val reviewType: String,
        val startedAt: Long,
        /** Set when the session is a comeback rescue from a push. */
        val rescue: ReviewSource.ComebackRescue? = null,
        val reviewed: Int = 0,
        val correct: Int = 0,
        val incorrect: Int = 0,
    ) {
        fun withReview(wasCorrect: Boolean) = copy(
            reviewed = reviewed + 1,
            correct = if (wasCorrect) correct + 1 else correct,
            incorrect = if (!wasCorrect) incorrect + 1 else incorrect,
        )

        fun toEndParams(now: Long, completedNormally: Boolean) = EndStudySessionUseCase.Params(
            sessionId = sessionId,
            endedAt = now,
            durationMs = now - startedAt,
            totalCards = reviewed,
            correctCount = correct,
            incorrectCount = incorrect,
            completedNormally = completedNormally,
        )
    }

    private var sessionContext: SessionContext? = null

    /** What the current session was loaded from, so "Keep going" can load the next batch. */
    private var source: ReviewSource? = null
    private var cardShownTimestamp: Long = 0L
    private var ttsJob: Job? = null

    init {
        observeTtsState(Unit)
            .onEach { state -> updateState { copy(ttsState = state) } }
            .catch { }
            .launchIn(viewModelScope)

        observeSpeechRate(Unit)
            .onEach { rate -> updateState { copy(speechRate = rate) } }
            .catch { }
            .launchIn(viewModelScope)

        cardUseCases.observeCredits()
            .onEach { credits -> updateState { copy(exampleCost = credits?.costOf(CreditAction.EXAMPLE_SENTENCE)) } }
            .catch { }
            .launchIn(viewModelScope)
    }

    // ---------------------------------------------------------------------------
    // Public event-sink API
    // ---------------------------------------------------------------------------

    fun startSession(source: ReviewSource) {
        this.source = source
        viewModelScope.launch {
            updateState { copy(review = ReviewState.Loading) }
            flushReviewSyncQueueUseCase() // Retry any pending syncs from prior sessions (best-effort)
            loadQueueUseCase(source)
                .onSuccess { words ->
                    if (words.isEmpty()) {
                        val nextDueAt = getNextDueDateUseCase(Unit).getOrNull()
                        updateState { copy(review = ReviewState.Empty(nextDueAt)) }
                        return@onSuccess
                    }
                    val startedAt = Clock.System.now().toEpochMilliseconds()
                    val sessionId = generateSessionIdUseCase()
                    val sessionType = source.sessionTypeLabel
                    sessionContext = SessionContext(
                        sessionId, sessionType, startedAt, rescue = source as? ReviewSource.ComebackRescue,
                    )
                    startSessionUseCase(StartStudySessionUseCase.Params(sessionId, sessionType))
                    analyticsTracker.logReviewSessionStart(cardCount = words.size)
                    val reviewType = source.toReviewType()
                    val meetFrom = ReviewState.Active.meetStart(words).takeIf { reviewType == ReviewType.REVIEW }
                    updateState {
                        copy(
                            review = ReviewState.Active(
                                words = words,
                                reviewType = reviewType,
                                meetFrom = meetFrom,
                                isMeeting = meetFrom == 0,
                            )
                        )
                    }
                    cardShownTimestamp = Clock.System.now().toEpochMilliseconds()
                    autoPlayIfEnabled()
                }
                .onFailure { error ->
                    updateState { copy(review = ReviewState.Error(error.toReviewError(), source)) }
                }
        }
    }

    fun reviewWord(quality: Int) {
        val active = currentState.review as? ReviewState.Active ?: return
        val responseTime = Clock.System.now().toEpochMilliseconds() - cardShownTimestamp
        val wasCorrect = quality >= 1
        viewModelScope.launch {
            reviewWordUseCase(active.currentWord, quality)
                .onSuccess { result ->
                    val newKnown = if (wasCorrect) active.knownCount + 1 else active.knownCount
                    val newUnknown = if (!wasCorrect) active.unknownCount + 1 else active.unknownCount
                    val newMissed = if (!wasCorrect) active.missedWords + active.currentWord else active.missedWords
                    sessionContext = sessionContext?.withReview(wasCorrect)
                    buildEventParams(result, quality, responseTime)?.let { recordEventUseCase(it) }
                    if (result.wasMastered) analyticsTracker.logWordMastered(level = 6)
                    analyticsTracker.logWordReviewed(
                        rating = quality,
                        wordLevel = result.previousLevel,
                        wasCorrect = wasCorrect,
                    )
                    val updatedWords = active.words.map {
                        if (it.id == result.updatedWord.id) result.updatedWord else it
                    }
                    updateState {
                        copy(
                            review = active.copy(
                                words = updatedWords,
                                knownCount = newKnown,
                                unknownCount = newUnknown,
                                missedWords = newMissed,
                            )
                        )
                    }
                    advanceOrComplete(newKnown, newUnknown)
                }
                .onFailure { error ->
                    analyticsTracker.logNonFatalError(
                        message = "Word review failed",
                        additionalInfo = mapOf("error" to (error.message ?: "unknown")),
                    )
                    advanceOrComplete(active.knownCount, active.unknownCount)
                }
        }
    }

    /** Next new word to meet; after the last one, back to the first for the quiz. */
    fun meetNext() {
        val active = currentState.review as? ReviewState.Active ?: return
        if (!active.isMeeting) return
        val first = active.meetFrom ?: 0
        updateActiveState {
            if (isLastCard) {
                copy(currentIndex = first, isMeeting = false, meetFrom = null, isFlipped = false)
            } else {
                copy(currentIndex = currentIndex + 1)
            }
        }
        cardShownTimestamp = Clock.System.now().toEpochMilliseconds()
        autoPlayIfEnabled()
    }

    fun flipCard() {
        updateActiveState { copy(isFlipped = !isFlipped) }
    }

    /** Shows the answer field on the front of the card on screen. */
    fun startTyping() = updateActiveState { copy(typed = TypedAnswer(currentWord.id)) }

    fun typeAnswer(text: String) = updateActiveState {
        copy(typed = TypedAnswer(currentWord.id, text.take(MAX_TYPED_ANSWER)))
    }

    /** Checks what was typed against the translation and turns the card to show how it went. */
    fun checkAnswer() {
        val active = currentState.review as? ReviewState.Active ?: return
        val typed = active.currentTyped?.takeIf { it.text.isNotBlank() } ?: return
        val correct = AnswerCheck.matches(typed.text, active.currentWord.translation)
        analyticsTracker.logEvent("review_typed_answer", mapOf("correct" to correct.toString()))
        updateActiveState { copy(typed = typed.copy(correct = correct), isFlipped = true) }
    }

    /** Writes an example sentence for the card on screen (a credit) and saves it as the word's note. */
    fun addExample() {
        val active = currentState.review as? ReviewState.Active ?: return
        val word = active.currentWord
        if (word.description.isNotBlank() || active.currentExample?.status == CardExample.Status.Loading) return
        updateActiveState { copy(example = CardExample(word.id, CardExample.Status.Loading)) }
        viewModelScope.launch {
            cardUseCases.addExample(word)
                .onSuccess { updated ->
                    analyticsTracker.logEvent("review_example_added")
                    updateActiveState {
                        copy(words = words.map { if (it.id == updated.id) updated else it }, example = null)
                    }
                }
                .onFailure { error ->
                    val status = if (error is DomainError.Commerce.InsufficientCredits) {
                        CardExample.Status.NoCredits
                    } else {
                        CardExample.Status.Failed
                    }
                    updateActiveState { copy(example = CardExample(word.id, status)) }
                }
        }
    }

    fun navigateBack() {
        updateActiveState {
            if (currentIndex > 0) copy(currentIndex = currentIndex - 1, isFlipped = false) else this
        }
    }

    fun navigateForward() {
        updateActiveState {
            if (currentIndex < words.size - 1) copy(currentIndex = currentIndex + 1, isFlipped = false) else this
        }
    }

    fun updateWord(word: Word) {
        viewModelScope.launch {
            updateWordUseCase(word)
                .onSuccess { updatedWord ->
                    updateActiveState {
                        copy(words = words.map { if (it.id == updatedWord.id) updatedWord else it })
                    }
                    analyticsTracker.logEvent("word_updated_in_review")
                }
                .onFailure { error ->
                    analyticsTracker.logNonFatalError(
                        message = "Word update failed in review",
                        additionalInfo = mapOf("error" to (error.message ?: "unknown")),
                    )
                }
        }
    }

    fun deleteWord(wordId: Int) {
        viewModelScope.launch {
            deleteWordUseCase(wordId)
                .onSuccess {
                    val active = currentState.review as? ReviewState.Active ?: return@onSuccess
                    val updatedWords = active.words.filterNot { it.id == wordId }
                    if (updatedWords.isEmpty()) {
                        completeSession(active.knownCount, active.unknownCount)
                    } else {
                        val safeIndex = active.currentIndex.coerceAtMost(updatedWords.size - 1)
                        updateState {
                            copy(
                                review = active.copy(
                                    words = updatedWords,
                                    currentIndex = safeIndex,
                                    isFlipped = false,
                                )
                            )
                        }
                    }
                    analyticsTracker.logEvent("word_deleted_in_review")
                }
                .onFailure { error ->
                    analyticsTracker.logNonFatalError(
                        message = "Word deletion failed in review",
                        additionalInfo = mapOf("error" to (error.message ?: "unknown")),
                    )
                }
        }
    }

    fun speakWord(text: String, languageCode: String) {
        val words = (currentState.review as? ReviewState.Active)?.words ?: emptyList()
        ttsJob?.cancel()
        ttsJob = viewModelScope.launch {
            stopSpeakingUseCase()
            speakWordUseCase(text, resolveCardLanguageUseCase(text, languageCode, words))
        }
    }

    fun setAutoPlay(enabled: Boolean) {
        updateActiveState { copy(isAutoPlayEnabled = enabled) }
        if (enabled) {
            val active = currentState.review as? ReviewState.Active ?: return
            speakWord(active.currentWord.originalWord, active.currentWord.targetLanguage.code)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { setSpeechRateUseCase(rate) }
    }

    fun abandonSession() {
        val ctx = sessionContext ?: return
        viewModelScope.launch {
            endSessionInternal(ctx, completedNormally = false)
            flushReviewSyncQueueUseCase() // Sync words reviewed before abandoning
        }
        updateState { copy(review = ReviewState.Idle) }
    }

    /** "Keep going": another session from the same source, while more cards are due. */
    fun keepGoing() {
        val next = source?.continuation() ?: return
        if ((currentState.review as? ReviewState.Completed)?.moreDue?.takeIf { it > 0 } == null) return
        analyticsTracker.logEvent("review_keep_going")
        startSession(next)
    }

    fun acknowledgeCompletion() {
        emitEffect(ReviewEffect.SessionComplete)
        updateState { copy(review = ReviewState.Idle) }
    }

    override fun onCleared() {
        super.onCleared()
        ttsJob?.cancel()
        val ctx = sessionContext ?: return
        viewModelScope.launch(NonCancellable) {
            stopSpeakingUseCase()
            endSessionInternal(ctx, completedNormally = false)
        }
    }

    // ---------------------------------------------------------------------------
    // Private suspend helpers
    // ---------------------------------------------------------------------------

    private suspend fun advanceOrComplete(knownCount: Int, unknownCount: Int) {
        val active = currentState.review as? ReviewState.Active ?: return
        if (active.isLastCard) {
            completeSession(knownCount, unknownCount)
        } else {
            val next = active.currentIndex + 1
            updateState {
                copy(
                    review = active.copy(
                        currentIndex = next,
                        isFlipped = false,
                        isMeeting = next == active.meetFrom,
                    )
                )
            }
            cardShownTimestamp = Clock.System.now().toEpochMilliseconds()
            autoPlayIfEnabled()
        }
    }

    private suspend fun completeSession(knownCount: Int, unknownCount: Int) {
        val ctx = sessionContext ?: return
        val missedWords = (currentState.review as? ReviewState.Active)?.missedWords ?: emptyList()
        endSessionInternal(ctx, completedNormally = true)
        flushReviewSyncQueueUseCase() // Batch sync all reviewed words; failure keeps them queued for retry
        var newStreak: Int? = null
        if (ctx.reviewed > 0) {
            recordStreakUseCase(ctx.reviewed)
                .onSuccess {
                    newStreak = it.currentStreak
                    analyticsTracker.logStreakUpdated(days = it.currentStreak, isNewRecord = false)
                }
        }
        val outro = ctx.rescue?.let { if (unknownCount == 0) it.outroWin else it.outroSoft }
        val moreDue = source?.continuation()?.let { loadQueueUseCase(it).getOrNull()?.size } ?: 0
        updateState {
            copy(review = ReviewState.Completed(knownCount, unknownCount, missedWords, newStreak, outro, moreDue))
        }
        // After the state change so a slow network never holds the last card on screen. Best-effort:
        // a lost report only undercounts finished rescues in the funnel.
        ctx.rescue?.let { rescue -> viewModelScope.launch { reportRescueCompletedUseCase(rescue.rescueId) } }
    }

    private suspend fun endSessionInternal(ctx: SessionContext, completedNormally: Boolean) {
        val now = Clock.System.now().toEpochMilliseconds()
        endSessionUseCase(ctx.toEndParams(now, completedNormally))
        analyticsTracker.logReviewSessionComplete(
            cardsReviewed = ctx.reviewed,
            durationMs = now - ctx.startedAt,
            perfectCount = ctx.correct,
        )
        sessionContext = null
    }

    // ---------------------------------------------------------------------------
    // Private non-suspend helpers
    // ---------------------------------------------------------------------------

    private fun updateActiveState(reducer: ReviewState.Active.() -> ReviewState.Active) {
        val active = currentState.review as? ReviewState.Active ?: return
        updateState { copy(review = active.reducer()) }
    }

    private fun autoPlayIfEnabled() {
        val active = currentState.review as? ReviewState.Active ?: return
        if (!active.isAutoPlayEnabled) return
        speakWord(active.currentWord.originalWord, active.currentWord.targetLanguage.code)
    }

    private fun buildEventParams(
        result: ReviewWordResult,
        quality: Int,
        responseTimeMs: Long,
    ): ReviewEventParams? {
        val ctx = sessionContext ?: return null
        return ReviewEventParams(
            sessionId = ctx.sessionId,
            wordId = result.updatedWord.id,
            wordText = result.updatedWord.originalWord,
            wordTranslation = result.updatedWord.translation,
            sourceLanguage = result.updatedWord.sourceLanguage.code,
            targetLanguage = result.updatedWord.targetLanguage.code,
            rating = quality,
            previousLevel = result.previousLevel,
            newLevel = result.newLevel,
            responseTimeMs = responseTimeMs,
            reviewedAt = Clock.System.now().toEpochMilliseconds(),
        )
    }

    private fun ReviewSource.toReviewType() = when (this) {
        is ReviewSource.DueCards, is ReviewSource.FirstSession, is ReviewSource.ByTag, is ReviewSource.ByWords,
        is ReviewSource.ComebackRescue -> ReviewType.REVIEW
        is ReviewSource.ByStage, is ReviewSource.ByStageAndTag -> ReviewType.BROWSE
    }

    private fun Throwable.toReviewError(): ReviewError = when {
        message?.contains("timeout", ignoreCase = true) == true ||
        message?.contains("connect", ignoreCase = true) == true ||
        message?.contains("network", ignoreCase = true) == true -> ReviewError.Network
        else -> ReviewError.Unknown(message ?: "Unknown error")
    }
}

/** What the review card can do beyond rating: write an example sentence, priced from the balance. */
class ReviewCardUseCases(
    val addExample: AddExampleSentenceUseCase,
    val observeCredits: ObserveCreditsUseCase,
)

/** Long enough for any translation; stops a pasted essay. */
private const val MAX_TYPED_ANSWER = 120

/** What "Keep going" continues with after a session from this source; null when it doesn't apply. */
private fun ReviewSource.continuation(): ReviewSource? = when (this) {
    ReviewSource.FirstSession -> ReviewSource.DueCards
    is ReviewSource.DueCards, is ReviewSource.ByTag -> this
    else -> null
}
