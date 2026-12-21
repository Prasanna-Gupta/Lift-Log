package com.asur.gymapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIPasteboard

@Composable
actual fun rememberCopyText(): (text: String) -> Unit = remember {
    { text -> UIPasteboard.generalPasteboard.string = text }
}
