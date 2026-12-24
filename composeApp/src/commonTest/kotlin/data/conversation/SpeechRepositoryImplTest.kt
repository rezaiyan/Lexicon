package data.conversation

import asr.ASR_SAMPLE_RATE
import asr.AsrModelPaths
import asr.IAsrEngine
import asr.IAsrModelFiles
import asr.IMicrophone
import asr.VAD_MAX_SPEECH_SECONDS
import asr.asrModelPaths
import domain.conversation.model.SpeechEvent
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SpeechRepositoryImplTest {

    private val cutByLength = (VAD_MAX_SPEECH_SECONDS * ASR_SAMPLE_RATE).toInt()
    private val endedByPause = 3 * ASR_SAMPLE_RATE

    @Test
    fun `listen when long speech is cut mid sentence keeps the rest of it`() = runTest {
        val engine = ScriptedEngine(
            segments = mapOf(2 to cutByLength, 5 to endedByPause),
            speaking = setOf(1, 3, 4),
            texts = listOf("Gestern war ich", "auf dem Markt."),
        )

        assertEquals(SpeechEvent.Heard("Gestern war ich auf dem Markt."), repository(engine).listen("de").last())
    }

    @Test
    fun `listen when the learner stops right after a cut ends the turn`() = runTest {
        val engine = ScriptedEngine(mapOf(2 to cutByLength), speaking = setOf(1), texts = listOf("Das war alles."))

        assertEquals(SpeechEvent.Heard("Das war alles."), repository(engine).listen("de").last())
    }

    @Test
    fun `listen when speech ends with a pause does not wait for more`() = runTest {
        val engine = ScriptedEngine(
            segments = mapOf(2 to endedByPause, 4 to endedByPause),
            speaking = setOf(1, 3),
            texts = listOf("Hallo.", "Zu spät."),
        )

        assertEquals(SpeechEvent.Heard("Hallo."), repository(engine).listen("de").last())
    }

    @Test
    fun `listen when the microphone goes silent fails instead of waiting forever`() = runTest {
        val stalled = object : IMicrophone {
            override fun audio(): Flow<FloatArray> = flow { awaitCancellation() }
        }
        val engine = ScriptedEngine(emptyMap(), speaking = emptySet(), texts = emptyList())

        assertFailsWith<IllegalStateException> { repository(engine, stalled).listen("de").last() }
    }

    private suspend fun TestScope.repository(
        engine: IAsrEngine,
        microphone: IMicrophone = HalfSecondChunks,
    ): SpeechRepositoryImpl =
        SpeechRepositoryImpl(engine, microphone, NoFiles, StandardTestDispatcher(testScheduler))
            .also { it.prepare() }

    private object HalfSecondChunks : IMicrophone {
        override fun audio(): Flow<FloatArray> = List(20) { FloatArray(ASR_SAMPLE_RATE / 2) }.asFlow()
    }

    private object NoFiles : IAsrModelFiles {
        override val paths = asrModelPaths("")
        override suspend fun isPresent() = true
        override fun download(): Flow<Float> = emptyFlow()
    }

    /** [segments]: which microphone chunk (from 1) completes a segment, and its length in samples. */
    private class ScriptedEngine(
        private val segments: Map<Int, Int>,
        private val speaking: Set<Int>,
        texts: List<String>,
    ) : IAsrEngine {
        private val texts = ArrayDeque(texts)
        private var chunk = 0
        override var isLoaded = false

        override fun load(paths: AsrModelPaths) {
            isLoaded = true
        }

        override fun resetVad() = Unit

        override fun acceptAudio(samples: FloatArray): FloatArray? = segments[++chunk]?.let { FloatArray(it) }

        override fun isSpeechDetected() = chunk in speaking

        override fun transcribe(samples: FloatArray, languageCode: String): String = texts.removeFirst()

        override fun release() = Unit
    }
}
