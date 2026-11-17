package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.Modifier

expect fun Modifier.formattedPasteMenuItem(label: String, onPaste: () -> Unit): Modifier
