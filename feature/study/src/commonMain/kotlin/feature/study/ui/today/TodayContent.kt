package feature.study.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import components.AccentIconBadge
import components.PrimaryButton
import components.StageMeter
import components.WordStage
import components.animation.staggeredFadeSlide
import domain.credits.model.StudyReward
import domain.word.model.LearningStage
import domain.word.model.ReviewRound
import domain.word.model.ReviewSource
import domain.word.model.TodayPath
import domain.word.model.Word
import feature.study.ui.study.StudyRewardNote
import feature.study.ui.study.WeekStrip
import kotlinx.datetime.LocalDate
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.next_round
import lexicon.resources.generated.resources.review_round
import lexicon.resources.generated.resources.study_change_pace
import lexicon.resources.generated.resources.study_reserve
import lexicon.resources.generated.resources.today_first_subtitle
import lexicon.resources.generated.resources.today_first_title
import lexicon.resources.generated.resources.today_minutes
import lexicon.resources.generated.resources.today_nothing_due
import lexicon.resources.generated.resources.today_play_body
import lexicon.resources.generated.resources.today_play_title
import lexicon.resources.generated.resources.today_round_size
import lexicon.resources.generated.resources.today_start
import lexicon.resources.generated.resources.today_step_meet_paused
import lexicon.resources.generated.resources.today_tomorrow
import lexicon.resources.generated.resources.today_words_done
import lexicon.resources.generated.resources.today_words_left
import lexicon.resources.generated.resources.today_words_today
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private val CardHeight = 180.dp
private val StackPeek = 10.dp
private val StackInset = 14.dp
private val RoundBarHeight = 6.dp

/**
 * Today: one number, the next word waiting on its stack, one button. Nothing else competes. A
 * finished day shows some of its words, what tomorrow holds, and a game for whoever wants more.
 */
@Composable
fun TodayContent(
    path: TodayPath,
    streak: Int?,
    coveredDays: List<LocalDate>,
    todaysWords: List<Word>,
    reward: StudyReward?,
    /** Null while there are too few words to play. */
    onPlay: (() -> Unit)?,
    /** Opens a review session: [ReviewSource.FirstSession] on day one, today's plan otherwise. */
    onStudy: (ReviewSource) -> Unit,
    onChangePace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
        when {
            path.isFirstDay -> FirstDay(path, reward, onStart = { onStudy(ReviewSource.FirstSession) })
            path.isDayDone -> DayDone(path, todaysWords, reward, onPlay)
            else -> NextRound(path, reward, onStart = { onStudy(ReviewSource.DueCards) }, onChangePace)
        }
        if (streak != null) {
            Surface(shape = RoundedCornerShape(Theme.shapes.large), color = MaterialTheme.colorScheme.surface) {
                WeekStrip(
                    streak = streak,
                    coveredDays = coveredDays,
                    doneToday = path.plan.doneToday > 0,
                    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.cardPadding),
                )
            }
        }
    }
}

@Composable
private fun FirstDay(path: TodayPath, reward: StudyReward?, onStart: () -> Unit) {
    val count = minOf(path.plan.newToday, ReviewSource.FirstSession.SIZE)
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
            Text(
                text = pluralStringResource(Res.plurals.today_first_title, count, count),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(Res.string.today_first_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        path.plan.words.firstOrNull()?.let { NextWord(it, stackSize = count, onClick = onStart) }
        PrimaryButton(text = stringResource(Res.string.today_start), onClick = onStart)
        StudyRewardNote(reward)
    }
}

@Composable
private fun NextRound(
    path: TodayPath,
    reward: StudyReward?,
    onStart: () -> Unit,
    onChangePace: () -> Unit,
) {
    val plan = path.plan
    val left = plan.words.size
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = pluralStringResource(
                    if (plan.doneToday > 0) Res.plurals.today_words_left else Res.plurals.today_words_today,
                    left,
                    left,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.today_minutes, path.minutesLeft),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        plan.words.firstOrNull()?.let { NextWord(it, stackSize = left, onClick = onStart) }
        PrimaryButton(
            text = stringResource(if (plan.doneToday > 0) Res.string.next_round else Res.string.today_start),
            badge = pluralStringResource(
                Res.plurals.today_round_size,
                plan.nextRoundSize,
                plan.nextRoundSize,
                path.roundMinutes,
            ),
            onClick = onStart,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            RoundBar(path.round)
            StudyRewardNote(reward)
            when {
                plan.isCatchingUp -> RoundNote(stringResource(Res.string.today_step_meet_paused))
                plan.waiting > 0 -> RoundNote(
                    text = pluralStringResource(Res.plurals.study_reserve, plan.waiting, plan.waiting, plan.pace),
                    onClick = onChangePace,
                )
            }
        }
    }
}

