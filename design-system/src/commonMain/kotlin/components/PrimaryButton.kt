package components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.sheet.ButtonLabel
import theme.Theme

/**
 * The one main button: what to do next. At most one per screen or sheet. [badge] is a short count
 * after the label. Pass error colors only for destructive actions.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null,
    badge: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier.fillMaxWidth().heightIn(min = Theme.dimensions.buttonHeight),
        shape = RoundedCornerShape(Theme.shapes.pill),
        colors = if (isLoading) {
            // Busy, not unavailable: it keeps its colour while the spinner turns.
            ButtonDefaults.buttonColors(disabledContainerColor = containerColor, disabledContentColor = contentColor)
        } else {
            ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
        },
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Theme.dimensions.iconSizeMedium),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            ButtonLabel(text, icon, Modifier.weight(1f, fill = false))
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .padding(start = Theme.spacing.xs)
                        .clip(RoundedCornerShape(Theme.shapes.pill))
                        .background(LocalContentColor.current.copy(alpha = Theme.opacity.dragged))
                        .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxxs),
                )
            }
        }
    }
}
