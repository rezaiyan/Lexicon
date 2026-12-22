package expects

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.*
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.popoverPresentationController

actual fun shareTextAsFile(
    title: String,
    text: String,
    filename: String
) {
    try {
        val tempDir = NSTemporaryDirectory()
        val filePath = "$tempDir$filename"
        
        (text as NSString).writeToFile(
            path = filePath,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null
        )
        
        val fileURL = NSURL.fileURLWithPath(filePath)
        val activityItems = listOf(fileURL)
        
        val activityViewController = UIActivityViewController(
            activityItems = activityItems,
            applicationActivities = null
        )
        
        val rootViewController = UIApplication.sharedApplication.keyWindow?.rootViewController
        rootViewController?.presentViewController(
            activityViewController,
            animated = true,
            completion = null
        )
    } catch (e: Exception) {
        println(" Failed to share file: ${e.message}")
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun shareImage(image: ImageBitmap, filename: String, text: String) {
    val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: return
    val path = NSTemporaryDirectory() + filename
    val data = png.usePinned { NSData.dataWithBytes(it.addressOf(0), png.size.toULong()) }
    if (!data.writeToFile(path, atomically = true)) return

    val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return
    val sheet = UIActivityViewController(listOf(NSURL.fileURLWithPath(path), text), applicationActivities = null)
    // An iPad shows the sheet as a popover and crashes without an anchor
    sheet.popoverPresentationController?.sourceView = root.view
    root.presentViewController(sheet, animated = true, completion = null)
}
