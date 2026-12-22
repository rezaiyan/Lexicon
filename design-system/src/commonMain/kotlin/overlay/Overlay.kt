package overlay

import androidx.compose.runtime.Composable

interface Overlay {
    /** Nothing under it can be seen, so a screen reader must not reach it either. */
    val coversScreen: Boolean get() = false

    @Composable
    fun Content(navigator: OverlayNavigator)
}

fun interface OverlayNavigator {
    fun dismiss()
}
