package presentation.ui.components.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import components.BrandFilterChip
import components.BrandSegmentedRow
import components.GeneratingProgress
import components.PrimaryButton
import components.sheet.SheetPage
import components.sheet.SheetSectionLabel
import domain.onboarding.model.ProficiencyLevel
import feature.addwords.source.AiSuggestState
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.advanced
import lexicon.resources.generated.resources.ai_generating_request
import lexicon.resources.generated.resources.ai_wizard_describe_highlight
import lexicon.resources.generated.resources.ai_wizard_describe_subtitle
import lexicon.resources.generated.resources.ai_wizard_describe_title
import lexicon.resources.generated.resources.ai_wizard_generate_count
import lexicon.resources.generated.resources.ai_wizard_generate_words
import lexicon.resources.generated.resources.ai_wizard_how_many
import lexicon.resources.generated.resources.ai_wizard_or_topics
import lexicon.resources.generated.resources.beginner
import lexicon.resources.generated.resources.generating_step_1
import lexicon.resources.generated.resources.generating_step_2
import lexicon.resources.generated.resources.generating_step_3
import lexicon.resources.generated.resources.generating_step_4
import lexicon.resources.generated.resources.generating_title
import lexicon.resources.generated.resources.intermediate
import lexicon.resources.generated.resources.topic_academic
import lexicon.resources.generated.resources.topic_arts
import lexicon.resources.generated.resources.topic_business
import lexicon.resources.generated.resources.topic_daily_life
import lexicon.resources.generated.resources.topic_food
import lexicon.resources.generated.resources.topic_health
import lexicon.resources.generated.resources.topic_nature
import lexicon.resources.generated.resources.topic_sports
import lexicon.resources.generated.resources.topic_technology
import lexicon.resources.generated.resources.topic_travel
import lexicon.resources.generated.resources.topics_selected
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.Language
import utils.localizedName

internal val ProficiencyLevel.title: StringResource
    get() = when (this) {
        ProficiencyLevel.BEGINNER -> Res.string.beginner
        ProficiencyLevel.INTERMEDIATE -> Res.string.intermediate
        ProficiencyLevel.ADVANCED -> Res.string.advanced
    }

/** Topic value (sent to the AI in English) to its chip icon and translated label. */
private val Topics: Map<String, Pair<ImageVector, StringResource>> = mapOf(
    "Daily Life" to (Icons.Rounded.Home to Res.string.topic_daily_life),
    "Travel" to (Icons.Rounded.Flight to Res.string.topic_travel),
    "Business" to (Icons.Rounded.Work to Res.string.topic_business),
    "Food" to (Icons.Rounded.Restaurant to Res.string.topic_food),
    "Technology" to (Icons.Rounded.Memory to Res.string.topic_technology),
    "Sports" to (Icons.Rounded.SportsSoccer to Res.string.topic_sports),
    "Health" to (Icons.Rounded.Favorite to Res.string.topic_health),
    "Arts" to (Icons.Rounded.Palette to Res.string.topic_arts),
    "Nature" to (Icons.Rounded.Eco to Res.string.topic_nature),
    "Academic" to (Icons.Rounded.School to Res.string.topic_academic),
)

/**
 * "What do you want to learn?": the learner describes it in their own words (with quick picks and
 * starters in [guidance]), and/or picks topics, which [guidance] places under the description.
 * Everything is optional.
 *
 * @param cost credits generating costs as currently set up (guided or not); null while unknown.
 */
