package feature.study.ui.celebration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import components.AccentIconBadge
import components.PrimaryButton
import domain.analytics.model.WeeklyReport
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.close
import lexicon.resources.generated.resources.next
import lexicon.resources.generated.resources.recap_best_day
import lexicon.resources.generated.resources.recap_card_body
import lexicon.resources.generated.resources.recap_hardest
import lexicon.resources.generated.resources.recap_known
import lexicon.resources.generated.resources.recap_misses
import lexicon.resources.generated.resources.recap_none_known
import lexicon.resources.generated.resources.recap_page
import lexicon.resources.generated.resources.recap_reviews
import lexicon.resources.generated.resources.recap_title
import lexicon.resources.generated.resources.share
import lexicon.resources.generated.resources.weekday_1
import lexicon.resources.generated.resources.weekday_2
import lexicon.resources.generated.resources.weekday_3
import lexicon.resources.generated.resources.weekday_4
import lexicon.resources.generated.resources.weekday_5
import lexicon.resources.generated.resources.weekday_6
import lexicon.resources.generated.resources.weekday_7
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private const val PAGES = 3
private val DotSize = 8.dp

/** On Today, Sunday and Monday, until opened or closed. */
@Composable
fun WeeklyRecapCard(onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(Theme.shapes.large),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = Theme.spacing.cardPadding).padding(vertical = Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            AccentIconBadge(icon = Icons.Rounded.CalendarMonth, accent = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.recap_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(Res.string.recap_card_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CloseButton(onDismiss)
        }
    }
}

/** The week in three cards: what became known, the best day, and one to share. */
@Composable
fun WeeklyRecapScreen(report: WeeklyReport, onShare: (ImageBitmap) -> Unit, onClose: () -> Unit) {
    val pager = rememberPagerState { PAGES }
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == PAGES - 1
    Column(
        modifier = Modifier.fillMaxSize().padding(bottom = Theme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Theme.spacing.lg, end = Theme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.recap_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            CloseButton(onClose)
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            Box(Modifier.fillMaxSize().padding(horizontal = Theme.spacing.lg), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when (page) {
                        0 -> MomentCard { KnownThisWeek(report) }
                        1 -> MomentCard { BestDayOfWeek(report) }
                        else -> MomentCard(capture = layer) { WeekToShare(report) }
                    }
                }
            }
        }
        PageDots(pager.currentPage, Modifier.padding(vertical = Theme.spacing.md))
        PrimaryButton(
            text = stringResource(if (isLast) Res.string.share else Res.string.next),
            onClick = {
                scope.launch {
                    if (isLast) onShare(layer.toImageBitmap()) else pager.animateScrollToPage(pager.currentPage + 1)
                }
            },
            modifier = Modifier.padding(horizontal = Theme.spacing.lg),
        )
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Rounded.Close, stringResource(Res.string.close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PageDots(current: Int, modifier: Modifier) {
    val label = stringResource(Res.string.recap_page, current + 1, PAGES)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        repeat(PAGES) { index ->
            Box(
                Modifier.size(DotSize).clip(CircleShape).background(
                    with(MaterialTheme.colorScheme) { if (index == current) primary else outlineVariant },
                ),
            )
        }
    }
}

@Composable
private fun ColumnScope.KnownThisWeek(report: WeeklyReport) {
    if (report.wordsMastered == 0) {
        Headline(pluralStringResource(Res.plurals.recap_reviews, report.cardsReviewed, report.cardsReviewed))
        Body(stringResource(Res.string.recap_none_known))
        return
    }
    Headline(pluralStringResource(Res.plurals.recap_known, report.wordsMastered, report.wordsMastered))
    report.knownWords.forEach { Word(it) }
}

@Composable
private fun ColumnScope.BestDayOfWeek(report: WeeklyReport) {
    val best = report.bestDay
    val day = best?.date?.dayOfWeek
    if (best == null || day == null) {
        Headline(pluralStringResource(Res.plurals.recap_reviews, report.cardsReviewed, report.cardsReviewed))
        return
    }
    Label(stringResource(Res.string.recap_best_day))
    Headline(weekdayName(day))
    Body(pluralStringResource(Res.plurals.recap_reviews, best.cardsReviewed, best.cardsReviewed))
}

/** Stands on its own once it leaves the app, so it carries the week's title and total. */
@Composable
private fun ColumnScope.WeekToShare(report: WeeklyReport) {
    Label(stringResource(Res.string.recap_title))
    val known = report.wordsMastered
    Headline(
        if (known > 0) {
            pluralStringResource(Res.plurals.recap_known, known, known)
        } else {
            pluralStringResource(Res.plurals.recap_reviews, report.cardsReviewed, report.cardsReviewed)
        },
    )
    report.hardestWordBeaten?.let { hardest ->
        Label(stringResource(Res.string.recap_hardest), Modifier.padding(top = Theme.spacing.lg))
        Word(hardest.word)
        Body(hardest.translation)
        Body(pluralStringResource(Res.plurals.recap_misses, hardest.misses, hardest.misses))
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)

@Composable
private fun Headline(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.headlineLarge,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center,
)

@Composable
private fun Body(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodyLarge,
    textAlign = TextAlign.Center,
)

@Composable
private fun Word(text: String) = Text(
    text = text,
    style = Theme.word.title,
    color = Color.White,
    textAlign = TextAlign.Center,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun weekdayName(day: DayOfWeek): String = stringResource(
    when (day) {
        DayOfWeek.MONDAY -> Res.string.weekday_1
        DayOfWeek.TUESDAY -> Res.string.weekday_2
        DayOfWeek.WEDNESDAY -> Res.string.weekday_3
        DayOfWeek.THURSDAY -> Res.string.weekday_4
        DayOfWeek.FRIDAY -> Res.string.weekday_5
        DayOfWeek.SATURDAY -> Res.string.weekday_6
        DayOfWeek.SUNDAY -> Res.string.weekday_7
    },
)
