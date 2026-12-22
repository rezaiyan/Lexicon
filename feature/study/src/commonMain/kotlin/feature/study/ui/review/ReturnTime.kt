package feature.study.ui.review

import androidx.compose.runtime.Composable
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.return_days
import lexicon.resources.generated.resources.return_minutes
import lexicon.resources.generated.resources.return_tomorrow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val DAY = 24 * 60L

/** When a word comes back: "in 10 min", "tomorrow", "in 3 days". */
@Composable
internal fun returnTime(minutes: Long): String {
    val days = (minutes / DAY).toInt()
    return when {
        minutes < DAY -> stringResource(Res.string.return_minutes, minutes.toInt())
        days == 1 -> stringResource(Res.string.return_tomorrow)
        else -> pluralStringResource(Res.plurals.return_days, days, days)
    }
}
