package com.emberr.presentation.shared.editor.text

import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.ui.Modifier
import com.emberr.presentation.shared.editor.markdown.FormattedClipboard

private data object FormattedPasteMenuItemKey

actual fun Modifier.formattedPasteMenuItem(label: String, onPaste: () -> Unit): Modifier =
    filterTextContextMenuComponents { component -> component.key != TextContextMenuKeys.PasteKey || !FormattedClipboard.holdsText() }
        .appendTextContextMenuComponents {
            if (FormattedClipboard.holdsText()) {
                item(key = FormattedPasteMenuItemKey, label = label) {
                    close()
                    onPaste()
                }
            }
        }
