package data.conversation

import asr.ASR_SAMPLE_RATE
import asr.IAsrEngine
import asr.IAsrModelFiles
import asr.IMicrophone
import asr.VAD_MAX_SPEECH_SECONDS
import asr.VAD_MIN_SILENCE_SECONDS
import core.common.Try
import domain.conversation.model.SpeechEvent
import domain.conversation.repository.ISpeechRepository
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.timeout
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
                val parts = capture { level -> send(SpeechEvent.Hearing(level)) }
                outcome = if (parts.isEmpty()) {
                    SpeechEvent.Silence
                } else {
                    send(SpeechEvent.Transcribing)
                    parts.map { engine.transcribe(it + FloatArray(TAIL_PAD), languageCode) }
                        .mapNotNull(TranscriptFilter::clean)
                        .takeIf { it.isNotEmpty() }
                        ?.let { SpeechEvent.Heard(it.joinToString(" ")) }
                }
            }
            send(outcome)
        }
    }.flowOn(dispatcher)

    override suspend fun release() = withContext(dispatcher) {
        lock.withLock { engine.release() }
    }

    /**
     * Everything said until the learner pauses, or nothing after [silenceTimeout] without anyone talking.
     * The VAD cuts long speech into parts mid-sentence; the learner is only done once it goes quiet.
     */
    private suspend fun capture(onSpeech: suspend (level: Float) -> Unit): List<FloatArray> {
        var quietSince = TimeSource.Monotonic.markNow()
        var speaking = false
        var levelSentAt = TimeSource.Monotonic.markNow()
        val parts = mutableListOf<FloatArray>()
        var quietSamples = 0
        val boost = VoiceBoost()
        microphone.audio().failWhenStalled().first { chunk ->
            val segment = engine.acceptAudio(boost.apply(chunk))
            val nowSpeaking = engine.isSpeechDetected()
            if (nowSpeaking && (!speaking || levelSentAt.elapsedNow() >= LEVEL_INTERVAL)) {
                levelSentAt = TimeSource.Monotonic.markNow()
                onSpeech(VoiceLevel.of(chunk))
            }
            speaking = nowSpeaking
            if (speaking) quietSince = TimeSource.Monotonic.markNow()
            quietSamples = if (speaking || segment != null) 0 else quietSamples + chunk.size
            segment?.let { parts += it }
            when {
                segment != null -> segment.size < CUT_SHORT_SAMPLES || parts.size == MAX_PARTS
                parts.isNotEmpty() -> quietSamples >= END_OF_TURN_SAMPLES
                else -> !speaking && quietSince.elapsedNow() > silenceTimeout
            }
        }
        return parts
    }

    /** A phone call or another app can take the microphone without an error: the sound just stops coming. */
    @OptIn(FlowPreview::class)
    private fun Flow<FloatArray>.failWhenStalled(): Flow<FloatArray> = timeout(MIC_STALL)
        // A timeout is a cancellation, which would end listen() silently instead of failing it
        .catch { throw if (it is TimeoutCancellationException) IllegalStateException("Microphone went silent") else it }

    private companion object {
        val MIC_STALL = 5.seconds

        /**
         * Silence after the speech: Whisper drops the last word without some, and sherpa 1.13.8 allows only 6
         * tokens per second of audio, which cuts fast speech short. 1.5 s did best on real recordings.
         */
        const val TAIL_PAD = ASR_SAMPLE_RATE * 3 / 2

        /** A segment this long was cut by the VAD's length limit (it trims a moment off), not by a pause. */
        const val CUT_SHORT_SAMPLES = ((VAD_MAX_SPEECH_SECONDS - 1) * ASR_SAMPLE_RATE).toInt()
        const val END_OF_TURN_SAMPLES = (VAD_MIN_SILENCE_SECONDS * ASR_SAMPLE_RATE).toInt()

        /** About a minute of speech, so a turn stays within what the server accepts. */
        const val MAX_PARTS = 3

        /** Often enough for a shape to follow the voice; the screen smooths the steps. */
        val LEVEL_INTERVAL = 80.milliseconds
    }
}

/**
 * Lifts a soft or distant voice, which the VAD otherwise misses or starts late. The gain follows the loudest
 * sample of the turn so far, so it only ever goes down and never clips.
 */
class VoiceBoost {
    private var peak = TARGET_PEAK / MAX_GAIN

    fun apply(samples: FloatArray): FloatArray {
        for (sample in samples) peak = maxOf(peak, abs(sample))
        val gain = maxOf(1f, TARGET_PEAK / peak)
        return FloatArray(samples.size) { samples[it] * gain }
    }

    private companion object {
        const val TARGET_PEAK = 0.5f
        const val MAX_GAIN = 10f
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
    private val CREDITS = listOf("subtitles by", "untertitel", "sous-titres")

    fun clean(raw: String): String? {
        val text = raw.replace(NON_SPEECH, " ").replace(SPACES, " ").trim()
        if (text.none { it.isLetterOrDigit() }) return null
        val lower = text.lowercase()
        // Only at the start: a learner may well talk about subtitles
        if ("amara.org" in lower || CREDITS.any { lower.startsWith(it) }) return null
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
