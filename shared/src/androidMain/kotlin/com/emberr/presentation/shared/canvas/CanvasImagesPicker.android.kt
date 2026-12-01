package com.emberr.presentation.shared.canvas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun rememberCanvasImagesPicker(onImagesPicked: (List<String>) -> Unit): () -> Unit {
    val latestOnImagesPicked by rememberUpdatedState(onImagesPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) latestOnImagesPicked(uris.map { it.toString() })
    }
    return remember(launcher) { { launcher.launch("image/*") } }
}
