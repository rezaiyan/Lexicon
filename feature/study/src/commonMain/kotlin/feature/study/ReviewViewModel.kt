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
import domain.word.model.CardKind
import domain.word.model.LearningStage
import domain.word.model.ReviewRound
import domain.word.usecase.UndoReviewUseCase
import domain.word.usecase.GetReviewRoundUseCase
import domain.tts.usecase.HasVoiceUseCase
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

    /** Auto-play carries over from one round to the next. */
    private var autoPlay = false
    private var cardShownTimestamp: Long = 0L
    private var ttsJob: Job? = null

    /** The last rating, held back from the study history until it can no longer be taken back. */
    private data class PendingReview(val before: Word, val index: Int, val quality: Int, val event: ReviewEventParams)

    private var pendingReview: PendingReview? = null

    /** Set while a rating is being saved or taken back, so a double tap can't rate twice. */
    private var isRating = false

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

    fun startSession(source: ReviewSource) = startSession(source, previousRound = null, autoPlay = false)

    private fun startSession(source: ReviewSource, previousRound: ReviewRound?, autoPlay: Boolean) {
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
                    val kinds = if (reviewType == ReviewType.REVIEW) pickKinds(words) else emptyMap()
                    val round = if (source == ReviewSource.DueCards) {
                        cardUseCases.getRound(previousRound).getOrNull()
                    } else {
                        null
                    }
                    updateState {
                        copy(
                            review = ReviewState.Active(
                                words = words,
                                reviewType = reviewType,
                                isAutoPlayEnabled = autoPlay,
                                kinds = kinds,
                                round = round,
                                meetFrom = meetFrom,
                                isMeeting = meetFrom == 0,
                            )
                        )
                    }
                    onCardShown()
                }
                .onFailure { error ->
                    updateState { copy(review = ReviewState.Error(error.toReviewError(), source)) }
                }
        }
    }

    fun reviewWord(quality: Int) {
        val active = currentState.review as? ReviewState.Active ?: return
        if (isRating) return
        isRating = true
        val responseTime = Clock.System.now().toEpochMilliseconds() - cardShownTimestamp
        val wasCorrect = quality >= 1
        viewModelScope.launch {
            commitPendingReview()
            reviewWordUseCase(active.currentWord, quality)
                .onSuccess { result ->
                    pendingReview = buildEventParams(result, quality, responseTime)
                        ?.let { PendingReview(active.currentWord, active.currentIndex, quality, it) }
                    updateActiveState {
                        copy(
                            words = words.replacing(result.updatedWord),
                            results = results + ReviewedWord(result.updatedWord, result.previousLevel, wasCorrect),
                            canUndo = true,
                        )
                    }
                }
                .onFailure { error ->
                    analyticsTracker.logNonFatalError(
                        message = "Word review failed",
                        additionalInfo = mapOf("error" to (error.message ?: "unknown")),
                    )
                    updateActiveState { copy(canUndo = false) }
                }
            advanceOrComplete()
        }.invokeOnCompletion { isRating = false }
    }

    /** Takes back the last rating: the word is as before and its card is on screen again, turned. */
    fun undoReview() {
        val pending = pendingReview ?: return
        if (isRating) return
        isRating = true
        pendingReview = null
        ttsJob?.cancel()
        viewModelScope.launch {
            stopSpeakingUseCase()
            cardUseCases.undoReview(pending.before)
                .onSuccess {
                    analyticsTracker.logEvent("review_undo")
                    updateActiveState {
                        copy(
                            words = words.replacing(pending.before),
                            currentIndex = pending.index,
                            isFlipped = true,
                            isMeeting = false,
                            results = results.dropLast(1),
                            canUndo = false,
                        )
                    }
                }
                .onFailure { pendingReview = pending }
        }.invokeOnCompletion { isRating = false }
    }

    /** "Can't listen now": the rest of this round shows its words instead of only saying them. */
    fun skipListening() {
        ttsJob?.cancel()
        viewModelScope.launch { stopSpeakingUseCase() }
        updateActiveState { copy(kinds = kinds.filterValues { it != CardKind.Listen }) }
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
        onCardShown()
    }

    fun flipCard() {
        updateActiveState { copy(isFlipped = !isFlipped) }
        val active = currentState.review as? ReviewState.Active ?: return
        // A gap card can't say its word before the answer is out.
        if (active.isFlipped && active.currentKind == CardKind.Gap && active.isAutoPlayEnabled) speakCurrentWord()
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
                        copy(words = words.replacing(updated), example = null)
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
                        copy(words = words.replacing(updatedWord))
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
                    commitPendingReview()
                    val active = currentState.review as? ReviewState.Active ?: return@onSuccess
                    val updatedWords = active.words.filterNot { it.id == wordId }
                    if (updatedWords.isEmpty()) {
                        completeSession()
                    } else {
                        val safeIndex = active.currentIndex.coerceAtMost(updatedWords.size - 1)
                        updateState {
                            copy(
                                review = active.copy(
                                    words = updatedWords,
                                    currentIndex = safeIndex,
                                    isFlipped = false,
                                    canUndo = false,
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
        val active = currentState.review as? ReviewState.Active ?: return
        if (enabled && (active.currentKind != CardKind.Gap || active.isFlipped)) speakCurrentWord()
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { setSpeechRateUseCase(rate) }
    }

    fun abandonSession() {
        if (sessionContext == null) return
        viewModelScope.launch {
            endSessionInternal(completedNormally = false)
            flushReviewSyncQueueUseCase() // Sync words reviewed before abandoning
        }
        updateState { copy(review = ReviewState.Idle) }
    }

    /** "Keep going": another session from the same source, while more cards are due. */
    fun keepGoing() {
        val next = source?.continuation() ?: return
        val completed = (currentState.review as? ReviewState.Completed)?.takeIf { it.moreDue > 0 } ?: return
        analyticsTracker.logEvent("review_keep_going")
        startSession(next, previousRound = completed.round, autoPlay = autoPlay)
    }

    /** One more go at the words that didn't come back this round. */
    fun reviewMissed() {
        val missed = (currentState.review as? ReviewState.Completed)?.missed?.takeIf { it.isNotEmpty() } ?: return
        analyticsTracker.logEvent("review_missed_again")
        startSession(
            ReviewSource.ByWords(missed.map { it.word.id.toLong() }), previousRound = null, autoPlay = autoPlay,
        )
    }

    fun acknowledgeCompletion() {
        val wentWell = (currentState.review as? ReviewState.Completed)?.wentWell == true
        emitEffect(ReviewEffect.SessionComplete(wentWell))
        updateState { copy(review = ReviewState.Idle) }
    }

    override fun onCleared() {
        super.onCleared()
        ttsJob?.cancel()
        if (sessionContext == null) return
        viewModelScope.launch(NonCancellable) {
            stopSpeakingUseCase()
            endSessionInternal(completedNormally = false)
        }
    }

    // ---------------------------------------------------------------------------
    // Private suspend helpers
    // ---------------------------------------------------------------------------

    private suspend fun advanceOrComplete() {
        val active = currentState.review as? ReviewState.Active ?: return
        if (active.isLastCard) {
            completeSession()
        } else {
            val next = active.currentIndex + 1
            updateActiveState { copy(currentIndex = next, isFlipped = false, isMeeting = next == meetFrom) }
            onCardShown()
        }
    }

    /** The last rating stands: it goes into the study history. */
    private suspend fun commitPendingReview() {
        val pending = pendingReview ?: return
        pendingReview = null
        val wasCorrect = pending.quality >= 1
        sessionContext = sessionContext?.withReview(wasCorrect)
        recordEventUseCase(pending.event)
        val top = LearningStage.MAX_LEVEL
        if (pending.event.newLevel == top && pending.event.previousLevel < top) {
            analyticsTracker.logWordMastered(level = top)
        }
        analyticsTracker.logWordReviewed(
            rating = pending.quality,
            wordLevel = pending.event.previousLevel,
            wasCorrect = wasCorrect,
        )
    }

    private suspend fun completeSession() {
        val active = currentState.review as? ReviewState.Active ?: return
        val ctx = endSessionInternal(completedNormally = true) ?: return
        var newStreak: Int? = null
        if (ctx.reviewed > 0) {
            recordStreakUseCase(ctx.reviewed)
                .onSuccess {
                    newStreak = it.currentStreak
                    analyticsTracker.logStreakUpdated(days = it.currentStreak, isNewRecord = false)
                }
        }
        val outro = ctx.rescue?.let { if (ctx.incorrect == 0) it.outroWin else it.outroSoft }
        val moreDue = source?.continuation()?.let { loadQueueUseCase(it).getOrNull()?.size } ?: 0
        autoPlay = active.isAutoPlayEnabled
        updateState {
            copy(review = ReviewState.Completed(active.results, active.round, newStreak, outro, moreDue))
        }
        // After the state change so a slow network never holds the last card on screen. Unsent reviews
        // stay queued for the next session; a lost rescue report only undercounts the funnel.
        viewModelScope.launch {
            flushReviewSyncQueueUseCase()
            ctx.rescue?.let { reportRescueCompletedUseCase(it.rescueId) }
        }
    }

    /** Closes the session with everything rated in it; null when none is open. */
    private suspend fun endSessionInternal(completedNormally: Boolean): SessionContext? {
        commitPendingReview()
        val ctx = sessionContext ?: return null
        sessionContext = null
        val now = Clock.System.now().toEpochMilliseconds()
        endSessionUseCase(ctx.toEndParams(now, completedNormally))
        analyticsTracker.logReviewSessionComplete(
            cardsReviewed = ctx.reviewed,
            durationMs = now - ctx.startedAt,
            perfectCount = ctx.correct,
        )
        return ctx
    }

    /** Asks only for voices that are already on the device, so a review never starts a download by itself. */
    private suspend fun pickKinds(words: List<Word>): Map<Int, CardKind> {
        val spoken = words.map { it.targetLanguage.code }.distinct()
            .filter { cardUseCases.hasVoice(it).getOrNull() == true }
        return words.withIndex().associate { (index, word) ->
            word.id to CardKind.pick(word, index, canListen = word.targetLanguage.code in spoken)
        }
    }

    // ---------------------------------------------------------------------------
    // Private non-suspend helpers
    // ---------------------------------------------------------------------------

    private fun updateActiveState(reducer: ReviewState.Active.() -> ReviewState.Active) {
        val active = currentState.review as? ReviewState.Active ?: return
        updateState { copy(review = active.reducer()) }
    }

    /** A new card is on screen: its clock starts, and it is said aloud when it asks by ear or auto-play is on. */
    private fun onCardShown() {
        cardShownTimestamp = Clock.System.now().toEpochMilliseconds()
        val active = currentState.review as? ReviewState.Active ?: return
        when (active.currentKind.takeUnless { active.isMeeting }) {
            CardKind.Listen -> speakCurrentWord()
            CardKind.Gap -> Unit
            else -> if (active.isAutoPlayEnabled) speakCurrentWord()
        }
    }

    private fun speakCurrentWord() {
        val word = (currentState.review as? ReviewState.Active)?.currentWord ?: return
        speakWord(word.originalWord, word.targetLanguage.code)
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

/** What the review card needs beyond rating: an example sentence, undo, how to ask, and its place in the day. */
class ReviewCardUseCases(
    val addExample: AddExampleSentenceUseCase,
    val observeCredits: ObserveCreditsUseCase,
    val undoReview: UndoReviewUseCase,
    val hasVoice: HasVoiceUseCase,
    val getRound: GetReviewRoundUseCase,
)

private fun List<Word>.replacing(word: Word): List<Word> = map { if (it.id == word.id) word else it }

/** Long enough for any translation; stops a pasted essay. */
private const val MAX_TYPED_ANSWER = 120

/** What "Keep going" continues with after a session from this source; null when it doesn't apply. */
private fun ReviewSource.continuation(): ReviewSource? = when (this) {
    ReviewSource.FirstSession -> ReviewSource.DueCards
    is ReviewSource.DueCards, is ReviewSource.ByTag -> this
    else -> null
}
