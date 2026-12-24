package data.ai.remote

import core.common.Try
import data.ai.remote.model.ExampleSentenceRequest
import data.ai.remote.model.ExampleSentenceResponse
import data.ai.remote.model.ExtractWordsRequest
import data.ai.remote.model.ExtractWordsResponse
import data.ai.remote.model.SuggestWordsRequest
import data.ai.remote.model.SuggestWordsResponse
import data.ai.remote.model.TranslateTextRequest
import data.ai.remote.model.TranslateTextResponse

/**
 * Every call here costs credits. `requestId` names one attempt: sent again with the same request, the
 * server returns the first answer instead of charging a second time.
 */
interface IAiRemoteDataSource {
    suspend fun extractWords(request: ExtractWordsRequest, requestId: String): Try<ExtractWordsResponse>

    suspend fun suggestWords(request: SuggestWordsRequest, requestId: String): Try<SuggestWordsResponse>

    suspend fun translate(request: TranslateTextRequest, requestId: String): Try<TranslateTextResponse>

    suspend fun exampleSentence(request: ExampleSentenceRequest, requestId: String): Try<ExampleSentenceResponse>
}
