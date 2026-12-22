package expects

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

actual fun shareTextAsFile(
    title: String,
    text: String,
    filename: String
) {
    val context = object : KoinComponent {
        val context: Context by inject()
    }.context
    
    try {
        val cacheDir = File(context.cacheDir, "shared_files")
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        
        val file = File(cacheDir, filename)
        file.writeText(text, Charsets.UTF_8)
        
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        context.startActivity(
            Intent.createChooser(shareIntent, "Share $filename").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    } catch (e: Exception) {
        println(" Failed to share file: ${e.message}")
    }
}

private const val PNG_QUALITY = 100

actual fun shareImage(image: ImageBitmap, filename: String, text: String) {
    val context = object : KoinComponent {
        val context: Context by inject()
    }.context
    try {
        val file = File(File(context.cacheDir, "shared_files").apply { mkdirs() }, filename)
        val bitmap = image.asAndroidBitmap()
        // A captured layer can live in video memory only, which PNG encoding can't read
        val readable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        file.outputStream().use { readable.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            // The share sheet reads its preview and its permission from here
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: IOException) {
        println("Failed to share image: ${e.message}")
    }
}
