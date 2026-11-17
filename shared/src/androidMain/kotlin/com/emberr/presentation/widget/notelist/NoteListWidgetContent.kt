// The drawable rows of the note list that the widget stores and draws.
package com.emberr.presentation.widget.notelist

import com.emberr.presentation.widget.WidgetIconImage
import kotlinx.serialization.Serializable

@Serializable
data class NoteListWidgetContent(
    val notes: List<NoteListWidgetRow>,
    val isSpaceDeleted: Boolean = false
)

@Serializable
data class NoteListWidgetRow(
    val noteId: String,
    val title: String,
    val snippet: String,
    val icon: String? = null,
    val iconImage: WidgetIconImage? = null
)
