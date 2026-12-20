// Decides which notes can be duplicated: only notes the notes list shows, never daily pages, their notes, sub-notes, templates or people.
package com.emberr.domain.duplicate

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity

/** True for live notes and canvases that sit in a space's notes list. */
fun NoteMetadataEntity.canBeDuplicated(): Boolean {
    if (trashedAt != null) return false
    if (isDaily || isSubNote || isTemplate) return false
    if (spaceId == ACCOUNT_SPACE_ID) return false
    return kind == NoteKind.NOTE || kind == NoteKind.CANVAS
}
