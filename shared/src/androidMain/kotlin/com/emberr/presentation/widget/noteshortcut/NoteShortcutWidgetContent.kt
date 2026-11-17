// The note name and icon that the widget stores and draws.
package com.emberr.presentation.widget.noteshortcut

import com.emberr.presentation.widget.WidgetIconImage
import kotlinx.serialization.Serializable

@Serializable
data class NoteShortcutWidgetContent(
    val noteId: String,
    val title: String,
    val icon: String?,
    val iconImage: WidgetIconImage? = null
)
