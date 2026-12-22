package expects

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * WasmJs implementation of shareTextAsFile
 * No-op on web platform
 */
actual fun shareTextAsFile(
    title: String,
    text: String,
    filename: String
) {
    // No-op: file sharing not supported on web
}

@OptIn(ExperimentalEncodingApi::class)
@Suppress("UnusedParameter") // a download carries no text
actual fun shareImage(image: ImageBitmap, filename: String, text: String) {
    val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: return
    download("data:image/png;base64," + Base64.encode(png), filename)
}

@Suppress("UnusedParameter") // used by the script
private fun download(url: String, filename: String): Unit = js(
    """{
        const link = document.createElement('a');
        link.href = url;
        link.download = filename;
        link.click();
    }"""
)
