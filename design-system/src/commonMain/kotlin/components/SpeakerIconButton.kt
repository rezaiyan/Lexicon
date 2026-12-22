package components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import theme.Theme

/** Hear the word of a list row. The spinner covers fetching the voice the first time. */
@Composable
fun SpeakerIconButton(contentDescription: String, isLoading: Boolean, isSpeaking: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(Theme.dimensions.iconSizeMedium), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = contentDescription,
                tint = if (isSpeaking) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(Theme.dimensions.iconSizeMedium),
            )
        }
    }
}
