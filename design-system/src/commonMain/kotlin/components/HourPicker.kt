package components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import theme.Theme

/** Waking hours; a study reminder at night helps nobody. */
private val Hours = (6..23).toList()

/** An hour as shown and stored: "08:00". */
fun hourLabel(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"

/** One row of whole hours, with [automaticLabel] first for "no fixed hour" ([selected] null). */
@Composable
fun HourPicker(
    selected: Int?,
    automaticLabel: String,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    // The picked hour may load after the row is shown; bring it in with its neighbour, unless it is already in full view
    LaunchedEffect(selected) {
        val row = state.layoutInfo
        val inView = row.visibleItemsInfo.any {
            it.key == selected && it.offset >= 0 && it.offset + it.size <= row.viewportEndOffset
        }
        if (selected != null && !inView) state.scrollToItem(Hours.indexOf(selected).coerceAtLeast(0))
    }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        item { BrandFilterChip(automaticLabel, selected = selected == null, onClick = { onSelect(null) }) }
        items(Hours, key = { it }) { hour ->
            BrandFilterChip(hourLabel(hour), selected = selected == hour, onClick = { onSelect(hour) })
        }
    }
}
