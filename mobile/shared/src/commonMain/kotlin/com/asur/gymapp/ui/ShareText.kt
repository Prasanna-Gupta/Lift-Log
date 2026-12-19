package com.asur.gymapp.ui

import androidx.compose.runtime.Composable

/** Returns a function that opens the system share sheet with [text]. */
@Composable
expect fun rememberShareText(): (text: String) -> Unit
