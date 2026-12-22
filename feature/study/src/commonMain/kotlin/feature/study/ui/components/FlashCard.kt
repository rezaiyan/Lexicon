package feature.study.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import components.StageBadge
import components.WordStage
import components.animation.animateLoop
import domain.tts.model.TtsState
import domain.word.model.CardKind
import domain.word.model.ExampleSentence
import domain.word.model.LearningStage
import domain.word.model.Word
import kotlin.math.abs
import kotlinx.coroutines.delay
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.card_cant_listen
import lexicon.resources.generated.resources.card_gap_hint
import lexicon.resources.generated.resources.card_listen_hint
import lexicon.resources.generated.resources.card_reveal_translation
import lexicon.resources.generated.resources.card_show_original
import lexicon.resources.generated.resources.edit
import lexicon.resources.generated.resources.repeat_pronunciation
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible
import utils.localizedName


/**
 * The physical word card. Fills the size it is given; the header (stage, language, edit) stays at the
 * top. The front asks in the way [kind] says, the back shows the word, its meaning and its example.
 * [rotation] turns it in 3D, so whoever holds the card can also turn it by hand.
 */
@Composable
internal fun FlashCard(
    word: Word,
    rotation: () -> Float,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Read,
    /** Level the meter shows; a higher one than the word's plays the step up. */
    level: Int = word.level,
    /** null for a card that can't be turned. */
    onFlip: (() -> Unit)? = null,
    ttsState: TtsState = TtsState.Idle,
    onSpeakClick: (text: String, langCode: String) -> Unit = { _, _ -> },
    onSkipListening: () -> Unit = {},
    onEdit: (() -> Unit)? = null,
    typing: CardTyping? = null,
    example: CardExampleAction? = null,
) {
    val currentRotation by rememberUpdatedState(rotation)
    val showingBack by remember { derivedStateOf { abs(currentRotation()) > EDGE_ON } }
    val sentence = remember(word.originalWord, word.description) { ExampleSentence.of(word) }
    val speak = { onSpeakClick(word.originalWord, word.targetLanguage.code) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = Theme.motion.settle(),
        label = "cardScale"
    )

    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val cardColor = if (isDark) colors.surfaceContainerHigh else colors.surfaceContainerLowest
    val turn = when {
        // The card that is leaving the deck: nobody can use it any more.
        onFlip == null && onEdit == null -> Modifier
        // A new word being met lies open and has nothing to turn.
        onFlip == null -> Modifier.focusWhenShown(word.id).focusable().semantics(mergeDescendants = true) {}
        // An open answer field has the focus and the keyboard with it.
        else -> Modifier.focusWhenShown(word.id.takeUnless { showingBack || typing?.text != null }).clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClickLabel = stringResource(
                if (showingBack) Res.string.card_show_original else Res.string.card_reveal_translation,
            ),
            onClick = onFlip,
        )
    }

    Card(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotation()
                cameraDistance = 14f * density
                scaleX = cardScale
                scaleY = cardScale
            },
        shape = RoundedCornerShape(Theme.shapes.wordCard),
        elevation = CardDefaults.cardElevation(defaultElevation = Theme.elevation.medium),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = Theme.opacity.overlay)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(turn)
                // Un-mirror the back face and fade content around the edge-on moment.
                .graphicsLayer {
                    rotationY = if (showingBack) 180f else 0f
                    alpha = (abs(abs(rotation()) - EDGE_ON) / EDGE_ON).coerceIn(0f, 1f)
                },
        ) {
            CardHeader(
                level = level,
                languageLabel = word.targetLanguage.localizedName,
                onEdit = onEdit,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Theme.spacing.lg)
                    .padding(bottom = Theme.spacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    showingBack -> BackFace(word, sentence, ttsState, speak, typing, example)
                    kind == CardKind.Listen -> ListenFace(ttsState, speak, onSkipListening)
                    kind == CardKind.Gap && sentence != null -> GapFace(sentence, cue = word.translation)
                    else -> ReadFace(word, ttsState, speak, typing)
                }
            }
        }
    }
}

/**
 * Takes the focus when it comes into view: each new card, and the answer once it is turned. Without it
 * a screen reader falls back to the close button every time, a long way from the answer. null: not now.
 */
@Composable
private fun Modifier.focusWhenShown(wordId: Int?): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(wordId) {
        if (wordId == null) return@LaunchedEffect
        delay(FOCUS_AFTER_MS)
        focus.requestFocus()
    }
    // A clickable only takes focus from a keyboard by itself, not while the screen is being touched.
    return focusRequester(focus).focusProperties { canFocus = true }
}

/** The pressed button is gone by now, and the screen reader is done looking for another place to be. */
private const val FOCUS_AFTER_MS = 500L

/** Degrees at which the card is seen from its edge and the other face takes over. */
private const val EDGE_ON = 90f

@Composable
private fun CardHeader(level: Int, languageLabel: String, onEdit: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = Theme.spacing.lg, end = Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        StageBadge(level = level, stage = WordStage.entries[LearningStage.fromLevel(level).ordinal])
        Text(
            text = languageLabel.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onEdit != null) {
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(Res.string.edit),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Theme.dimensions.iconSizeMedium),
                )
            }
        }
    }
}

