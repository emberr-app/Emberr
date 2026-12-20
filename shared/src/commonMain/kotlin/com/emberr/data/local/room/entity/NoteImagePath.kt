// One image of a note as a query returns it: the note's id and the image file's path.
package com.emberr.data.local.room.entity

/** An image file path paired with the id of the note that holds it. */
data class NoteImagePath(
    val noteId: String,
    val localFilePath: String
)
