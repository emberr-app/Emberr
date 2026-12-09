package com.emberr.domain.blockposition

import com.emberr.data.local.room.entity.NoteBlockEntity

val byPositionThenBlockId: Comparator<NoteBlockEntity> =
    compareBy<NoteBlockEntity> { it.position }.thenBy { it.blockId }
