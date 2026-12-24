package asr

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private fun appContext(): Context = object : KoinComponent {
    val context: Context by inject()
}.context

actual fun createAsrEngine(): IAsrEngine = AndroidAsrEngine()

actual fun createMicrophone(): IMicrophone = AndroidMicrophone()

actual fun createAsrModelFiles(): IAsrModelFiles = AndroidAsrModelFiles(File(appContext().filesDir, "asr_models"))

class AndroidAsrEngine : IAsrEngine {
    private var recognizer: OfflineRecognizer? = null
    private var config: OfflineRecognizerConfig? = null
    private var vad: Vad? = null
    private var language = ""

    override val isLoaded: Boolean get() = recognizer != null

    override fun load(paths: AsrModelPaths) {
        if (isLoaded) return
        val cfg = OfflineRecognizerConfig().apply {
            modelConfig = OfflineModelConfig().apply {
                whisper = OfflineWhisperModelConfig().apply {
                    encoder = paths.encoder
                    decoder = paths.decoder
                    task = "transcribe"
                }
                tokens = paths.tokens
                numThreads = THREADS
                debug = false
            }
        }
        recognizer = OfflineRecognizer(null, cfg)
        config = cfg
        vad = Vad(null, vadConfig(paths.vad))
    }

    override fun resetVad() {
        vad?.reset()
    }

    override fun acceptAudio(samples: FloatArray): FloatArray? {
        val v = vad ?: return null
        v.acceptWaveform(samples)
        if (v.empty()) return null
        return v.front().samples.also { v.clear() }
    }

    override fun isSpeechDetected(): Boolean = vad?.isSpeechDetected() == true

    override fun transcribe(samples: FloatArray, languageCode: String): String {
        val rec = checkNotNull(recognizer) { "load() first" }
        if (languageCode != language) {
            val cfg = checkNotNull(config)
            cfg.modelConfig.whisper.language = languageCode
            rec.setConfig(cfg)
            language = languageCode
        }
        val stream = rec.createStream()
        // shortcut: sherpa 1.13.8 ignores this (fixed cap of 6 tokens/s cuts fast speech), upgrade to 2.x
        stream.setOption("max_tokens_per_second", "25")
        stream.acceptWaveform(samples, ASR_SAMPLE_RATE)
        rec.decode(stream)
        val text = rec.getResult(stream).text.trim()
        stream.release()
        return text
    }

    override fun release() {
        recognizer?.release()
        vad?.release()
        recognizer = null
        vad = null
        config = null
        language = ""
    }
}

internal fun vadConfig(model: String) = VadModelConfig().apply {
    sileroVadModelConfig = SileroVadModelConfig().apply {
        this.model = model
        threshold = VAD_THRESHOLD
        minSilenceDuration = VAD_MIN_SILENCE_SECONDS
        minSpeechDuration = VAD_MIN_SPEECH_SECONDS
        windowSize = VAD_WINDOW
        maxSpeechDuration = VAD_MAX_SPEECH_SECONDS
    }
    sampleRate = ASR_SAMPLE_RATE
    numThreads = 1
}

class AndroidMicrophone : IMicrophone {
    // RECORD_AUDIO is asked for in the UI before a conversation starts.
    @SuppressLint("MissingPermission")
    override fun audio(): Flow<FloatArray> = flow {
        val minBuffer = AudioRecord.getMinBufferSize(
            ASR_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
        )
        // Tuned for speech recognition: the call mode's noise suppression distorts words, and nothing plays
        // while the mic is open, so there is no echo to cancel.
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, ASR_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
            maxOf(minBuffer, ASR_SAMPLE_RATE * Float.SIZE_BYTES),
        )
        check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
        try {
            record.startRecording()
            while (true) {
                currentCoroutineContext().ensureActive()
                val chunk = FloatArray(VAD_WINDOW)
                val read = record.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                check(read >= 0) { "Microphone read failed: $read" }
                if (read > 0) emit(if (read == chunk.size) chunk else chunk.copyOf(read))
            }
        } finally {
            record.stop()
            record.release()
        }
    }.flowOn(Dispatchers.IO)
}

class AndroidAsrModelFiles(private val dir: File) : IAsrModelFiles {
    override val paths = asrModelPaths(dir.path)

    override suspend fun isPresent(): Boolean = ASR_DOWNLOADS.all { File(dir, it.fileName).length() > 0 }

    override fun download(): Flow<Float> = flow {
        dir.mkdirs()
        val total = ASR_DOWNLOADS.sumOf { it.approxBytes }.toFloat()
        var before = 0L
        var lastPercent = -1
        for (file in ASR_DOWNLOADS) {
            val target = File(dir, file.fileName)
            if (target.length() == 0L) {
                val part = File(dir, file.fileName + ".part")
                var done = 0L
                val connection = URL(file.url).openConnection() as HttpURLConnection
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.instanceFollowRedirects = true
                try {
                    check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                        "Download failed (${connection.responseCode})"
                    }
                    connection.inputStream.use { input ->
                        FileOutputStream(part).use { output ->
                            val buffer = ByteArray(BUFFER_BYTES)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                                done += n
                                val percent = ((before + minOf(done, file.approxBytes)) / total * 100).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    emit(percent / 100f)
                                }
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                check(part.renameTo(target)) { "Could not save ${file.fileName}" }
            }
            before += file.approxBytes
        }
        emit(1f)
    }.flowOn(Dispatchers.IO)

    private companion object {
        const val TIMEOUT_MS = 60_000
        const val BUFFER_BYTES = 64 * 1024
    }
}

private const val THREADS = 4
