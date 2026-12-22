package expects

import androidx.compose.runtime.Composable

/**
 * Asks the store to show its own rating dialog. The store decides whether it appears (it limits how often),
 * and never says so. Does nothing on web.
 */
@Composable
expect fun rememberStoreRatingRequest(): () -> Unit
