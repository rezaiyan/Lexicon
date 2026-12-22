package data.analytics.tracking

import core.common.Try
import fakes.FakeAnalyticsTracker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ServerAnalyticsTrackerTest {

    private class FakeQueue : IAppEventQueue {
        val events = mutableListOf<QueuedAppEvent>()
        private var nextId = 1L

        override suspend fun add(name: String, properties: Map<String, String>, at: Long) {
            events += QueuedAppEvent(nextId++, name, properties, at)
        }

        override suspend fun oldest(limit: Int) = events.take(limit)

        override suspend fun removeUpTo(id: Long) {
            events.removeAll { it.id <= id }
        }
    }

    private class FakeRemote : IAppEventRemoteDataSource {
        var isOnline = true
        val batches = mutableListOf<List<QueuedAppEvent>>()

        override suspend fun send(events: List<QueuedAppEvent>): Try<Unit> {
            if (!isOnline) return Try.failure(Exception("offline"))
            batches += events
            return Try.success(Unit)
        }
    }

    private val platform = FakeAnalyticsTracker()
    private val queue = FakeQueue()
    private val remote = FakeRemote()
    private var signedIn = true

    private fun TestScope.tracker() =
        ServerAnalyticsTracker(platform, queue, { remote }, { signedIn }, backgroundScope, now = { 5L })

    private fun sentNames() = remote.batches.flatten().map { it.name }

    @Test
    fun `events go to the platform and in one batch to the server`() = runTest {
        val tracker = tracker()

        tracker.logScreenView("Words")
        tracker.logEvent("list_shared", mapOf("words" to 12, "message" to "someone@example.com"))
        advanceTimeBy(10_001)

        assertEquals(listOf("list_shared"), platform.events.map { it.first })
        assertEquals(
            listOf("screen_view" to mapOf("screen" to "Words"), "list_shared" to mapOf("words" to "12")),
            remote.batches.single().map { it.name to it.properties },
        )
        assertEquals(emptyList(), queue.events)
    }

    @Test
    fun `events wait until someone is signed in and the server answers`() = runTest {
        val tracker = tracker()
        signedIn = false
        tracker.logEvent("onboarding_started")
        advanceTimeBy(10_001)
        assertEquals(emptyList(), sentNames())

        signedIn = true
        remote.isOnline = false
        tracker.flush()
        runCurrent()
        assertEquals(1, queue.events.size)

        remote.isOnline = true
        tracker.flush()
        runCurrent()
        assertEquals(listOf("onboarding_started"), sentNames())
    }

    @Test
    fun `a long queue is sent in batches the server accepts`() = runTest {
        val tracker = tracker()
        repeat(250) { tracker.logEvent("e$it") }
        advanceTimeBy(10_001)

        assertEquals(listOf(100, 100, 50), remote.batches.map { it.size })
    }

    @Test
    fun `what could not be sent before signing out is not given to the next account`() = runTest {
        val tracker = tracker()
        remote.isOnline = false
        tracker.logEvent("logout")
        runCurrent()

        remote.isOnline = true
        tracker.logEvent("login_success")
        advanceTimeBy(20_001)

        assertEquals(listOf("login_success"), sentNames())
    }
}
