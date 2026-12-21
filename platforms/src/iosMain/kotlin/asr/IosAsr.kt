package asr

import cnames.structs.SherpaOnnxLinearResampler
import cnames.structs.SherpaOnnxOfflineRecognizer
import cnames.structs.SherpaOnnxVoiceActivityDetector
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.toKString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetooth
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.setActive
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.downloadTaskWithURL
import sherpa_onnx.SherpaOnnxAcceptWaveformOffline
import sherpa_onnx.SherpaOnnxCreateLinearResampler
import sherpa_onnx.SherpaOnnxCreateOfflineRecognizer
import sherpa_onnx.SherpaOnnxCreateOfflineStream
import sherpa_onnx.SherpaOnnxCreateVoiceActivityDetector
import sherpa_onnx.SherpaOnnxDecodeOfflineStream
import sherpa_onnx.SherpaOnnxDestroyLinearResampler
import sherpa_onnx.SherpaOnnxDestroyOfflineRecognizer
import sherpa_onnx.SherpaOnnxDestroyOfflineRecognizerResult
import sherpa_onnx.SherpaOnnxDestroyOfflineStream
import sherpa_onnx.SherpaOnnxDestroySpeechSegment
import sherpa_onnx.SherpaOnnxDestroyVoiceActivityDetector
import sherpa_onnx.SherpaOnnxGetOfflineStreamResult
import sherpa_onnx.SherpaOnnxLinearResamplerResample
import sherpa_onnx.SherpaOnnxLinearResamplerResampleFree
import sherpa_onnx.SherpaOnnxOfflineRecognizerConfig
import sherpa_onnx.SherpaOnnxOfflineRecognizerSetConfig
import sherpa_onnx.SherpaOnnxOfflineStreamSetOption
import sherpa_onnx.SherpaOnnxVadModelConfig
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorAcceptWaveform
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorClear
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorDetected
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorEmpty
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorFront
import sherpa_onnx.SherpaOnnxVoiceActivityDetectorReset

actual fun createAsrEngine(): IAsrEngine = IosAsrEngine()

actual fun createMicrophone(): IMicrophone = IosMicrophone()

actual fun createAsrModelFiles(): IAsrModelFiles {
    val docs = NSSearchPathForDirectoriesInDomains(
        directory = 9u, // NSDocumentDirectory
        domainMask = 1u, // NSUserDomainMask
        expandTilde = true,
    ).firstOrNull() as? String ?: ""
    return IosAsrModelFiles("$docs/asr_models")
}

@OptIn(ExperimentalForeignApi::class)
class IosAsrEngine : IAsrEngine {
    private var recognizer: CPointer<SherpaOnnxOfflineRecognizer>? = null
    private var vad: CPointer<SherpaOnnxVoiceActivityDetector>? = null
    private var paths: AsrModelPaths? = null
    private var language = ""

    override val isLoaded: Boolean get() = recognizer != null

    override fun load(paths: AsrModelPaths) {
        if (isLoaded) return
        memScoped {
            recognizer = checkNotNull(SherpaOnnxCreateOfflineRecognizer(recognizerConfig(paths, "").ptr)) {
                "Speech model could not be loaded"
            }
            val vadConfig = alloc<SherpaOnnxVadModelConfig>()
            vadConfig.silero_vad.model = paths.vad.cstr.ptr
            vadConfig.silero_vad.threshold = VAD_THRESHOLD
            vadConfig.silero_vad.min_silence_duration = VAD_MIN_SILENCE_SECONDS
            vadConfig.silero_vad.min_speech_duration = VAD_MIN_SPEECH_SECONDS
            vadConfig.silero_vad.window_size = VAD_WINDOW
            vadConfig.silero_vad.max_speech_duration = VAD_MAX_SPEECH_SECONDS
            vadConfig.sample_rate = ASR_SAMPLE_RATE
            vadConfig.num_threads = 1
            vadConfig.provider = "cpu".cstr.ptr
            vad = checkNotNull(SherpaOnnxCreateVoiceActivityDetector(vadConfig.ptr, VAD_BUFFER_SECONDS)) {
                "Voice detector could not be loaded"
            }
        }
        this.paths = paths
    }

