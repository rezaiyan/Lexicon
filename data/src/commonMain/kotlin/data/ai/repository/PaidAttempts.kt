package data.ai.repository

import core.common.Try
import core.common.exceptionOrNull
import core.error.DomainError
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Gives every paid AI request an id, and the same id again when the same request is repeated before its
 * answer arrived (lost connection, screen left). The server then hands out the answer it already charged
 * for. Once an answer is in, asking again is a new request with a new id.
 */
@OptIn(ExperimentalUuidApi::class)
internal class PaidAttempts {
    private val mutex = Mutex()

    /** Request to id, oldest first. */
    private val unanswered = LinkedHashMap<Any, String>()

    suspend fun <T> send(request: Any, call: suspend (requestId: String) -> Try<T>): Try<T> {
        val requestId = idFor(request)
        val result = call(requestId)
        if (result is Try.Success || result.isIdRefused()) {
            mutex.withLock { if (unanswered[request] == requestId) unanswered.remove(request) }
        }
        return result
    }

    private suspend fun idFor(request: Any): String = mutex.withLock {
        val requestId = unanswered.remove(request) ?: Uuid.random().toString()
        unanswered[request] = requestId
        if (unanswered.size > MAX_UNANSWERED) unanswered.remove(unanswered.keys.first())
        requestId
    }

    /** The server won't take this id for this request; keeping it would fail every retry. */
    private fun Try<*>.isIdRefused(): Boolean =
        (exceptionOrNull() as? DomainError.Network.ServerError)?.code == HTTP_UNPROCESSABLE

    private companion object {
        /** Photo requests hold the picture, so only the latest few are remembered. */
        const val MAX_UNANSWERED = 4
        const val HTTP_UNPROCESSABLE = 422
    }
}
