package presentation.navigation

import app.cash.turbine.test
import domain.word.model.ReviewSource
import fakes.FakeSharingRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class AppLinkHandlerTest {

    private val navigator = NotificationNavigator()
    private val sharing = FakeSharingRepository()
    private val handler = AppLinkHandler(navigator, sharing)

    @Test
    fun `a shared list link shows the list over Words`() = runTest {
        handler.open("https://lexicon.alirezaiyan.com/l/2Byq09_CNus6xmar?utm_source=x#top")

        navigator.sharedListRequests.test { assertEquals("2Byq09_CNus6xmar", awaitItem()) }
        navigator.destinations.test { assertEquals(NotificationDestination.Words, awaitItem()) }
    }

    @Test
    fun `an invite link keeps the code for after sign-in`() {
        handler.open("https://lexicon.alirezaiyan.com/i/AC2YmALL")

        assertEquals("AC2YmALL", sharing.pendingInvite.value)
    }

    @Test
    fun `tab addresses open their tab with or without the host`() = runTest {
        navigator.destinations.test {
            handler.open("https://lexicon.alirezaiyan.com/practice/")
            assertEquals(NotificationDestination.Practice, awaitItem())
            handler.open("/you")
            assertEquals(NotificationDestination.You, awaitItem())
        }
    }

    @Test
    fun `the review address starts the due review`() = runTest {
        handler.open("/review")

        navigator.reviewRequests.test { assertEquals(ReviewSource.DueCards, awaitItem()) }
    }

    @Test
    fun `unknown and malformed links open nothing`() = runTest {
        listOf("https://lexicon.alirezaiyan.com/", "/l/", "/l/a%2Fb..", "/i/x", "/settings/l/2Byq09_CNus6xmar", "")
            .forEach(handler::open)

        navigator.destinations.test { expectNoEvents() }
        navigator.sharedListRequests.test { expectNoEvents() }
        assertNull(sharing.pendingInvite.value)
    }

    @Test
    fun `a word from another app opens add words with it filled in`() = runTest {
        handler.addWord("“Fernweh”\n https://example.com/article#:~:text=Fernweh")

        navigator.addWordsRequests.test { assertEquals("Fernweh", awaitItem()) }
    }
}