    private fun MemScope.recognizerConfig(paths: AsrModelPaths, languageCode: String) =
        alloc<SherpaOnnxOfflineRecognizerConfig>().apply {
            feat_config.sample_rate = ASR_SAMPLE_RATE
            feat_config.feature_dim = FEATURE_DIM
            model_config.whisper.encoder = paths.encoder.cstr.ptr
            model_config.whisper.decoder = paths.decoder.cstr.ptr
            model_config.whisper.language = languageCode.cstr.ptr
            model_config.whisper.task = "transcribe".cstr.ptr
            model_config.whisper.tail_paddings = -1
            model_config.tokens = paths.tokens.cstr.ptr
            model_config.num_threads = THREADS
            model_config.provider = "cpu".cstr.ptr
            decoding_method = "greedy_search".cstr.ptr
        }

    override fun resetVad() {
        vad?.let { SherpaOnnxVoiceActivityDetectorReset(it) }
    }

    override fun acceptAudio(samples: FloatArray): FloatArray? {
        val v = vad
        if (v == null || samples.isEmpty()) return null
        SherpaOnnxVoiceActivityDetectorAcceptWaveform(v, samples.refTo(0), samples.size)
        val hasSegment = SherpaOnnxVoiceActivityDetectorEmpty(v) == 0
        val segment = (if (hasSegment) SherpaOnnxVoiceActivityDetectorFront(v) else null) ?: return null
        val seg = segment.pointed
        val out = FloatArray(seg.n) { seg.samples!![it] }
        SherpaOnnxDestroySpeechSegment(segment)
        SherpaOnnxVoiceActivityDetectorClear(v)
        return out
    }

    override fun isSpeechDetected(): Boolean = vad?.let { SherpaOnnxVoiceActivityDetectorDetected(it) != 0 } == true

    override fun transcribe(samples: FloatArray, languageCode: String): String {
        val rec = checkNotNull(recognizer) { "load() first" }
        if (samples.isEmpty()) return ""
        if (languageCode != language) {
            memScoped {
                SherpaOnnxOfflineRecognizerSetConfig(rec, recognizerConfig(checkNotNull(paths), languageCode).ptr)
            }
            language = languageCode
        }
        val stream = SherpaOnnxCreateOfflineStream(rec)
        // shortcut: sherpa 1.13.8 ignores this (fixed cap of 6 tokens/s cuts fast speech), upgrade to 2.x
        SherpaOnnxOfflineStreamSetOption(stream, "max_tokens_per_second", "25")
        SherpaOnnxAcceptWaveformOffline(stream, ASR_SAMPLE_RATE, samples.refTo(0), samples.size)
        SherpaOnnxDecodeOfflineStream(rec, stream)
        val result = SherpaOnnxGetOfflineStreamResult(stream)
        val text = result?.pointed?.text?.toKString().orEmpty().trim()
        SherpaOnnxDestroyOfflineRecognizerResult(result)
        SherpaOnnxDestroyOfflineStream(stream)
        return text
    }

    override fun release() {
        vad?.let { SherpaOnnxDestroyVoiceActivityDetector(it) }
        recognizer?.let { SherpaOnnxDestroyOfflineRecognizer(it) }
        vad = null
        recognizer = null
        paths = null
        language = ""
    }
}

