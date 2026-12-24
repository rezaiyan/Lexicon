package feature.study.ui.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import domain.credits.model.StudyReward
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.credits_count
import lexicon.resources.generated.resources.study_reward_month
import lexicon.resources.generated.resources.study_reward_offer
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.legible

/** Before the first round: what it earns. After it: that it was earned. Nothing once the month is full. */
@Composable
internal fun StudyRewardNote(reward: StudyReward?, modifier: Modifier = Modifier) {
    if (reward == null || !reward.earnedToday && !reward.canEarnToday) return
    val credits = pluralStringResource(Res.plurals.credits_count, reward.credits, reward.credits)
    Text(
        text = if (reward.earnedToday) {
            "+$credits · ${monthOf(reward)}"
        } else {
            stringResource(Res.string.study_reward_offer, credits)
        },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary.legible(),
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * The credit a finished day earned. It pops in when the server confirms it, which may be a moment after
 * the screen opens; offline it stays away. With the month full, only the count shows.
 */
@Composable
internal fun StudyRewardEarned(reward: StudyReward?) {
    val isShown = reward != null && (reward.earnedToday || !reward.canEarnToday)
    AnimatedVisibility(visible = isShown, enter = fadeIn() + scaleIn(initialScale = POP_FROM)) {
        if (reward == null) return@AnimatedVisibility
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (reward.earnedToday) {
                Text(
                    text = "+" + pluralStringResource(Res.plurals.credits_count, reward.credits, reward.credits),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary.legible(),
                )
            }
            Text(
                text = monthOf(reward),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun monthOf(reward: StudyReward): String =
    stringResource(Res.string.study_reward_month, reward.earnedThisMonth, reward.monthlyLimit)

private const val POP_FROM = 0.5f
