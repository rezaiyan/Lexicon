package utils

import androidx.compose.runtime.Composable

/** Returns a function that asks for microphone access (once) and reports whether it was granted. */
@Composable
expect fun rememberMicrophonePermission(onResult: (Boolean) -> Unit): () -> Unit
