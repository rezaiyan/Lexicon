package presentation.navigation

import domain.word.model.ReviewSource
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** Screens a tapped notification can open. */
enum class NotificationDestination { Subscription, Today, Words, You, Support }

/**
 * Hands a notification tap from the platform layer to the app's navigation.
 *
 * A tap can arrive before the UI exists (cold start from the notification), so the request is
 * buffered until the app shell collects it; conflated, so only the latest tap counts.
 */
class NotificationNavigator {

    private val requests = Channel<NotificationDestination>(Channel.CONFLATED)
    private val reviews = Channel<ReviewSource>(Channel.CONFLATED)
    private val addWords = Channel<Unit>(Channel.CONFLATED)
    private val recap = Channel<Unit>(Channel.CONFLATED)
    private val listening = Channel<Unit>(Channel.CONFLATED)

    /** One-shot destinations; collect with OnEvents. */
    val destinations: Flow<NotificationDestination> = requests.receiveAsFlow()

    /** One-shot requests to start a review; collected by the session host once the app is ready. */
    val reviewRequests: Flow<ReviewSource> = reviews.receiveAsFlow()

    /** One-shot requests to show the listening player; collected by the session host. */
    val listeningRequests: Flow<Unit> = listening.receiveAsFlow()

    /** One-shot requests to open the add-words sheet; collected by the session host. */
    val addWordsRequests: Flow<Unit> = addWords.receiveAsFlow()

    /** One-shot requests to show the weekly recap; collected by the session host. */
    val recapRequests: Flow<Unit> = recap.receiveAsFlow()

    fun open(destination: NotificationDestination) {
        requests.trySend(destination)
    }

    /** Switches to Today and starts a review of the due cards over it. */
    fun openDueReview() = openReview(ReviewSource.DueCards)

    /** Switches to Today and starts a review of [source] over it. */
    fun openReview(source: ReviewSource) {
        open(NotificationDestination.Today)
        reviews.trySend(source)
    }

    /**
     * Shows the listening player over whatever is on screen, on the live session when one is running
     * (media notification, lock screen, mini player); closing it leaves the learner where they were.
     */
    fun openListening() {
        listening.trySend(Unit)
    }

    /** Switches to Today and shows the weekly recap over it. */
    fun openWeeklyRecap() {
        open(NotificationDestination.Today)
        recap.trySend(Unit)
    }

    /** Switches to Words, where the new words land, and opens the add-words sheet there. */
    fun openAddWords() {
        open(NotificationDestination.Words)
        addWords.trySend(Unit)
    }
}
