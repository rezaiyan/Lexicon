package data.conversation

import core.common.Try
import core.common.getOrThrow
import core.error.DomainError
import data.conversation.remote.ConversationOptionsDto
import data.conversation.remote.ConversationRemoteDataSource
import data.conversation.remote.ConversationTurnRequest
import data.conversation.remote.StartConversationRequest
import data.core.network.client.ApiClient
import data.core.network.mapper.ApiResponseMapper
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConversationRemoteDataSourceTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun dataSource(engine: MockEngine) = ConversationRemoteDataSource(
        ApiClient("https://api.test", HttpClient(engine) { install(ContentNegotiation) { json(json) } }, ApiResponseMapper())
    )

    @Test
    fun `start sends the setup in the server field names and parses the opening`() = runTest {
        var url = ""
        var sent = ""
        val engine = MockEngine { request ->
            url = request.url.toString()
            sent = (request.body as TextContent).text
            respond(
                """{"success":true,"data":{"sessionId":3,"opening":{"reply":"Hallo!","correction":null},
                    "focusWords":["Hund"]}}""",
                HttpStatusCode.Created,
                jsonHeaders(),
            )
        }

        val result = dataSource(engine).start(
            StartConversationRequest(
                clientSessionId = "s-1",
                language = "de",
                nativeLanguage = "en",
                level = "B1",
                scenario = "CAFE",
                options = ConversationOptionsDto(corrections = true, dueWords = false, recap = true),
            ),
        )

        assertTrue(url.endsWith("/conversations"), url)
        val body = json.parseToJsonElement(sent).jsonObject
        assertEquals("CAFE", body["scenario"]?.jsonPrimitive?.content)
        assertEquals(false, body["options"]?.jsonObject?.get("dueWords")?.jsonPrimitive?.boolean)
        val start = (result as Try.Success).value
        assertEquals(3L, start.sessionId)
        assertEquals("Hallo!", start.opening.reply)
        assertEquals(listOf("Hund"), start.focusWords)
    }

    @Test
    fun `current parses the open conversation and nothing open`() = runTest {
        suspend fun currentFor(data: String) = dataSource(
            MockEngine { respond("""{"success":true,"data":$data}""", HttpStatusCode.OK, jsonHeaders()) },
        ).current().getOrThrow().conversation

        val open = currentFor(
            """{"conversation":{"sessionId":3,"language":"de","nativeLanguage":"en","level":"B1","scenario":"CAFE",
                "options":{"corrections":true,"dueWords":true,"recap":true},"opening":"Hallo!","focusWords":[],
                "turnsLeft":19,"turns":[{"text":"Hi","reply":"Na?","correction":null}]}}""",
        )

        assertEquals("Na?", open?.turns?.single()?.reply)
        assertEquals(null, currentFor("""{"conversation":null}"""))
    }

    @Test
    fun `an ended session surfaces as a 410 server error`() = runTest {
        val engine = MockEngine {
            respond(
                """{"success":false,"message":"This conversation has ended","code":"CONVERSATION_EXPIRED"}""",
                HttpStatusCode.Gone,
                jsonHeaders(),
            )
        }

        val result = dataSource(engine).turn(3, ConversationTurnRequest("t-1", "Hallo"))

        val error = (result as Try.Failure).throwable
        assertEquals(DomainError.Network.ServerError(410), error)
    }

    @Test
    fun `used-up turns are told apart from other conflicts by their code`() = runTest {
        suspend fun errorFor(body: String): Throwable {
            val engine = MockEngine { respond(body, HttpStatusCode.Conflict, jsonHeaders()) }
            return (dataSource(engine).turn(3, ConversationTurnRequest("t-1", "Hallo")) as Try.Failure).throwable
        }

        assertEquals(
            DomainError.Commerce.ConversationBlockUsedUp,
            errorFor("""{"success":false,"code":"CONVERSATION_BLOCK_USED_UP"}"""),
        )
        assertEquals(DomainError.Network.ServerError(409), errorFor("""{"success":false}"""))
    }
}
