package feature.onboarding.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import components.GeneratingProgress
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.onboarding_building_title
import lexicon.resources.generated.resources.onboarding_step_choosing
import lexicon.resources.generated.resources.onboarding_step_packing
import lexicon.resources.generated.resources.onboarding_step_translating
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private val BuildingSteps = listOf(
    Res.string.onboarding_step_choosing,
    Res.string.onboarding_step_translating,
    Res.string.onboarding_step_packing,
)

/** Shown after the last question while the extra words are still being made. */
@Composable
internal fun OnboardingBuilding(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GeneratingProgress(
            title = stringResource(Res.string.onboarding_building_title),
            steps = BuildingSteps.map { stringResource(it) },
            modifier = Modifier
                .onboardingContentWidth()
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xxxl),
        )
    }
}
