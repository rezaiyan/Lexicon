package domain.focus.usecase

import core.common.NoParamUseCase
import core.common.Try
import core.common.UseCase
import domain.focus.LearningFocusPolicy
import domain.focus.model.LearningFocus
import domain.focus.repository.ILearningFocusRepository
import kotlinx.datetime.TimeZone

class SetLearningFocusUseCase(
    private val focusRepository: ILearningFocusRepository,
) : UseCase<LearningFocus, Unit> {
    override suspend operator fun invoke(params: LearningFocus): Try<Unit> =
        focusRepository.setPreference(params)
}

class DismissFocusNudgeUseCase(
    private val focusRepository: ILearningFocusRepository,
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : NoParamUseCase<Unit> {
    suspend operator fun invoke(): Try<Unit> =
        focusRepository.dismissNudge(LearningFocusPolicy.epochDay(nowMillis()))

    override suspend operator fun invoke(params: Unit) = invoke()
}

class AcknowledgeFocusIntroUseCase(
    private val focusRepository: ILearningFocusRepository,
) : NoParamUseCase<Unit> {
    suspend operator fun invoke(): Try<Unit> = focusRepository.acknowledgeIntro()

    override suspend operator fun invoke(params: Unit) = invoke()
}

/** The note about where things moved: read by an existing learner, or not needed by a new one. */
class MarkMovedNoteSeenUseCase(
    private val focusRepository: ILearningFocusRepository,
) : NoParamUseCase<Unit> {
    override suspend operator fun invoke(params: Unit): Try<Unit> = focusRepository.markMovedNoteSeen()
}

/** The note about the credits to try AI with was read, or used. */
class MarkCreditsIntroSeenUseCase(
    private val focusRepository: ILearningFocusRepository,
) : NoParamUseCase<Unit> {
    override suspend operator fun invoke(params: Unit): Try<Unit> = focusRepository.markCreditsIntroSeen()
}

/** Records that the day-done screen was shown today. */
class MarkCelebratedUseCase(
    private val focusRepository: ILearningFocusRepository,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val nowMillis: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
) : NoParamUseCase<Unit> {
    override suspend operator fun invoke(params: Unit): Try<Unit> =
        focusRepository.markCelebrated(localMidnight(nowMillis(), timeZone()))
}
