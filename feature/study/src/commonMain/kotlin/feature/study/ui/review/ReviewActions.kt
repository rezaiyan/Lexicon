package feature.study.ui.review

/** What the learner can do during a review. */
@Suppress("LongParameterList") // one entry per thing the screen can do
internal class ReviewActions(
    val onClose: () -> Unit,
    val onFlip: () -> Unit,
    val onReview: (quality: Int) -> Unit,
    val onUndo: () -> Unit,
    val onMeetNext: () -> Unit,
    val onNavigateBack: () -> Unit,
    val onNavigateForward: () -> Unit,
    /** null hides editing. */
    val onEdit: (() -> Unit)?,
    val onSpeak: (text: String, langCode: String) -> Unit,
    val onSkipListening: () -> Unit,
    val onAutoPlayToggle: (Boolean) -> Unit,
    val onSpeechRateChanged: (Float) -> Unit,
)
