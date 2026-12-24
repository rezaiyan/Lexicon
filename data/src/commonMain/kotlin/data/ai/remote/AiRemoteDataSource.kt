package data.ai.remote

import data.ai.remote.model.ExampleSentenceRequest
import data.ai.remote.model.ExampleSentenceResponse
import data.ai.remote.model.ExtractWordsRequest
import data.ai.remote.model.ExtractWordsResponse
import data.ai.remote.model.SuggestWordsRequest
import data.ai.remote.model.SuggestWordsResponse
import data.ai.remote.model.TranslateTextRequest
import data.ai.remote.model.TranslateTextResponse
import data.core.network.client.ApiClient
import core.common.Try
import core.common.exceptionOrNull
import core.error.DomainError
import data.core.network.error.ApiErrorCode
import io.ktor.client.request.header
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * AI endpoints: words from a photo (`/ai/extract-words`), topic suggestions (`/ai/suggest-vocabulary`)
 * a single translation (`/ai/translate-text`) and an example sentence (`/ai/example-sentence`).
 */
class AiRemoteDataSource(
    private val apiClient: ApiClient
) : IAiRemoteDataSource {

    override suspend fun extractWords(request: ExtractWordsRequest, requestId: String): Try<ExtractWordsResponse> =
        postPaid("/ai/extract-words", request, requestId)

    override suspend fun suggestWords(request: SuggestWordsRequest, requestId: String): Try<SuggestWordsResponse> =
        postPaid("/ai/suggest-vocabulary", request, requestId)

    override suspend fun translate(request: TranslateTextRequest, requestId: String): Try<TranslateTextResponse> =
        postPaid("/ai/translate-text", request, requestId)

    override suspend fun exampleSentence(
        request: ExampleSentenceRequest,
        requestId: String,
    ): Try<ExampleSentenceResponse> =
        postPaid("/ai/example-sentence", request, requestId)

    /**
     * Posts a call that costs credits. When the server is still working on the same [requestId] (the
     * connection was lost and this is the retry), waits and asks again until the answer is there.
     */
    private suspend inline fun <reified T> postPaid(path: String, request: Any, requestId: String): Try<T> {
        var result = postOnce<T>(path, request, requestId)
        for (wait in StillRunningWaits) {
            if (!result.isStillRunning()) return result
            delay(wait)
            result = postOnce(path, request, requestId)
        }
        return if (result.isStillRunning()) Try.failure(DomainError.Network.Timeout) else result
    }

    private suspend inline fun <reified T> postOnce(path: String, request: Any, requestId: String): Try<T> =
        apiClient.postNotNull(path, request) { header(IDEMPOTENCY_KEY, requestId) }

    private fun Try<*>.isStillRunning(): Boolean =
        (exceptionOrNull() as? DomainError.Network.ServerError)?.errorCode == ApiErrorCode.REQUEST_IN_PROGRESS

    private companion object {
        const val IDEMPOTENCY_KEY = "Idempotency-Key"

        /** Under two minutes, longer than an AI call normally takes; growing, because every ask counts as a call. */
        val StillRunningWaits = listOf(3, 6, 9, 12, 15, 15, 15, 15, 15).map { it.seconds }
    }
}