@OptIn(ExperimentalForeignApi::class)
class IosMicrophone : IMicrophone {
    override fun audio(): Flow<FloatArray> = callbackFlow {
        val session = AVAudioSession.sharedInstance()
        // PlayAndRecord keeps the mic and the partner's voice on one session; speaker, not earpiece.
        session.setCategory(
            AVAudioSessionCategoryPlayAndRecord,
            mode = AVAudioSessionModeDefault,
            options = AVAudioSessionCategoryOptionDefaultToSpeaker or AVAudioSessionCategoryOptionAllowBluetooth,
            error = null,
        )
        session.setActive(true, null)

        val engine = AVAudioEngine()
        val input = engine.inputNode
        val format = input.outputFormatForBus(0u)
        val inputRate = format.sampleRate.toInt()
        // A zero rate means no microphone access; installing a tap would crash.
        check(inputRate > 0) { "Microphone unavailable" }
        val cutoff = minOf(inputRate, ASR_SAMPLE_RATE) / 2f * RESAMPLE_CUTOFF
        val resampler: CPointer<SherpaOnnxLinearResampler> =
            checkNotNull(SherpaOnnxCreateLinearResampler(inputRate, ASR_SAMPLE_RATE, cutoff, RESAMPLE_ZEROS))

        input.installTapOnBus(0u, bufferSize = TAP_FRAMES, format = format) { buffer, _ ->
            val frames = buffer?.frameLength?.toInt() ?: 0
            val channel = buffer?.floatChannelData?.get(0)
            if (frames > 0 && channel != null) {
                val out = SherpaOnnxLinearResamplerResample(resampler, channel, frames, 0)
                if (out != null) {
                    val o = out.pointed
                    val chunk = FloatArray(o.n) { o.samples!![it] }
                    SherpaOnnxLinearResamplerResampleFree(out)
                    trySend(chunk)
                }
            }
        }
        engine.prepare()
        if (!engine.startAndReturnError(null)) {
            input.removeTapOnBus(0u)
            SherpaOnnxDestroyLinearResampler(resampler)
            error("Microphone could not start")
        }
        awaitClose {
            input.removeTapOnBus(0u)
            engine.stop()
            SherpaOnnxDestroyLinearResampler(resampler)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
class IosAsrModelFiles(private val dir: String) : IAsrModelFiles {
    private val files = NSFileManager.defaultManager

    override val paths = asrModelPaths(dir)

    override suspend fun isPresent(): Boolean = ASR_DOWNLOADS.all { files.fileExistsAtPath("$dir/${it.fileName}") }

    override fun download(): Flow<Float> = flow {
        files.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
        val total = ASR_DOWNLOADS.sumOf { it.approxBytes }.toFloat()
        var before = 0L
        for (file in ASR_DOWNLOADS) {
            val target = "$dir/${file.fileName}"
            if (!files.fileExistsAtPath(target)) {
                downloadOne(file, target) { (before + minOf(it, file.approxBytes)) / total }
            }
            before += file.approxBytes
        }
        emit(1f)
    }

    /** Streams to disk via a download task, so the 250 MB decoder never sits in memory. */
    private suspend fun FlowCollector<Float>.downloadOne(file: AsrDownload, target: String, progress: (Long) -> Float) {
        val done = CompletableDeferred<String?>()
        val url = checkNotNull(NSURL(string = file.url))
        val session = NSURLSession.sharedSession
        val task: NSURLSessionDownloadTask = session.downloadTaskWithURL(url) { location, response, error ->
            val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt()
            val failure = when {
                error != null -> error.localizedDescription
                location == null || status != HTTP_OK -> "Download failed ($status)"
                // The temp file is deleted when this handler returns, so move it now.
                !files.moveItemAtURL(location, NSURL.fileURLWithPath(target), null) -> "Could not save ${file.fileName}"
                else -> null
            }
            done.complete(failure)
        }
        task.resume()
        try {
            while (!done.isCompleted) {
                emit(progress(task.countOfBytesReceived))
                delay(PROGRESS_POLL_MS)
            }
        } finally {
            if (!done.isCompleted) task.cancel()
        }
        done.await()?.let { error(it) }
    }
}

private const val THREADS = 4
private const val FEATURE_DIM = 80
private const val VAD_BUFFER_SECONDS = 60f
private const val TAP_FRAMES = 4096u
private const val RESAMPLE_CUTOFF = 0.99f
private const val RESAMPLE_ZEROS = 6
private const val HTTP_OK = 200
private const val PROGRESS_POLL_MS = 250L
