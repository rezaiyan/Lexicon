package feature.study.util

import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.greeting_afternoon
import lexicon.resources.generated.resources.greeting_evening
import lexicon.resources.generated.resources.greeting_morning
import org.jetbrains.compose.resources.StringResource

/** What Today is called before the day is done. A late night still counts as evening. */
fun greetingFor(hour: Int): StringResource = when (hour) {
    in 5..11 -> Res.string.greeting_morning
    in 12..17 -> Res.string.greeting_afternoon
    else -> Res.string.greeting_evening
}
