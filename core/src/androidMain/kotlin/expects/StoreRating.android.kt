package expects

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.android.play.core.review.ReviewManagerFactory

@Composable
actual fun rememberStoreRatingRequest(): () -> Unit {
    val activity = LocalActivity.current
    return remember(activity) {
        {
            if (activity != null) {
                val manager = ReviewManagerFactory.create(activity)
                // Fails without the Play Store; there is nothing to tell the learner then
                manager.requestReviewFlow().addOnSuccessListener { manager.launchReviewFlow(activity, it) }
            }
        }
    }
}
