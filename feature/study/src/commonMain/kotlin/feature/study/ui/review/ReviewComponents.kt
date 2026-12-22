package feature.study.ui.review

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import components.PrimaryButton
import components.haptics.Haptic
import components.haptics.rememberHaptics
import domain.tts.model.TtsState
import domain.word.model.CardKind
import domain.word.model.SpacedRepetition
import feature.study.ReviewState
import feature.study.model.ReviewType
import feature.study.ui.components.CardExampleAction
import feature.study.ui.components.CardTyping
import feature.study.ui.components.FlashCard
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.review_meet_next
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/**
 * A review in progress: the top bar, the card stack filling the free space, and the footer in the
 * thumb zone (Show answer ↔ rating, or browse navigation).
 */
@Composable
internal fun ReviewContent(
    active: ReviewState.Active,
    actions: ReviewActions,
    typing: CardTyping?,
    example: CardExampleAction?,
    ttsState: TtsState,
    speechRate: Float,
) {
    val deck = remember { ReviewDeckState() }
    val haptic = rememberHaptics()
    val word = active.currentWord
    val isReview = active.reviewType == ReviewType.REVIEW
    val isTurned = active.isFlipped || active.isMeeting
    val canRate = isReview && !active.isMeeting && deck.ratedIndex != active.currentIndex

    val flip = {
        haptic(Haptic.Light)
        actions.onFlip()
    }
    val rate = { quality: Int ->
        val remembered = quality != SpacedRepetition.FORGOT
        deck.send(
            word = word,
            kind = active.currentKind,
            exit = if (remembered) CardExit.Off else CardExit.Tuck,
            toLevel = if (remembered) SpacedRepetition.review(word, quality, nowMillis = 0).level else word.level,
        )
        deck.ratedIndex = active.currentIndex
        actions.onReview(quality)
    }
    val sendOffThen = { next: () -> Unit ->
        deck.send(word, active.currentKind, CardExit.Off)
        next()
    }

    // A card, not a wall: on a wide window it keeps the width of a phone.
    Column(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = Theme.dimensions.contentMaxWidth)) {
        ReviewTopBar(active = active, speechRate = speechRate, actions = actions)
        ReviewDeck(
            deck = deck,
            index = active.currentIndex,
            remaining = active.total - active.progress,
            isFlipped = isTurned,
            canRate = canRate,
            onFlip = flip,
            onRate = { rate(if (it) SpacedRepetition.REMEMBERED else SpacedRepetition.FORGOT) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
            leavingCard = { leaving ->
                FlashCard(
                    word = leaving.word,
                    kind = leaving.kind,
                    rotation = { leaving.rotation },
                    level = leaving.toLevel,
                )
            },
        ) { rotation ->
            FlashCard(
                word = word,
                kind = if (active.isMeeting) CardKind.Read else active.currentKind,
                rotation = rotation,
                onFlip = flip.takeUnless { active.isMeeting },
                ttsState = ttsState,
                onSpeakClick = actions.onSpeak,
                onSkipListening = actions.onSkipListening,
                onEdit = actions.onEdit,
                typing = typing,
                example = example,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Theme.spacing.md)
                .padding(bottom = Theme.spacing.md)
                .heightIn(min = FooterMinHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            when {
                !isReview -> NavigationButtons(
                    currentIndex = active.currentIndex,
                    totalCount = active.total,
                    onNavigateBack = actions.onNavigateBack,
                    onNavigateForward = { sendOffThen(actions.onNavigateForward) },
                )
                active.isMeeting -> PrimaryButton(
                    text = stringResource(Res.string.review_meet_next),
                    onClick = { sendOffThen(actions.onMeetNext) },
                )
                else -> ReviewRatingArea(
                    word = word,
                    isFlipped = active.isFlipped,
                    enabled = canRate,
                    onFlip = flip,
                    onReview = rate,
                )
            }
        }
    }
}
