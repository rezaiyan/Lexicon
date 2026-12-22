package feature.insights.coach

import domain.insights.model.CoachAction
import domain.insights.model.CoachCard
import domain.insights.model.InsightsScreen
import domain.insights.model.Metric
import domain.insights.model.WeeklyHero
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import domain.word.model.ReviewForecast
import feature.insights.coach.model.ChangeUnit
import feature.insights.coach.model.CoachCardUi
import feature.insights.coach.model.DayDotUi
import feature.insights.coach.model.ForecastBarUi
import feature.insights.coach.model.ForecastUi
import feature.insights.coach.model.HeroUi
import feature.insights.coach.model.InsightsUiModel
import feature.insights.coach.model.StagesUi
import feature.insights.coach.model.StatUi
import feature.insights.coach.model.Trend
import kotlin.math.abs
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** Domain → UI. Every spec §6 display rule that is not wording lives here. */
object InsightsUiMapper {

    private val MILESTONES = listOf(10, 25, 50, 100, 250, 500, 1_000, 2_500, 5_000, 10_000)

    /** The next round number of known words to reach; null past the last one. */
    fun nextMilestone(known: Int): Int? = MILESTONES.firstOrNull { it > known }

    fun map(screen: InsightsScreen, dismissed: Set<String>, today: LocalDate, use24Hour: Boolean) = InsightsUiModel(
        hero = screen.hero.toUi(today),
        // A card without an action only restates numbers the hero already shows.
        coach = screen.coach
            .filterNot { it.id in dismissed || it.action == CoachAction.None }
            .map { it.toUi(use24Hour) },
        isNewUser = screen.totalReviews == 0L,
    )

    fun forecast(forecast: ReviewForecast): ForecastUi {
        val max = forecast.days.maxOfOrNull { it.reviews }?.takeIf { it > 0 } ?: 1
        val busiest = forecast.days.drop(1).maxByOrNull { it.reviews }?.takeIf { it.reviews > 0 }
        return ForecastUi(
            dueNow = forecast.dueNow,
            tomorrow = forecast.days.getOrNull(1)?.reviews ?: 0,
            busiest = busiest?.reviews,
            bars = forecast.days.mapIndexed { index, day ->
                ForecastBarUi(
                    isoDay = day.date.dayOfWeek.ordinal + 1,
                    reviews = day.reviews,
                    fraction = day.reviews.toFloat() / max,
                    isToday = index == 0,
                    isBusiest = day == busiest,
                )
            },
        )
    }

    /** Null for an empty library. */
    fun stages(stats: ProgressStats): StagesUi? = StagesUi(
        new = stats.countFor(LearningStage.NEW),
        learning = stats.countFor(LearningStage.LEARNING),
        strong = stats.countFor(LearningStage.STRONG),
        known = stats.countFor(LearningStage.KNOWN),
    ).takeIf { it.total > 0 }

    private fun WeeklyHero.toUi(today: LocalDate) = HeroUi(
        reviews = reviews.toStat(InsightsFormatter.compactCount(reviews.value), ChangeUnit.COUNT, today),
        accuracy = accuracyPct?.let { it.toStat("${it.value}%", ChangeUnit.POINTS, today) },
        leveledUp = leveledUp.toStat(InsightsFormatter.compactCount(leveledUp.value), ChangeUnit.COUNT, today),
        streak = currentStreak,
        week = week.map { day ->
            DayDotUi(
                isoDay = day.date.dayOfWeek.ordinal + 1,
                reviews = day.reviews,
                isToday = day.date == today,
                isFuture = day.date > today,
            )
        },
    )

    /** Three days in, "fewer than last week" says nothing yet, so a drop only shows from Thursday on. */
    private fun Metric.toStat(display: String, unit: ChangeUnit, today: LocalDate): StatUi {
        val isEarly = today.dayOfWeek <= DayOfWeek.WEDNESDAY
        val delta = change?.takeUnless { it < 0 && isEarly }
        return StatUi(
            value = display,
            trend = when {
                delta == null -> null
                delta > 0 -> Trend.UP
                delta < 0 -> Trend.DOWN
                else -> Trend.FLAT
            },
            changeAmount = abs(delta ?: 0),
            unit = unit,
        )
    }

    private fun CoachCard.toUi(use24Hour: Boolean) = CoachCardUi(
        id = id,
        type = type,
        title = title,
        body = body,
        words = words,
        moreWordsCount = moreWordsCount,
        action = action,
        hourLabel = (action as? CoachAction.EnableReminder)?.let { InsightsFormatter.hour(it.hour, use24Hour) },
    )
}
