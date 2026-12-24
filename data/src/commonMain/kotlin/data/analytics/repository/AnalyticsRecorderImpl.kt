package data.analytics.repository

import core.common.Try
import data.analytics.local.IAnalyticsLocalQueue
import data.analytics.remote.IAnalyticsStatsDataSource
import data.analytics.remote.model.SyncAnalyticsRequest
import data.analytics.remote.model.SyncReviewEventRequest
import data.analytics.remote.model.SyncSessionRequest
import domain.analytics.model.ReviewEventParams
import domain.analytics.repository.IAnalyticsRecorder
import domain.credits.ICreditsRepository
import expects.logNetwork
import kotlin.time.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Analytics recorder that buffers events during a session and syncs to the backend when the
 * session ends. Failed syncs are persisted to SQLDelight so they survive app restarts and are
 * retried on the next session end.
 */
class AnalyticsRecorderImpl(
    private val remoteDataSource: IAnalyticsStatsDataSource,
    private val localQueue: IAnalyticsLocalQueue,
    private val credits: ICreditsRepository,
) : IAnalyticsRecorder {

    private data class SessionData(
        val sessionId: String,
        val reviewType: String,
        val startedAt: Long,
        val events: MutableList<SyncReviewEventRequest> = mutableListOf(),
    )

    private val mutex = Mutex()
    private val sessions: MutableMap<String, SessionData> = mutableMapOf()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun startSession(
        sessionId: String,
        reviewType: String,
        startedAt: Long,
    ): Try<Unit> {
        mutex.withLock {
            sessions[sessionId] = SessionData(
                sessionId = sessionId,
                reviewType = reviewType,
                startedAt = startedAt,
            )
        }
        return Try.success(Unit)
    }

    override suspend fun endSession(
        sessionId: String,
        endedAt: Long,
        durationMs: Long,
        totalCards: Int,
        correctCount: Int,
        incorrectCount: Int,
        completedNormally: Boolean,
    ): Try<Unit> {
        val session = mutex.withLock { sessions.remove(sessionId) } ?: return Try.success(Unit)

        // Skip sessions where the user backed out immediately (0 cards, 0 events) to avoid
        // polluting analytics with empty sessions from ReviewViewModel.onCleared().
        if (totalCards == 0 && session.events.isEmpty()) return Try.success(Unit)

        val newRequest = SyncAnalyticsRequest(
            sessions = listOf(
                SyncSessionRequest(
                    clientSessionId = session.sessionId,
                    startedAt = session.startedAt,
                    endedAt = endedAt,
                    durationMs = durationMs,
                    totalCards = totalCards,
                    correctCount = correctCount,
                    incorrectCount = incorrectCount,
                    reviewType = session.reviewType,
                    completedNormally = completedNormally,
                    events = session.events.toList(),
                )
            )
        )

        // Persist to local queue before attempting sync so the session survives an app restart on failure
        localQueue.insertRequest(
            requestJson = json.encodeToString(newRequest),
            createdAt = Clock.System.now().toEpochMilliseconds(),
        )

        // Load all pending requests (includes the one just inserted + any from prior failures)
        val allRequestJsons = localQueue.getAllRequests()
        val allSessions = allRequestJsons
            .mapNotNull { requestJson ->
                runCatching { json.decodeFromString<SyncAnalyticsRequest>(requestJson) }
                    .getOrNull()
            }
            .flatMap { it.sessions }

        val combinedRequest = SyncAnalyticsRequest(sessions = allSessions)

        return remoteDataSource.syncSessions(combinedRequest).let { result ->
            when (result) {
                is Try.Success -> {
                    localQueue.clearQueue()
                    credits.invalidate() // a finished round may have earned a credit
                    logNetwork(
                        "AnalyticsRecorder",
                        "Session ${session.sessionId} sent to backend (${allRequestJsons.size} total in batch)",
                    )
                    Try.success(Unit)
                }
                is Try.Failure -> {
                    logNetwork(
                        "AnalyticsRecorder",
                        "Failed to send session: ${result.throwable.message}. Persisted for retry on next session.",
                    )
                    Try.success(Unit)
                }
            }
        }
    }

    override suspend fun retryPendingSync(): Try<Unit> {
        val allRequestJsons = localQueue.getAllRequests()
        if (allRequestJsons.isEmpty()) return Try.success(Unit)

        val allSessions = allRequestJsons
            .mapNotNull { runCatching { json.decodeFromString<SyncAnalyticsRequest>(it) }.getOrNull() }
            .flatMap { it.sessions }

        if (allSessions.isEmpty()) {
            localQueue.clearQueue()
            return Try.success(Unit)
        }

        return remoteDataSource.syncSessions(SyncAnalyticsRequest(sessions = allSessions)).let { result ->
            when (result) {
                is Try.Success -> {
                    localQueue.clearQueue()
                    credits.invalidate() // a finished round may have earned a credit
                    logNetwork("AnalyticsRecorder", "Retry sync succeeded: ${allSessions.size} sessions sent")
                    Try.success(Unit)
                }
                is Try.Failure -> {
                    logNetwork(
                        "AnalyticsRecorder",
                        "Retry sync failed: ${result.throwable.message}. Will retry next time.",
                    )
                    Try.success(Unit)
                }
            }
        }
    }

    override suspend fun recordReviewEvent(params: ReviewEventParams): Try<Unit> {
        mutex.withLock {
            sessions[params.sessionId]?.events?.add(
                SyncReviewEventRequest(
                    wordId = params.wordId.toLong(),
                    wordText = params.wordText,
                    wordTranslation = params.wordTranslation,
                    sourceLanguage = params.sourceLanguage,
                    targetLanguage = params.targetLanguage,
                    rating = params.rating,
                    previousLevel = params.previousLevel,
                    newLevel = params.newLevel,
                    responseTimeMs = params.responseTimeMs,
                    reviewedAt = params.reviewedAt,
                )
            )
        }
        return Try.success(Unit)
    }
}
