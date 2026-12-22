package feature.subscription.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import feature.subscription.model.PremiumUses
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.paywall_feature_ai_credits
import lexicon.resources.generated.resources.paywall_feature_ai_credits_generic
import lexicon.resources.generated.resources.paywall_use_count
import lexicon.resources.generated.resources.paywall_use_example
import lexicon.resources.generated.resources.paywall_use_partner
import lexicon.resources.generated.resources.paywall_use_photo
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/**
 * Premium is credits, which say nothing by themselves: this shows what they do, each on the learner's
 * own words, with how often it fits in a month.
 */
@Composable
internal fun PremiumUsesSection(monthlyAiCredits: Int?, uses: PremiumUses) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Text(
            text = monthlyAiCredits
                ?.let { stringResource(Res.string.paywall_feature_ai_credits, it) }
                ?: stringResource(Res.string.paywall_feature_ai_credits_generic),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        UseCard(Icons.Rounded.PhotoCamera, stringResource(Res.string.paywall_use_photo), uses.photos) {
            if (uses.words.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
                ) {
                    uses.words.forEach { word -> Sample(word, RoundedCornerShape(Theme.shapes.small)) }
                }
            }
        }
        UseCard(Icons.Rounded.FormatQuote, stringResource(Res.string.paywall_use_example), uses.examples) {
            uses.sentence?.let { Text(text = it, style = Theme.word.example) }
        }
        UseCard(Icons.Rounded.Mic, stringResource(Res.string.paywall_use_partner), uses.talks) {
            uses.words.lastOrNull()?.let { word ->
                val corner = Theme.shapes.medium
                Sample("$word?", RoundedCornerShape(corner, corner, corner, Theme.shapes.extraSmall))
            }
        }
    }
}

@Composable
private fun UseCard(icon: ImageVector, title: String, perMonth: Int?, sample: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(Theme.shapes.large))
            .padding(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Theme.dimensions.iconSizeMedium),
            )
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (perMonth != null) {
                    Text(
                        text = stringResource(Res.string.paywall_use_count, perMonth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        sample()
    }
}

/** A word of the learner's own, in the face words have everywhere else. */
@Composable
private fun Sample(text: String, shape: Shape) {
    Text(
        text = text,
        style = Theme.word.row,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, shape)
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    )
}
