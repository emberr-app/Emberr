package com.emberr.presentation.shared.canvas

import androidx.compose.runtime.Composable

/** Remembers a platform image picker and returns a function that opens it, passing the picked image paths back. */
@Composable
expect fun rememberCanvasImagesPicker(onImagesPicked: (List<String>) -> Unit): () -> Unit
