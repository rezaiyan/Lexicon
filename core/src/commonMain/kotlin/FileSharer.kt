package expects

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Platform-specific file sharing functionality
 * Creates a temporary file and shares it using the native share sheet
 */
expect fun shareTextAsFile(
    title: String,
    text: String,
    filename: String
)

/** Offers [image] with [text] to the platform's share sheet as a PNG; the web downloads the image alone. */
expect fun shareImage(image: ImageBitmap, filename: String, text: String)

