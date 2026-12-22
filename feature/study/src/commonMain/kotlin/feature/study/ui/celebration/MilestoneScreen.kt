package feature.study.ui.celebration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import components.PrimaryButton
import components.StatNumber
import components.animation.ConfettiOverlay
import components.sheet.SheetTextButton
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.keep_going
import lexicon.resources.generated.resources.milestone_body
import lexicon.resources.generated.resources.milestone_label
import lexicon.resources.generated.resources.share
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** [words] known for the first time: the number, once, big. */
@Composable
fun MilestoneScreen(words: Int, onShare: (ImageBitmap) -> Unit, onClose: () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(Theme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MomentCard(capture = layer) {
                        StatNumber(words, style = MaterialTheme.typography.displayLarge, color = Color.White)
                        Text(
                            text = stringResource(Res.string.milestone_label),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(Res.string.milestone_body),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
                PrimaryButton(
                    text = stringResource(Res.string.share),
                    onClick = { scope.launch { onShare(layer.toImageBitmap()) } },
                )
                SheetTextButton(text = stringResource(Res.string.keep_going), onClick = onClose)
            }
        }
        ConfettiOverlay(modifier = Modifier.matchParentSize())
    }
}
