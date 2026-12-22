package data.sharing

import core.common.Try
import core.common.getOrThrow
import data.core.network.client.ApiClient
import data.core.network.mapper.ApiResponseMapper
import domain.word.add.model.LanguagePair
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import utils.Language

/** Against the server's real response shapes. */
class SharingRepositoryImplTest {

    private var status = HttpStatusCode.OK
    private var body = ""
    private val requests = mutableListOf<String>()
    private val engine = MockEngine { request ->
        requests += "${request.method.value} ${request.url.encodedPath}"
        respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
    }
    private val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
    private val repository =
        SharingRepositoryImpl(SharingRemoteDataSource(ApiClient("https://api.test", client, ApiResponseMapper())))

    @Test
    fun `a shared word is learned in its target language and unknown languages are marked`() = runTest {
        body = """{"success":true,"data":{"name":"Food","words":[
            {"originalWord":"das Brot","translation":"bread","sourceLanguage":"en","targetLanguage":"de"},
            {"originalWord":"brød","translation":"bread","sourceLanguage":"en","targetLanguage":"da"}]}}"""

        val list = repository.openList("tok").getOrThrow()

        assertEquals("GET /shared-lists/tok", requests.single())
        assertEquals(LanguagePair(Language.GERMAN, Language.ENGLISH), list.words[0].languages)
        assertNull(list.words[1].languages)
    }

    @Test
    fun `a tag that isn't shared has no link`() = runTest {
        body = """{"success":true}"""

        assertNull(repository.tagLink(4).getOrThrow())
    }

    @Test
    fun `invites are null while the server has them off`() = runTest {
        body = """{"success":true,"data":{"enabled":false,"credits":0,"joined":0,"rewarded":0,"remaining":0}}"""

        assertNull(repository.invites().getOrThrow())
    }

    @Test
    fun `an invite code is kept until the server took it`() = runTest {
        repository.rememberInvite("abc123")
        status = HttpStatusCode.InternalServerError
        assertTrue(repository.acceptPendingInvite() is Try.Failure)
        assertEquals("abc123", repository.pendingInvite.value)

        status = HttpStatusCode.OK
        body = """{"success":true,"data":{"accepted":true}}"""
        assertTrue(repository.acceptPendingInvite().getOrThrow())
        assertNull(repository.pendingInvite.value)
    }
}
