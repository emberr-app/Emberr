package com.emberr.domain.model

fun List<NoteBlock>.holdsOnlyEmptyTextLines(): Boolean =
    filterNot { it.isDeleted }.all { block -> block is TextBlock && block.text.isBlank() }
