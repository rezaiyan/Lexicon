package components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import components.sheet.ConfirmDialog
import components.sheet.SheetTextButton
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.cancel
import lexicon.resources.generated.resources.report_answer
import lexicon.resources.generated.resources.report_message
import lexicon.resources.generated.resources.report_send
import lexicon.resources.generated.resources.report_sent
import lexicon.resources.generated.resources.report_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** A small flag next to an AI answer. Asks first, then stays marked as reported. */
@Composable
fun ReportIconButton(onReport: () -> Unit, modifier: Modifier = Modifier) = Report(onReport) { reported, ask ->
    IconButton(onClick = ask, enabled = !reported, modifier = modifier) {
        Icon(
            if (reported) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
            contentDescription = stringResource(if (reported) Res.string.report_sent else Res.string.report_answer),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Theme.dimensions.iconSizeSmall),
        )
    }
}

/** The same as a text button, for a whole page of AI text. */
@Composable
fun ReportTextButton(text: String, onReport: () -> Unit, modifier: Modifier = Modifier) =
    Report(onReport) { reported, ask ->
        SheetTextButton(
            text = if (reported) stringResource(Res.string.report_sent) else text,
            onClick = ask,
            enabled = !reported,
            modifier = modifier,
        )
    }

@Composable
private fun Report(onReport: () -> Unit, button: @Composable (reported: Boolean, ask: () -> Unit) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var reported by rememberSaveable { mutableStateOf(false) }
    button(reported) { asking = true }
    if (asking) {
        ConfirmDialog(
            icon = Icons.Rounded.Flag,
            title = stringResource(Res.string.report_title),
            message = stringResource(Res.string.report_message),
            confirmText = stringResource(Res.string.report_send),
            onConfirm = {
                asking = false
                reported = true
                onReport()
            },
            dismissText = stringResource(Res.string.cancel),
            onDismiss = { asking = false },
        )
    }
}
