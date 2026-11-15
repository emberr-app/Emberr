package com.emberr.domain.sync.merge

import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TableBlock

object BlockMerge {

    fun mergeBlock(base: NoteBlock?, local: NoteBlock, remote: NoteBlock): NoteBlock? {
        if (base is TableBlock && local is TableBlock && remote is TableBlock) return TableBlockMerge.merge(base, local, remote)
        return BlockTextMerge.mergeTextBlock(base, local, remote)
    }
}
