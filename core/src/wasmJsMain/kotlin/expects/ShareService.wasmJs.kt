package expects

/** Browsers have no share sheet every platform supports: the web app copies the text to the clipboard. */
private class WasmJsShareService : ShareService {
    override fun share(title: String, text: String) = copyToClipboard(text)
}

@Suppress("UnusedParameter") // used by the script
private fun copyToClipboard(text: String): Unit = js("{ navigator.clipboard && navigator.clipboard.writeText(text); }")

actual fun getShareService(): ShareService = WasmJsShareService()
