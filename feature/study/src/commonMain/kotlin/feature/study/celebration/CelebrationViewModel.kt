package feature.study.celebration

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.getOrNull
import domain.analytics.model.WeeklyReport
import domain.celebration.model.CelebrationPrefs
import domain.celebration.model.RatingMoment
import domain.celebration.usecase.CountKnownWordsUseCase
import domain.celebration.usecase.GetWeeklyRecapUseCase
import domain.celebration.usecase.MarkRecapSeenUseCase
import domain.celebration.usecase.ObserveCelebrationPrefsUseCase
import domain.celebration.usecase.PassMilestoneUseCase
import domain.widget.usecase.GetDailyWidgetDataUseCase
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class CelebrationUseCases(
    val observePrefs: ObserveCelebrationPrefsUseCase,
    val countKnownWords: CountKnownWordsUseCase,
    val passMilestone: PassMilestoneUseCase,
    val getWeeklyRecap: GetWeeklyRecapUseCase,
    val markRecapSeen: MarkRecapSeenUseCase,
)

/** @param recap this week's recap while it waits on Today; null when there is nothing to offer. */
data class CelebrationState(val recap: WeeklyReport? = null)

sealed interface CelebrationEffect {
    /** A review closed and its result is worked out; [milestone] is the number of known words it reached, if any. */
    data class ReviewSettled(val milestone: Int?) : CelebrationEffect
    data class ShowRecap(val report: WeeklyReport) : CelebrationEffect
}

/** Looks back at the right moments: a milestone after the review that reached it, the week on Sunday. */
class CelebrationViewModel(
    private val useCases: CelebrationUseCases,
    private val refreshWidget: GetDailyWidgetDataUseCase,
    private val analyticsTracker: IAnalyticsTracker,
) : BaseViewModel<CelebrationState, CelebrationEffect>() {

    override fun initialState() = CelebrationState()

    private var prefs = CelebrationPrefs()

    /** Known words when the running review started; words synced from another device before it don't count. */
    private var knownBefore: Int? = null

    /** Of the last review, until [takeRatingWin] used them. */
    private var reviewWentWell = false
    private var reachedMilestone: Int? = null

    init {
        viewModelScope.launch {
            useCases.observePrefs(Unit).catch { emit(CelebrationPrefs()) }.collect {
                prefs = it
                offerRecap()
            }
        }
    }

    fun onReviewOpened() {
        viewModelScope.launch { knownBefore = useCases.countKnownWords(Unit).getOrNull() }
    }

    /** @param wentWell false for a round that was left early. */
    fun onReviewClosed(wentWell: Boolean = false) {
        reviewWentWell = wentWell
        reachedMilestone = null
        viewModelScope.launch {
            val before = knownBefore
            val now = useCases.countKnownWords(Unit).getOrNull()
            val milestone = if (before == null || now == null) {
                null
            } else {
                useCases.passMilestone(PassMilestoneUseCase.Params(before, now)).getOrNull()
            }
            reachedMilestone = milestone
            milestone?.let { log("milestone_reached", "words" to it.toString()) }
            emitEffect(CelebrationEffect.ReviewSettled(milestone))
            // Best effort: the widget shows the next word of the plan
            refreshWidget(Unit)
            offerRecap()
        }
    }

    /**
     * Whether the review that just closed, and its celebrations, are worth asking for a store rating.
     * True once at most. [finishedStreak] is set when that review also finished the day.
     */
    fun takeRatingWin(finishedStreak: Int?): Boolean {
        val isDue = RatingMoment.isDue(reviewWentWell, reachedMilestone, finishedStreak)
        reviewWentWell = false
        reachedMilestone = null
        if (isDue) log("rating_requested", "streak" to finishedStreak.toString())
        return isDue
    }

    /** The learner went on to something else, such as the premium page: no question on top of it. */
    fun dropRatingWin() {
        reviewWentWell = false
    }

    /** From the card on Today. */
    fun openRecap() {
        currentState.recap?.let(::show)
    }

    /** From the Sunday push, on any day and even with the card switched off: it was asked for. */
    fun openRecapFromPush() {
        viewModelScope.launch {
            useCases.getWeeklyRecap(Unit).getOrNull()?.takeIf { it.cardsReviewed > 0 }?.let(::show)
        }
    }

    fun dismissRecap() {
        currentState.recap?.let(::markSeen)
    }

    fun onShared(what: String) = log("celebration_shared", "what" to what)

    private fun show(report: WeeklyReport) {
        markSeen(report)
        log("weekly_recap_opened", "known" to report.wordsMastered.toString())
        emitEffect(CelebrationEffect.ShowRecap(report))
    }

    private fun markSeen(report: WeeklyReport) {
        updateState { copy(recap = null) }
        viewModelScope.launch { useCases.markRecapSeen(report.weekStartDate) }
    }

    private suspend fun offerRecap() {
        val week = useCases.getWeeklyRecap.offeredWeek()?.takeIf { prefs.enabled && prefs.recapSeenWeek != it }
        val report = week?.let { useCases.getWeeklyRecap(Unit).getOrNull() }
            // A server that doesn't know which day it is here may answer with another week
            ?.takeIf { it.weekStartDate == week && it.cardsReviewed > 0 }
        // Opened or switched off while loading
        val stillWanted = prefs.enabled && prefs.recapSeenWeek != week
        updateState { copy(recap = report?.takeIf { stillWanted }) }
    }

    private fun log(event: String, parameter: Pair<String, String>) =
        analyticsTracker.logEvent(event, mapOf(parameter))
}