@Composable
internal fun AiTopicsStep(
    learning: Language,
    native: Language,
    onChangeLanguage: () -> Unit,
    topics: List<String>,
    selectedTopics: Set<String>,
    count: Int?,
    /** The learner wrote what they want, maybe with a number of their own: the button names none then. */
    hasOwnWords: Boolean,
    error: String?,
    cost: Int?,
    onToggleTopic: (String) -> Unit,
    onCount: (Int) -> Unit,
    onGenerate: () -> Unit,
    generateEnabled: Boolean = true,
    guidance: @Composable (topics: @Composable () -> Unit) -> Unit = { it() },
) {
    SheetPage(
        title = stringResource(Res.string.ai_wizard_describe_title),
        highlight = stringResource(Res.string.ai_wizard_describe_highlight),
        subtitle = stringResource(Res.string.ai_wizard_describe_subtitle),
        // Chosen before generating: the words are made and translated for this pair
        headerAccessory = { LanguagePairChip(source = learning, target = native, onClick = onChangeLanguage) },
        footer = {
            // In the sticky footer, next to the button that caused it: the page is long, and after a
            // failed generate it comes back scrolled to the top
            ErrorMessage(error)
            if (selectedTopics.isNotEmpty()) {
                Text(
                    stringResource(Res.string.topics_selected, selectedTopics.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PrimaryButton(
                text = actionWithCost(generateLabel(count.takeUnless { hasOwnWords }), cost),
                onClick = onGenerate,
                enabled = generateEnabled,
                icon = Icons.Rounded.AutoAwesome,
            )
        },
    ) {
        guidance { TopicChips(topics, selectedTopics, onToggleTopic) }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            SheetSectionLabel(stringResource(Res.string.ai_wizard_how_many))
            BrandSegmentedRow(
                labels = AiSuggestState.CountOptions.map(Int::toString),
                selectedIndex = AiSuggestState.CountOptions.indexOf(count),
                onSelect = { onCount(AiSuggestState.CountOptions[it]) },
            )
        }
    }
}

@Composable
private fun generateLabel(count: Int?): String =
    count?.let { stringResource(Res.string.ai_wizard_generate_count, it) }
        ?: stringResource(Res.string.ai_wizard_generate_words)

/** Topics as compact chips that wrap: another way to say what to learn, not the page's centrepiece. */
@Composable
private fun TopicChips(topics: List<String>, selectedTopics: Set<String>, onToggleTopic: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        SheetSectionLabel(stringResource(Res.string.ai_wizard_or_topics))
        QuickPickFlow(topics) { topic ->
            val known = Topics[topic]
            BrandFilterChip(
                label = known?.let { stringResource(it.second) } ?: topic,
                selected = topic in selectedTopics,
                onClick = { onToggleTopic(topic) },
                leadingIcon = {
                    Icon(
                        known?.first ?: Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(Theme.dimensions.iconSizeSmall),
                    )
                },
            )
        }
    }
}

private val GeneratingSteps = listOf(
    Res.string.generating_step_1,
    Res.string.generating_step_2,
    Res.string.generating_step_3,
    Res.string.generating_step_4,
)

/** Long enough to recognise the request, short enough for two lines under the progress. */
private const val MAX_REQUEST_SUMMARY = 80

private fun String.ellipsized(max: Int) = if (length <= max) this else take(max - 1).trimEnd() + "…"

/** Shown while suggestions are generated, with what the learner asked for. */
@Composable
internal fun AiGeneratingContent(
    learning: Language?,
    level: ProficiencyLevel?,
    topics: Set<String>,
    request: String? = null,
) {
    val quoted = request?.let { stringResource(Res.string.ai_generating_request, it.ellipsized(MAX_REQUEST_SUMMARY)) }
    val summary = listOfNotNull(
        listOfNotNull(
            learning?.localizedName,
            level?.let { stringResource(it.title) },
            topics.takeIf { it.isNotEmpty() }?.joinToString(", "),
        ).joinToString(" · ").ifEmpty { null },
        quoted,
    ).joinToString("\n")

    GeneratingProgress(
        title = stringResource(Res.string.generating_title),
        steps = GeneratingSteps.map { stringResource(it) },
        summary = summary,
        modifier = Modifier.padding(horizontal = Theme.spacing.xl, vertical = Theme.spacing.lg),
    )
}
