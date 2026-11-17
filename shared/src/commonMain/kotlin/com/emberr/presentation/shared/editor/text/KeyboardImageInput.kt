package com.emberr.presentation.shared.editor.text

import androidx.compose.runtime.Composable

@Composable
expect fun AcceptImagesFromKeyboard(
    onImageFromKeyboard: ((uriString: String, onImageSaved: () -> Unit) -> Boolean)?,
    content: @Composable () -> Unit
)
