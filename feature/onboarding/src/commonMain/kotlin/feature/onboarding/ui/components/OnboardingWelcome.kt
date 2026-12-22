package feature.onboarding.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.StageMeter
import components.WordStage
import components.sheet.SheetTextButton
import components.sheet.SheetTitle
import domain.onboarding.model.SuggestedVocabulary
import kotlinx.coroutines.delay
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.first_run_have_account
import lexicon.resources.generated.resources.first_run_start
import lexicon.resources.generated.resources.first_run_subtitle
import lexicon.resources.generated.resources.first_run_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.localizedName

private val CardMinHeight = 220.dp
private val CardMaxWidth = 340.dp
private const val FRONT_MS = 1_400L
private const val BACK_MS = 1_900L
private const val HALF_TURN = 180f
private const val EDGE_ON = 90f
private const val CAMERA_DISTANCE = 14f
private const val INCOMING_SCALE = 0.94f

/** The first thing anyone sees: a card that shows what the app does, and one way in. */
@Composable
internal fun OnboardingWelcome(
    words: List<SuggestedVocabulary>,
    onStart: () -> Unit,
    onHaveAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .onboardingContentWidth()
                    .padding(vertical = Theme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxl),
            ) {
                if (words.isNotEmpty()) LiveCard(words)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
                ) {
                    SheetTitle(
                        title = stringResource(Res.string.first_run_title),
                        style = MaterialTheme.typography.headlineMedium
                            .copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    )
                    Text(
                        stringResource(Res.string.first_run_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        OnboardingFooter(showDivider = false) {
            PrimaryButton(text = stringResource(Res.string.first_run_start), onClick = onStart)
            SheetTextButton(text = stringResource(Res.string.first_run_have_account), onClick = onHaveAccount)
        }
    }
}

/**
 * Turns over [words] by itself, once through, then rests on the last answer: endless motion would pull at
 * whoever is reading. A tap takes over. With reduced motion it is one card, showing both sides on tap.
 */
@Composable
private fun LiveCard(words: List<SuggestedVocabulary>) {
    val motion = Theme.motion
    val reduced = motion.reduced
    var index by rememberSaveable { mutableIntStateOf(0) }
    var isTurned by rememberSaveable { mutableStateOf(false) }
    var isPlaying by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(isPlaying, reduced) {
        if (!isPlaying || reduced) return@LaunchedEffect
        while (true) {
            if (!isTurned) {
                delay(FRONT_MS)
                isTurned = true
            }
            if (index == words.lastIndex) break
            delay(BACK_MS)
            isTurned = false
            index++
        }
        isPlaying = false
    }

    AnimatedContent(
        targetState = index,
        transitionSpec = {
            fadeIn(tween(motion.durationMedium)) + scaleIn(tween(motion.durationMedium), INCOMING_SCALE) togetherWith
                slideOutVertically(tween(motion.durationMedium)) { -it / 2 } + fadeOut(tween(motion.durationShort))
        },
        label = "welcome_card",
    ) { shown ->
        WelcomeCard(
            word = words[shown],
            // A leaving card keeps the side it was on
            isTurned = if (shown == index) isTurned else true,
            onTurn = {
                isPlaying = false
                if (isTurned && index < words.lastIndex) {
                    isTurned = false
                    index++
                } else {
                    isTurned = !isTurned
                }
            },
        )
    }
}

@Composable
private fun WelcomeCard(word: SuggestedVocabulary, isTurned: Boolean, onTurn: () -> Unit) {
    val rotation by animateFloatAsState(
        if (isTurned) HALF_TURN else 0f,
        tween(Theme.motion.durationLong),
        label = "welcome_turn",
    )
    val showsBack = rotation > EDGE_ON
    val shape = RoundedCornerShape(Theme.shapes.wordCard)
    // Same colours as the review card
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val cardColor = if (isDark) colors.surfaceContainerHigh else colors.surfaceContainerLowest
    Card(
        modifier = Modifier
            .widthIn(max = CardMaxWidth)
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = CAMERA_DISTANCE * density
            }
            .clip(shape)
            .clickable(onClick = onTurn)
            .clearAndSetSemantics { contentDescription = "${word.originalWord}, ${word.translation}" },
        shape = shape,
        elevation = CardDefaults.cardElevation(defaultElevation = Theme.elevation.medium),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(
            Theme.dimensions.borderWidth,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = Theme.opacity.overlay),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CardMinHeight)
                .graphicsLayer { if (showsBack) rotationY = HALF_TURN }
                .padding(Theme.spacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StageMeter(level = if (showsBack) 1 else 0, stage = WordStage.New)
                Text(
                    word.targetLanguage.localizedName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.padding(vertical = Theme.spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            ) {
                Text(word.originalWord, style = Theme.word.hero, textAlign = TextAlign.Center)
                // Always laid out, so the card doesn't change size as it turns
                Text(
                    word.translation,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = if (showsBack) 1f else 0f },
                )
            }
        }
    }
}
