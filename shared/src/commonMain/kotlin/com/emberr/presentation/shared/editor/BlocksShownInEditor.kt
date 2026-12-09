package com.emberr.presentation.shared.editor

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.isColumnMarker

internal fun NoteBlock.hidesItsChildren(): Boolean =
    (this is ToggleBlock && !isExpanded) || (this is CalloutBlock && !showsBody)

internal fun blocksShownInEditor(blocks: List<NoteBlock>): List<NoteBlock> {
    val shownBlocks = mutableListOf<NoteBlock>()
    var levelOfBlockHidingChildren: Int? = null
    for (block in blocks) {
        if (block.isDeleted || block is PersonDetailBlock) continue
        if (levelOfBlockHidingChildren != null) {
            if (block.indentationLevel > levelOfBlockHidingChildren) continue
            levelOfBlockHidingChildren = null
        }
        if (block.isColumnMarker()) continue
        shownBlocks += block
        if (block.hidesItsChildren()) levelOfBlockHidingChildren = block.indentationLevel
    }
    return shownBlocks
}
