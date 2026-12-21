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

interface IAiRemoteDataSource {
    suspend fun extractWords(request: ExtractWordsRequest): Try<ExtractWordsResponse>

    suspend fun suggestWords(request: SuggestWordsRequest): Try<SuggestWordsResponse>

    suspend fun translate(request: TranslateTextRequest): Try<TranslateTextResponse>

    suspend fun exampleSentence(request: ExampleSentenceRequest): Try<ExampleSentenceResponse>
}
