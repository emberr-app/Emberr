package com.emberr.presentation.shared.editor.text

import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.ui.Modifier
import com.emberr.domain.util.media.ImageClipboard

private data object PasteImageMenuItemKey

actual fun Modifier.pasteImageMenuItem(label: String, onPasteImage: () -> Unit): Modifier =
    appendTextContextMenuComponents {
        if (ImageClipboard.holdsImageToPasteAsBlock()) {
            item(key = PasteImageMenuItemKey, label = label) {
                close()
                onPasteImage()
            }
        }
    }
