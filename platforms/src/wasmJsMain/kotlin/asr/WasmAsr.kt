package asr

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

// Voice conversation is mobile-only: the web never shows it, so these only fail loudly.

actual fun createAsrEngine(): IAsrEngine = object : IAsrEngine {
    override val isLoaded = false
    override fun load(paths: AsrModelPaths) = unsupported()
    override fun resetVad() = Unit
    override fun acceptAudio(samples: FloatArray): FloatArray? = null
    override fun isSpeechDetected() = false
    override fun transcribe(samples: FloatArray, languageCode: String): String = unsupported()
    override fun release() = Unit
}

actual fun createMicrophone(): IMicrophone = object : IMicrophone {
    override fun audio(): Flow<FloatArray> = flow { unsupported() }
}

actual fun createAsrModelFiles(): IAsrModelFiles = object : IAsrModelFiles {
    override val paths = asrModelPaths("")
    override suspend fun isPresent() = false
    override fun download(): Flow<Float> = flow { unsupported() }
}

private fun unsupported(): Nothing =
    throw UnsupportedOperationException("Speech recognition is not available on the web")
