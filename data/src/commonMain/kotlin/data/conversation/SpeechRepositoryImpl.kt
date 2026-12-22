package data.conversation

import asr.ASR_SAMPLE_RATE
import asr.IAsrEngine
import asr.IAsrModelFiles
import asr.IMicrophone
import core.common.Try
import domain.conversation.model.SpeechEvent
import domain.conversation.repository.ISpeechRepository
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Half duplex: the mic is open only while waiting for the learner, never while the partner speaks,
 * so the partner's voice can't be transcribed as the learner's.
 */
class SpeechRepositoryImpl(
    private val engine: IAsrEngine,
    private val microphone: IMicrophone,
    private val files: IAsrModelFiles,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val silenceTimeout: Duration = 20.seconds,
) : ISpeechRepository {

    // The engine is not thread-safe; one listen, load or release at a time.
    private val lock = Mutex()

    override suspend fun isModelReady(): Boolean = files.isPresent()

    override fun downloadModel(): Flow<Float> = files.download()

    override suspend fun prepare(): Try<Unit> = withContext(dispatcher) {
        lock.withLock { Try { engine.load(files.paths) } }
    }

    override fun listen(languageCode: String): Flow<SpeechEvent> = channelFlow {
        lock.withLock {
            check(engine.isLoaded) { "prepare() first" }
            var outcome: SpeechEvent? = null
            // Noise or a hallucination transcribes to nothing usable: keep listening.
            while (outcome == null) {
                engine.resetVad()
                send(SpeechEvent.Listening)
                val segment = capture { level -> send(SpeechEvent.Hearing(level)) }
                outcome = if (segment == null) {
                    SpeechEvent.Silence
                } else {
                    send(SpeechEvent.Transcribing)
                    // Whisper drops the last word without a little silence after it (Phase 0).
                    val raw = engine.transcribe(segment + FloatArray(TAIL_PAD), languageCode)
                    TranscriptFilter.clean(raw)?.let { SpeechEvent.Heard(it) }
                }
            }
            send(outcome)
        }
    }.flowOn(dispatcher)

    override suspend fun release() = withContext(dispatcher) {
        lock.withLock { engine.release() }
    }

    /** One speech segment, or null after [silenceTimeout] without anyone talking. */
    private suspend fun capture(onSpeech: suspend (level: Float) -> Unit): FloatArray? {
        var quietSince = TimeSource.Monotonic.markNow()
        var speaking = false
        var levelSentAt = TimeSource.Monotonic.markNow()
        val result = microphone.audio().map { chunk ->
            val segment = engine.acceptAudio(chunk)
            val nowSpeaking = engine.isSpeechDetected()
            if (nowSpeaking && (!speaking || levelSentAt.elapsedNow() >= LEVEL_INTERVAL)) {
                levelSentAt = TimeSource.Monotonic.markNow()
                onSpeech(VoiceLevel.of(chunk))
            }
            speaking = nowSpeaking
            if (speaking) quietSince = TimeSource.Monotonic.markNow()
            when {
                segment != null -> Capture.Segment(segment)
                !speaking && quietSince.elapsedNow() > silenceTimeout -> Capture.TimedOut
                else -> null
            }
        }.filterNotNull().first()
        return (result as? Capture.Segment)?.samples
    }

    private sealed interface Capture {
        class Segment(val samples: FloatArray) : Capture
        data object TimedOut : Capture
    }

    private companion object {
        const val TAIL_PAD = ASR_SAMPLE_RATE * 3 / 10

        /** Often enough for a shape to follow the voice; the screen smooths the steps. */
        val LEVEL_INTERVAL = 80.milliseconds
    }
}

/** How loud a chunk of microphone samples (-1..1) sounds, 0 for silence to 1 for a raised voice. */
object VoiceLevel {
    /** RMS of someone talking loudly into a phone; normal speech lands around a third of it. */
    private const val LOUD_RMS = 0.2f

    fun of(samples: FloatArray): Float {
        if (samples.isEmpty()) return 0f
        val rms = sqrt(samples.fold(0f) { sum, sample -> sum + sample * sample } / samples.size)
        // The square root lifts quiet voices, so they move the shape too.
        return sqrt(rms / LOUD_RMS).coerceIn(0f, 1f)
    }
}

/** Drops what Whisper "hears" in noise: captions like [Music], music notes, endless repeats. */
object TranscriptFilter {
    private val NON_SPEECH = Regex("""\[[^\]]*]|\([^)]*\)|\*[^*]*\*|[♪♫]+""")
    private val SPACES = Regex("""\s+""")
    private const val MAX_REPEATS = 3
    private val CREDITS = listOf("amara.org", "subtitles by", "untertitel", "sous-titres")

    fun clean(raw: String): String? {
        val text = raw.replace(NON_SPEECH, " ").replace(SPACES, " ").trim()
        if (text.none { it.isLetterOrDigit() }) return null
        val lower = text.lowercase()
        if (CREDITS.any { it in lower }) return null
        if (longestRun(lower.split(' ').map { it.trim { c -> !c.isLetterOrDigit() } }) > MAX_REPEATS) return null
        return text
    }

    private fun longestRun(tokens: List<String>): Int {
        var best = 0
        var run = 0
        var previous: String? = null
        for (token in tokens) {
            run = if (token == previous) run + 1 else 1
            previous = token
            best = maxOf(best, run)
        }
        return best
    }
}
