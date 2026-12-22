package presentation.navigation

import app.cash.turbine.test
import domain.word.model.ReviewSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class NotificationNavigatorTest {

    @Test
    fun `openReview switches to Today and requests that source`() = runTest {
        val navigator = NotificationNavigator()
        navigator.openReview(ReviewSource.ByWords(listOf(1L, 2L)))

        navigator.destinations.test { assertEquals(NotificationDestination.Today, awaitItem()) }
        navigator.reviewRequests.test { assertEquals(ReviewSource.ByWords(listOf(1L, 2L)), awaitItem()) }
    }

    @Test
    fun `openDueReview requests due cards`() = runTest {
        val navigator = NotificationNavigator()
        navigator.openDueReview()
        navigator.reviewRequests.test { assertEquals(ReviewSource.DueCards, awaitItem()) }
    }

    @Test
    fun `openAddWords switches to Words and requests the sheet`() = runTest {
        val navigator = NotificationNavigator()
        navigator.openAddWords()
        navigator.destinations.test { assertEquals(NotificationDestination.Words, awaitItem()) }
        navigator.addWordsRequests.test { assertEquals(Unit, awaitItem()) }
    }

    @Test
    fun `openListening leaves the learner on the current tab`() = runTest {
        val navigator = NotificationNavigator()
        navigator.openListening()
        navigator.listeningRequests.test { assertEquals(Unit, awaitItem()) }
        navigator.destinations.test { expectNoEvents() }
    }
}
