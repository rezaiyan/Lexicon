package asr

import kotlinx.coroutines.flow.Flow

/** Sample rate everything here works in: 16 kHz mono float PCM. */
const val ASR_SAMPLE_RATE = 16_000

// Silero VAD settings. Learners pause mid-sentence to think: 2 s of silence ends a turn (as in german-class).
const val VAD_WINDOW = 512
const val VAD_THRESHOLD = 0.5f
const val VAD_MIN_SILENCE_SECONDS = 2.0f
const val VAD_MIN_SPEECH_SECONDS = 0.25f
const val VAD_MAX_SPEECH_SECONDS = 20f

data class AsrModelPaths(
    val encoder: String,
    val decoder: String,
    val tokens: String,
    val vad: String,
)

/**
 * Whisper (speech to text) plus Silero VAD (finds where speech starts and stops).
 * Not thread-safe: call it from one coroutine at a time.
 */
interface IAsrEngine {
    val isLoaded: Boolean

    /** Loads both models. Slow (a second or two); call off the main thread. */
    fun load(paths: AsrModelPaths)

    /** Forgets any half-heard speech, ready for a new utterance. */
    fun resetVad()

    /** Feeds microphone audio to the VAD; returns a finished speech segment once the speaker pauses. */
    fun acceptAudio(samples: FloatArray): FloatArray?

    fun isSpeechDetected(): Boolean

    fun transcribe(samples: FloatArray, languageCode: String): String

    fun release()
}

/** The microphone as a cold stream of 16 kHz mono chunks; recording stops when collection stops. */
interface IMicrophone {
    fun audio(): Flow<FloatArray>
}

interface IAsrModelFiles {
    val paths: AsrModelPaths

    suspend fun isPresent(): Boolean

    /** Downloads every missing file; progress 0..1 by bytes. */
    fun download(): Flow<Float>
}

data class AsrDownload(val url: String, val fileName: String, val approxBytes: Long)

private const val WHISPER = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main"
private const val MIB = 1024L * 1024L

/** Whisper small int8 + Silero VAD, picked in the Phase 0 spike (~360 MB). */
val ASR_DOWNLOADS: List<AsrDownload> = listOf(
    AsrDownload("$WHISPER/small-encoder.int8.onnx", "small-encoder.int8.onnx", 107 * MIB),
    AsrDownload("$WHISPER/small-decoder.int8.onnx", "small-decoder.int8.onnx", 250 * MIB),
    AsrDownload("$WHISPER/small-tokens.txt", "small-tokens.txt", MIB),
    AsrDownload(
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
        "silero_vad.onnx",
        MIB,
    ),
)

fun asrModelPaths(dir: String) = AsrModelPaths(
    encoder = "$dir/small-encoder.int8.onnx",
    decoder = "$dir/small-decoder.int8.onnx",
    tokens = "$dir/small-tokens.txt",
    vad = "$dir/silero_vad.onnx",
)

expect fun createAsrEngine(): IAsrEngine

expect fun createMicrophone(): IMicrophone

expect fun createAsrModelFiles(): IAsrModelFiles