/** A face's content: centred, and scrolling when large text needs more room than the card has. */
@Composable
private fun FaceColumn(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        // The inner padding keeps the speaker's pulse from being cut off at the scroll edge.
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = Theme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
private fun ReadFace(word: Word, ttsState: TtsState, onSpeak: () -> Unit, typing: CardTyping?) {
    FaceColumn(Theme.spacing.lg) {
        HeadlineWord(text = word.originalWord, style = Theme.word.hero)
        SpeakerButton(ttsState = ttsState, size = 52.dp, onClick = onSpeak)
        if (typing != null) AnswerField(typing)
    }
}

/** Only the sound of the word; the way out is for a quiet place. */
@Composable
private fun ListenFace(ttsState: TtsState, onSpeak: () -> Unit, onSkip: () -> Unit) {
    FaceColumn(Theme.spacing.lg) {
        SpeakerButton(ttsState = ttsState, size = 112.dp, onClick = onSpeak)
        Text(
            text = stringResource(Res.string.card_listen_hint),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onSkip) { Text(stringResource(Res.string.card_cant_listen)) }
    }
}

/** The word's own example with the word left out. Its translation, or the word's, says what is meant. */
@Composable
private fun GapFace(sentence: ExampleSentence, cue: String) {
    val accent = MaterialTheme.colorScheme.primary
    FaceColumn(Theme.spacing.md) {
        Text(
            text = buildAnnotatedString {
                append(sentence.before)
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(GAP) }
                append(sentence.after)
            },
            // The sentence reads in its own direction, whatever the app's language.
            style = Theme.word.title.copy(textDirection = TextDirection.Content),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = sentence.meaning ?: cue,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.card_gap_hint),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent.legible(),
            textAlign = TextAlign.Center,
        )
    }
}

/** Same length for every word, so it gives nothing away. */
private const val GAP = "______"

@Composable
private fun BackFace(
    word: Word,
    sentence: ExampleSentence?,
    ttsState: TtsState,
    onSpeak: () -> Unit,
    typing: CardTyping?,
    example: CardExampleAction?,
) {
    FaceColumn(Theme.spacing.sm) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text(
                text = word.originalWord,
                style = Theme.word.title.copy(hyphens = Hyphens.Auto),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
            )
            SpeakerButton(ttsState = ttsState, size = 44.dp, onClick = onSpeak)
        }
        HeadlineWord(
            text = word.translation,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.focusWhenShown(word.id).focusable().semantics(mergeDescendants = true) {},
        )
        typing?.let { TypedResult(it) }
        if (word.description.isBlank() && example != null) ExampleButton(example)
        if (word.description.isNotBlank()) ExampleNote(word.description, sentence)
    }
}

/** The word's note; when it is a sentence with the word in it, the word is marked. */
@Composable
fun ExampleNote(note: String, sentence: ExampleSentence?, textAlign: TextAlign = TextAlign.Center) {
    val mark = SpanStyle(
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        background = MaterialTheme.colorScheme.primaryContainer,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = if (sentence == null) {
            AnnotatedString(note)
        } else {
            buildAnnotatedString {
                append(sentence.before)
                withStyle(mark) { append(sentence.match) }
                append(sentence.after)
            }
        },
        style = Theme.word.example.copy(textDirection = TextDirection.Content),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = textAlign,
    )
    sentence?.meaning?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = textAlign,
        )
    }
}

/** Large centred word that shrinks (down to 22sp) and wraps to three lines before it would overflow. */
@Composable
private fun HeadlineWord(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = style.copy(hyphens = Hyphens.Auto),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 3,
        autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = style.fontSize, stepSize = 2.sp),
        modifier = modifier.fillMaxWidth(),
    )
}

// ── Speaker button with pulse & loading ring ─────────────────────────────────

@Composable
fun SpeakerButton(
    ttsState: TtsState,
    size: Dp,
    onClick: () -> Unit,
) {
    val motion = Theme.motion
    val isSpeaking = ttsState is TtsState.Speaking
    val isLoading = ttsState is TtsState.Loading || ttsState is TtsState.Downloading

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = Theme.motion.press(),
        label = "speakerPress"
    )
    // Only while speaking: a loop that never stops redraws the whole screen on every frame.
    val pulse = if (isSpeaking) animateLoop(from = 0f, to = 1f, durationMillis = 700) else null
    val pulseGate by animateFloatAsState(if (isSpeaking) 1f else 0f, tween(motion.durationMedium), label = "pulseGate")
    val accent = MaterialTheme.colorScheme.primary
    val bgColor by animateColorAsState(
        targetValue = accent.copy(alpha = if (isSpeaking) 0.2f else Theme.opacity.focus),
        animationSpec = tween(motion.durationMedium),
        label = "speakerBg"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val s = pressScale * (1f + (pulse?.value ?: 0f) * 0.08f * pulseGate)
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = stringResource(Res.string.repeat_pronunciation),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = stringResource(Res.string.repeat_pronunciation),
            modifier = Modifier
                .size(size * 0.46f)
                .graphicsLayer { alpha = if (isLoading) 0.4f else 1f },
            tint = accent
        )
        when (ttsState) {
            is TtsState.Downloading -> CircularProgressIndicator(
                progress = { ttsState.progress },
                modifier = Modifier.size(size - 6.dp),
                strokeWidth = 2.dp,
                color = accent
            )
            is TtsState.Loading -> CircularProgressIndicator(
                modifier = Modifier.size(size - 6.dp),
                strokeWidth = 2.dp,
                color = accent
            )
            else -> Unit
        }
    }
}
