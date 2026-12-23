package presentation.ui.screens.settings

/** What the word sheet can do. [onSpeak] is null when the word's language has no voice here. */
internal class WordSheetActions(
    val onSpeak: (() -> Unit)?,
    val onAddExample: () -> Unit,
    val onPractise: () -> Unit,
    val onAssignTags: () -> Unit,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onReport: () -> Unit,
)