/** The next word to look at, on top of the ones behind it: the thing the button starts. */
@Composable
private fun NextWord(word: Word, stackSize: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = StackPeek * minOf(stackSize - 1, 2))
            .staggeredFadeSlide(0),
    ) {
        if (stackSize > 2) UnderCard(depth = 2, MaterialTheme.colorScheme.surfaceContainerHighest)
        if (stackSize > 1) UnderCard(depth = 1, MaterialTheme.colorScheme.surfaceContainerHigh)
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(Theme.shapes.wordCard),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = Theme.elevation.low,
            modifier = Modifier.fillMaxWidth().height(CardHeight),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(Theme.spacing.heroPadding),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.md, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StageMeter(word.level, word.stage)
                HeadWord(word.originalWord)
            }
        }
    }
}

@Composable
private fun HeadWord(text: String) {
    val style = Theme.word.hero
    Text(
        text = text,
        style = style.copy(lineHeight = 1.15.em),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = style.fontSize, stepSize = 2.sp),
    )
}

@Composable
private fun UnderCard(depth: Int, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .offset(y = StackPeek * depth)
            .padding(horizontal = StackInset * depth)
            .height(CardHeight)
            .clip(RoundedCornerShape(Theme.shapes.wordCard))
            .background(color),
    )
}

/** The day's rounds: done ones filled, so the end is always in sight. A single round needs no bar. */
@Composable
private fun RoundBar(round: ReviewRound) {
    if (round.total < 2) return
    val label = stringResource(Res.string.review_round, round.number, round.total)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Theme.spacing.xxs)
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        repeat(round.total) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(RoundBarHeight)
                    .clip(RoundedCornerShape(Theme.shapes.pill))
                    .background(
                        with(MaterialTheme.colorScheme) { if (index < round.number - 1) primary else outlineVariant },
                    ),
            )
        }
    }
}

/** One quiet line under the button. Tappable when there is something to change. */
@Composable
private fun RoundNote(text: String, onClick: (() -> Unit)? = null) {
    val changePace = stringResource(Res.string.study_change_pace)
    val tap = if (onClick == null) {
        Modifier.padding(vertical = Theme.spacing.xs)
    } else {
        Modifier
            .heightIn(min = Theme.dimensions.touchTargetSmall)
            .clip(RoundedCornerShape(Theme.shapes.small))
            .clickable(onClickLabel = changePace, role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = Modifier.fillMaxWidth().then(tap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onClick != null) Chevron(Theme.dimensions.iconSizeSmall)
    }
}

@Composable
private fun Chevron(size: Dp) {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(size),
    )
}

@Composable
private fun DayDone(path: TodayPath, words: List<Word>, reward: StudyReward?, onPlay: (() -> Unit)?) {
    val plan = path.plan
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Theme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        if (words.isNotEmpty()) WordFan(words)
        Text(
            text = if (plan.doneToday > 0) {
                pluralStringResource(Res.plurals.today_words_done, plan.doneToday, plan.doneToday)
            } else {
                stringResource(Res.string.today_nothing_due)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.today_tomorrow, plan.reviewsTomorrow, plan.newTomorrow),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // Not the offer: a finished round may still be waiting to upload
        StudyRewardNote(reward?.takeIf { it.earnedToday })
    }
    if (onPlay != null) PlayRow(onPlay)
}

/** Up to three of today's words, held like a hand of cards. */
@Composable
private fun WordFan(words: List<Word>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Theme.spacing.md)
            .clearAndSetSemantics { contentDescription = words.joinToString { it.originalWord } },
        horizontalArrangement = Arrangement.spacedBy(-Theme.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        words.forEachIndexed { index, word ->
            val lean = index - (words.size - 1) / 2f
            Surface(
                shape = RoundedCornerShape(Theme.shapes.large),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = Theme.elevation.medium,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .graphicsLayer {
                        rotationZ = lean * FAN_DEGREES
                        translationY = (if (lean == 0f) -FAN_LIFT else FAN_LIFT / 2).dp.toPx()
                    },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
                ) {
                    Text(
                        text = word.originalWord,
                        style = Theme.word.row,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StageMeter(word.level, word.stage)
                }
            }
        }
    }
}

private const val FAN_DEGREES = 6f
private const val FAN_LIFT = 8

@Composable
private fun PlayRow(onPlay: () -> Unit) {
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(Theme.shapes.large),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(Theme.spacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            AccentIconBadge(icon = Icons.Rounded.Bolt, accent = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.today_play_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(Res.string.today_play_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Chevron(Theme.dimensions.iconSize)
        }
    }
}

private val Word.stage: WordStage get() = WordStage.entries[LearningStage.fromLevel(level).ordinal]
