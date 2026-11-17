package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.Modifier

expect fun Modifier.pasteImageMenuItem(label: String, onPasteImage: () -> Unit): Modifier
