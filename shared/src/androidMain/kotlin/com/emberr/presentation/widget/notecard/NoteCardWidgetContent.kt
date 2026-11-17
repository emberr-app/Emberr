// The note details that the card widget stores and draws.
package com.emberr.presentation.widget.notecard

import com.emberr.presentation.widget.WidgetIconImage
import kotlinx.serialization.Serializable

@Serializable
data class NoteCardWidgetContent(
    val noteId: String,
    val title: String,
    val icon: String?,
    val isFavorite: Boolean,
    val isCanvas: Boolean,
    val coverImageAbsolutePath: String?,
    val iconImage: WidgetIconImage? = null
)
