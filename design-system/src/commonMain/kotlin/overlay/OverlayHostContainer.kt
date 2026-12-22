package overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

val LocalIsTopmostOverlay = compositionLocalOf { false }

/** Where the screen under the overlays was last touched: an overlay can grow out of what was tapped. */
internal class LastTouch(var position: Offset? = null)

internal val LocalLastTouch = staticCompositionLocalOf { LastTouch() }

@Composable
fun OverlayHostContainer(
    content: @Composable () -> Unit
) {
    val host = rememberOverlayHost()

    val lastTouch = remember { LastTouch() }

    CompositionLocalProvider(LocalOverlayHost provides host, LocalLastTouch provides lastTouch) {
        val overlayData = host.currentOverlayData
        // Everything below this one is hidden
        val lowestVisible = overlayData.indexOfLast { it.overlay.coversScreen }

        Box(Modifier.hiddenFromReaders(lowestVisible >= 0).recordTouches(lastTouch)) { content() }

        overlayData.forEachIndexed { index, overlayDataItem ->
            val isTopMost = index == overlayData.lastIndex
            key(overlayDataItem.overlay, overlayDataItem.tag) {
                CompositionLocalProvider(LocalIsTopmostOverlay provides isTopMost) {
                    Box(Modifier.hiddenFromReaders(index < lowestVisible)) {
                        overlayDataItem.overlay.Content(
                            navigator = {
                                overlayData.removeAll { it.overlay == overlayDataItem.overlay }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Watches where fingers go down, without taking anything from the content. */
private fun Modifier.recordTouches(lastTouch: LastTouch): Modifier = pointerInput(lastTouch) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDown() }
            if (down != null) lastTouch.position = down.position
        }
    }
}

private fun Modifier.hiddenFromReaders(hidden: Boolean): Modifier =
    if (hidden) clearAndSetSemantics { } else this
