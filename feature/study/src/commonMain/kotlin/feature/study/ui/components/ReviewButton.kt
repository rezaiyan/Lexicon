package feature.study.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import theme.Theme

/** Rating button: the answer over when the word returns. It keeps its colours while disabled, so it never blinks. */
@Composable
fun ReviewButton(
    text: String,
    subText: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 68.dp),
        shape = RoundedCornerShape(Theme.shapes.extraLarge),
        colors = ButtonDefaults.buttonColors(containerColor, contentColor, containerColor, contentColor),
        contentPadding = PaddingValues(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(text = subText, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}
