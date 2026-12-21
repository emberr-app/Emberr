// Decides which notes can be duplicated, moved or copied to another space, and which can become a table row or a page inside another note.
package com.emberr.domain.duplicate

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity

/** True for live notes and canvases that sit in a space's notes list: the notes Duplicate accepts. */
fun NoteMetadataEntity.canBeDuplicated(): Boolean {
    if (trashedAt != null) return false
    if (isDaily || isSubNote || isTemplate) return false
    if (spaceId == ACCOUNT_SPACE_ID) return false
    return kind == NoteKind.NOTE || kind == NoteKind.CANVAS
}

/** True for a row of a table that isn't in the trash. */
fun NoteMetadataEntity.isLiveTableRow(): Boolean = databaseId != null && trashedAt == null

/** True for a live page made or moved inside another note: a sub-note that is neither a table row nor a canvas, outside the account space. */
fun NoteMetadataEntity.isPageInsideNote(): Boolean {
    if (!isSubNote || databaseId != null || kind != NoteKind.NOTE) return false
    if (trashedAt != null || isDaily || isTemplate) return false
    return spaceId != ACCOUNT_SPACE_ID
}

/** True for the notes Move to accepts, and can copy into another space: the ones Duplicate accepts, pages inside notes, and live table rows. */
fun NoteMetadataEntity.canBeMoved(): Boolean = canBeDuplicated() || isPageInsideNote() || isLiveTableRow()

/** True for what can become a table row or a page inside another note: live rows, and notes Move to accepts that aren't canvases. */
fun NoteMetadataEntity.canMoveIntoTableOrNote(): Boolean {
    if (databaseId != null) return isLiveTableRow()
    return canBeMoved() && kind == NoteKind.NOTE
}

/** True for the notes others can be moved or copied into as pages: notes in the notes list and pages inside notes, never canvases or rows. */
fun NoteMetadataEntity.canHoldMovedNotes(): Boolean = (canBeDuplicated() && kind == NoteKind.NOTE) || isPageInsideNote()
