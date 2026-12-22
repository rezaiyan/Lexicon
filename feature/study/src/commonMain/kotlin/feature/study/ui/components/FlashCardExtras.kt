package feature.study.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.sheet.SheetField
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.review_check_answer
import lexicon.resources.generated.resources.review_example_add
import lexicon.resources.generated.resources.review_example_add_cost
import lexicon.resources.generated.resources.review_example_failed
import lexicon.resources.generated.resources.review_example_no_credits
import lexicon.resources.generated.resources.review_type_answer
import lexicon.resources.generated.resources.review_type_answer_hint
import lexicon.resources.generated.resources.review_typed_right
import lexicon.resources.generated.resources.review_typed_wrong
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

/** Typing the meaning before turning the card. [text] is null until the learner opens the field. */
data class CardTyping(
    val text: String?,
    val correct: Boolean?,
    val onStart: () -> Unit,
    val onChange: (String) -> Unit,
    val onCheck: () -> Unit,
)

/** Writing an example sentence for a word with no note. */
data class CardExampleAction(
    val cost: Int?,
    val loading: Boolean,
    val noCredits: Boolean,
    val failed: Boolean,
    val onAdd: () -> Unit,
)

@Composable
internal fun AnswerField(typing: CardTyping) {
    val text = typing.text
    if (text == null) {
        TextButton(onClick = typing.onStart) { Text(stringResource(Res.string.review_type_answer)) }
        return
    }
    val focus = remember { FocusRequester() }
    // Focus, not a ViewModel effect: the field was just opened by a tap and should take the keyboard.
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // weight on a wrapper: given to SheetField it would land on its inner column and stretch it tall.
        Box(Modifier.weight(1f)) {
            SheetField(
                label = stringResource(Res.string.review_type_answer),
                value = text,
                onValueChange = typing.onChange,
                placeholder = stringResource(Res.string.review_type_answer_hint),
                imeAction = ImeAction.Done,
                onImeAction = typing.onCheck,
                modifier = Modifier.focusRequester(focus),
            )
        }
        TextButton(onClick = typing.onCheck, enabled = text.isNotBlank()) {
            Text(stringResource(Res.string.review_check_answer))
        }
    }
}

@Composable
internal fun TypedResult(typing: CardTyping) {
    val correct = typing.correct ?: return
    Text(
        text = stringResource(
            if (correct) Res.string.review_typed_right else Res.string.review_typed_wrong,
            typing.text.orEmpty(),
        ),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = (if (correct) Theme.colors.success else MaterialTheme.colorScheme.error).legible(),
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun ExampleButton(example: CardExampleAction) {
    when {
        example.loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        example.noCredits -> Note(stringResource(Res.string.review_example_no_credits))
        else -> {
            if (example.failed) Note(stringResource(Res.string.review_example_failed))
            val cost = example.cost?.takeIf { it > 0 }
            TextButton(onClick = example.onAdd) {
                Text(
                    if (cost == null) {
                        stringResource(Res.string.review_example_add)
                    } else {
                        pluralStringResource(Res.plurals.review_example_add_cost, cost, cost)
                    },
                )
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
