package com.emberr.presentation.shared.canvas

import androidx.compose.runtime.Composable

@Composable
expect fun rememberCanvasImagesPicker(onImagesPicked: (List<String>) -> Unit): () -> Unit
