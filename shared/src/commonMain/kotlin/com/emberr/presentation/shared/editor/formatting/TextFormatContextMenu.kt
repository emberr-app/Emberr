package com.emberr.presentation.shared.editor.formatting

import androidx.compose.runtime.Composable
import com.emberr.presentation.shared.editor.markdown.MarkdownClipboardActions

@Composable
expect fun TextFormatContextMenu(
    onToggleFormat: ((String) -> Unit)?,
    markdownClipboardActions: MarkdownClipboardActions? = null,
    onPasteImage: (() -> Boolean)? = null,
    content: @Composable () -> Unit
)
