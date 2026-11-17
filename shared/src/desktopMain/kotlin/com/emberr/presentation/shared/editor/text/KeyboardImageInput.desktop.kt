package com.emberr.presentation.shared.editor.text

import androidx.compose.runtime.Composable

@Composable
actual fun AcceptImagesFromKeyboard(
    onImageFromKeyboard: ((uriString: String, onImageSaved: () -> Unit) -> Unit)?,
    content: @Composable () -> Unit
) = content()
