package com.asur.gymapp.ui

import androidx.compose.runtime.Composable

/**
 * Returns a function that puts [text] on the system clipboard as plain text.
 *
 * Replaces LocalClipboardManager, which Compose deprecated in favour of
 * LocalClipboard. The new API takes a platform ClipEntry and is suspending,
 * so each platform builds the entry and launches the write itself.
 */
@Composable
expect fun rememberCopyText(): (text: String) -> Unit
