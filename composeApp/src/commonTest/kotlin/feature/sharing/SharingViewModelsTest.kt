package feature.sharing

import app.cash.turbine.test
import domain.sharing.model.InviteOverview
import domain.sharing.model.SharedList
import domain.sharing.model.SharedWord
import domain.sharing.usecase.AcceptPendingInviteUseCase
import domain.sharing.usecase.AddSharedListUseCase
import domain.sharing.usecase.GetInvitesUseCase
import domain.sharing.usecase.GetTagLinkUseCase
import domain.sharing.usecase.ObservePendingInviteUseCase
import domain.sharing.usecase.OpenSharedListUseCase
import domain.sharing.usecase.ShareTagUseCase
import domain.sharing.usecase.StopSharingTagUseCase
import domain.word.add.model.LanguagePair
import domain.word.add.usecase.AddWordsUseCase
import fakes.FakeAnalyticsTracker
import fakes.FakeSharingRepository
import fakes.FakeTagRepository
import fakes.FakeWordRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import presentation.ViewModelTestBase
import utils.Language

class SharingViewModelsTest : ViewModelTestBase() {

    private val sharing = FakeSharingRepository()
    private val analytics = FakeAnalyticsTracker()

    private fun shareTag() =
        ShareTagViewModel(GetTagLinkUseCase(sharing), ShareTagUseCase(sharing), StopSharingTagUseCase(sharing), analytics)

    private fun sharedList() = SharedListViewModel(
        OpenSharedListUseCase(sharing),
        AddSharedListUseCase(AddWordsUseCase(FakeWordRepository(), FakeTagRepository(), Clock.System)),
        analytics,
    )

    private fun invites() = InviteViewModel(
        GetInvitesUseCase(sharing), AcceptPendingInviteUseCase(sharing), analytics, ObservePendingInviteUseCase(sharing),
    )

    @Test
    fun `sharing a tag hands over its link and stopping takes it back`() = runTest {
        val viewModel = shareTag()
        viewModel.load(7)
        assertNull(viewModel.currentState.link)

        viewModel.effects.test {
            viewModel.share(7)
            assertEquals(ShareTagEffect.Send("https://lexicon.test/l/7"), awaitItem())
        }
        assertNotNull(viewModel.currentState.link)

        viewModel.stopSharing(7)
        assertNull(viewModel.currentState.link)
        assertTrue(sharing.links.isEmpty())
    }

    @Test
    fun `a failed share says so and can be tried again`() = runTest {
        val viewModel = shareTag()
        sharing.failure = IllegalStateException("offline")
        viewModel.share(7)
        assertTrue(viewModel.currentState.failed)
        assertFalse(viewModel.currentState.isBusy)

        sharing.failure = null
        viewModel.share(7)
        assertFalse(viewModel.currentState.failed)
    }

    @Test
    fun `an opened list is added with one tap`() = runTest {
        val german = LanguagePair(Language.GERMAN, Language.ENGLISH)
        sharing.lists["tok"] = SharedList("Food", listOf(SharedWord("das Brot", "bread", german)))
        val viewModel = sharedList()
        viewModel.open("tok")
        assertEquals("Food", viewModel.currentState.list?.name)

        viewModel.effects.test {
            viewModel.add()
            assertEquals(SharedListEffect.Added(1), awaitItem())
        }
        assertEquals(listOf(1 to "shared_list"), analytics.wordsImported)
    }

    @Test
    fun `a list that can't be opened leaves nothing to add`() = runTest {
        sharing.failure = IllegalStateException("gone")
        val viewModel = sharedList()

        viewModel.open("tok")

        assertFalse(viewModel.currentState.isLoading)
        assertNull(viewModel.currentState.list)
    }

    @Test
    fun `an invite the app was opened with is handed in once signed in`() = runTest {
        sharing.rememberInvite("code")

        invites().effects.test { assertEquals(InviteEffect.Accepted, awaitItem()) }

        assertNull(sharing.pendingInvite.value)
    }

    @Test
    fun `an invite that doesn't count stays silent`() = runTest {
        sharing.acceptsInvites = false
        sharing.rememberInvite("code")

        invites().effects.test { expectNoEvents() }
    }

    @Test
    fun `invites show only when the server offers them`() = runTest {
        assertNull(invites().currentState.invites)
        sharing.overview = InviteOverview("https://lexicon.test/i/x", credits = 10, joined = 1, rewarded = 0, remaining = 10)
        assertEquals(10, invites().currentState.invites?.credits)
    }
}
