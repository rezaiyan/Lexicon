package feature.study.ui.practice

import domain.word.model.Word

/** What each practice mode does when tapped; the voice modes are null where there is no speech (web). */
class PracticeActions(
    val onPlay: () -> Unit,
    val onListen: (() -> Unit)?,
    val onTalk: (() -> Unit)?,
    val onReviewHardest: (List<Word>) -> Unit,
)
