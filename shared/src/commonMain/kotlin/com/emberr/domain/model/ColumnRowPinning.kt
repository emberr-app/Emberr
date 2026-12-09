package com.emberr.domain.model

fun List<NoteBlock>.withBlocksPinnedLikeTheirColumnRow(now: Long): List<NoteBlock> {
    if (!hasColumnRows()) return this
    val rows = outermostColumnRowAboveEachBlock()
    return mapIndexed { index, block ->
        val row = rows[index]
        if (row != null && block.isPinned != row.isPinned) block.withPin(row.isPinned, now) else block
    }
}
