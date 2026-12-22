package presentation.navigation

import domain.sharing.repository.ISharingRepository
import domain.word.add.parser.termFromSharedText

/**
 * Opens what the app was started with from outside: a web link (Android and iOS app links, the web app's
 * address) or a text shared from another app. Like a notification tap, it can arrive before the UI exists;
 * the navigator holds on to it until the signed-in app collects it.
 */
class AppLinkHandler(
    private val navigator: NotificationNavigator,
    private val sharing: ISharingRepository,
) {
    /** [url] is an address of the web app, or just its path. Anything unknown only opens the app. */
    fun open(url: String) {
        val path = if ("://" in url) url.substringAfter("://").substringAfter('/', "") else url
        val segments = path.substringBefore('?').substringBefore('#').split('/').filter { it.isNotEmpty() }
        val id = segments.getOrNull(1)?.takeIf { it.matches(LinkId) }
        when (segments.firstOrNull()) {
            "l" -> id?.let(navigator::openSharedList)
            "i" -> id?.let(sharing::rememberInvite)
            "today" -> navigator.open(NotificationDestination.Today)
            "practice" -> navigator.open(NotificationDestination.Practice)
            "words" -> navigator.open(NotificationDestination.Words)
            "you" -> navigator.open(NotificationDestination.You)
            "review" -> navigator.openDueReview()
            "add" -> navigator.openAddWords()
        }
    }

    /** A word selected or shared in another app: the add-words sheet opens with it filled in. */
    fun addWord(sharedText: String) = navigator.openAddWords(termFromSharedText(sharedText))

    private companion object {
        val LinkId = Regex("[A-Za-z0-9_-]{4,32}")
    }
}
