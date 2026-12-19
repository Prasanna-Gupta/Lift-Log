package com.asur.gymapp.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

actual class PhotoPickerLauncher(private val launcher: () -> Unit) {
    actual fun launch() = launcher()
}

/**
 * The upload path's extension decides the Content-Type the storage client
 * sends, and the bucket accepts image types only, so a PNG stored as .jpg
 * would be uploaded under the wrong type. The picker is restricted to images,
 * so the fallback only covers an image format outside this list.
 */
private fun extensionFor(mimeType: String?): String = when (mimeType?.lowercase()) {
    "image/jpeg", "image/jpg" -> "jpg"
    "image/png" -> "png"
    "image/webp" -> "webp"
    "image/heic" -> "heic"
    "image/heif" -> "heif"
    else -> "jpg"
}

@Composable
actual fun rememberPhotoPickerLauncher(onPhotoPicked: (ByteArray, String) -> Unit): PhotoPickerLauncher {
    val context = androidx.compose.ui.platform.LocalContext.current

    val activityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                onPhotoPicked(bytes, extensionFor(context.contentResolver.getType(uri)))
            }
        }
    }

    return remember {
        PhotoPickerLauncher {
            activityLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }
}
