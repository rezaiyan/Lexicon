package presentation.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The tabs owned by this module; You belongs to `:feature:insights`. Serial names are the old ones on
 * purpose: Android can restore a back stack saved before an update, and an unknown route crashes there.
 */
@Serializable
sealed interface TabDestination {
    @Serializable
    @SerialName("presentation.model.TabDestination.Study")
    data object Today : TabDestination

    @Serializable
    data object Practice : TabDestination

    @Serializable
    data object Words : TabDestination
}

/** Pushed on top of the You tab from its top-bar gear; not a tab itself. */
@Serializable
data object SettingsRoute

/** Every design token and component, reachable from Settings in debug builds. */
@Serializable
data object DesignCatalogueRoute

/** Screen name for analytics, from a route such as `presentation.model.TabDestination.Words`. */
internal fun screenName(route: String?): String =
    when (val name = route?.substringAfterLast('.')?.substringBefore('/')) {
        null -> "unknown"
        "Study" -> "Today"
        "InsightsRoute" -> "You"
        "ProfileRoute" -> "Account"
        else -> name
    }
