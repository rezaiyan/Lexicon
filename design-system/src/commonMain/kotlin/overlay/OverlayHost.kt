package overlay

import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList

interface OverlayHost {
    val currentOverlayData: SnapshotStateList<OverlayHostData>

    fun show(
        overlay: Overlay,
        destination: NavDestination = DefaultOverlayDestination,
        tag: String? = null
    )

    fun dismiss(tag: String)
    fun dismissAll()
}

interface NavDestination

object DefaultOverlayDestination : NavDestination

data class OverlayHostData(
    val overlay: Overlay,
    val destination: NavDestination,
    val tag: String?
)

@Composable
fun rememberOverlayHost(): OverlayHost = remember { OverlayHostImpl() }

private class OverlayHostImpl : OverlayHost {
    override val currentOverlayData: SnapshotStateList<OverlayHostData> =
        mutableStateListOf()

    override fun show(
        overlay: Overlay,
        destination: NavDestination,
        tag: String?
    ) {
        if (tag != null) {
            dismiss(tag)
        }

        val data = OverlayHostData(overlay, destination, tag)
        currentOverlayData.add(data)
    }

    override fun dismiss(tag: String) {
        currentOverlayData.removeAll { it.tag == tag }
    }

    override fun dismissAll() {
        currentOverlayData.clear()
    }
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost> {
    error("LocalOverlayHost not set")
}
