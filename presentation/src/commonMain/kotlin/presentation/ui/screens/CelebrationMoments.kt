package presentation.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import events.OnEvents
import expects.shareImage
import feature.study.celebration.CelebrationEffect
import feature.study.celebration.CelebrationViewModel
import feature.study.ui.celebration.MilestoneScreen
import feature.study.ui.celebration.WeeklyRecapScreen
import overlay.LocalOverlayHost
import overlay.fullscreen.FullScreenContainer
import overlay.fullscreen.FullScreenProperties
import overlay.fullscreen.showFullScreen

private val MomentProperties = FullScreenProperties(
    dismissOnBackPress = true,
    isNavigationBarsPaddingEnabled = true,
    container = FullScreenContainer.Background,
)

/** Goes along with every shared card, so whoever sees one can find the app. */
private const val CARD_LINK = "https://alirezaiyan.com/lexicon?utm_source=share_card"

/**
 * Shows a milestone right after the review that reached it, and the weekly recap when asked for.
 * [onSettled] says the review's celebration, if any, is over, so the day-done screen can follow.
 */
@Composable
internal fun CelebrationMoments(viewModel: CelebrationViewModel, onSettled: () -> Unit) {
    val overlayHost = LocalOverlayHost.current
    val currentOnSettled by rememberUpdatedState(onSettled)
    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is CelebrationEffect.ReviewSettled -> effect.milestone?.let { words ->
                overlayHost.showFullScreen(tag = "milestone", properties = MomentProperties) { nav ->
                    DisposableEffect(Unit) { onDispose { currentOnSettled() } }
                    MilestoneScreen(
                        words = words,
                        onShare = { image ->
                            viewModel.onShared("milestone_$words")
                            shareImage(image, "lexicon-$words-words.png", CARD_LINK)
                        },
                        onClose = nav::dismiss,
                    )
                }
            } ?: currentOnSettled()

            is CelebrationEffect.ShowRecap ->
                overlayHost.showFullScreen(tag = "weekly-recap", properties = MomentProperties) { nav ->
                    WeeklyRecapScreen(
                        report = effect.report,
                        onShare = { image ->
                            viewModel.onShared("weekly_recap")
                            shareImage(image, "lexicon-week-${effect.report.weekStartDate}.png", CARD_LINK)
                        },
                        onClose = nav::dismiss,
                    )
                }
        }
    }
}
