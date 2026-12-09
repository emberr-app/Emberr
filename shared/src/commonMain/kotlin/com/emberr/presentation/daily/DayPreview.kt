package com.emberr.presentation.daily

import com.emberr.domain.model.NoteBlock
import com.emberr.presentation.shared.editor.columns.EmptyNoteColumnLayout
import com.emberr.presentation.shared.editor.columns.NoteColumnLayout

data class DayPreview(val blocks: List<NoteBlock>, val columnLayout: NoteColumnLayout)

private val EmptyDayPreview = DayPreview(blocks = emptyList(), columnLayout = EmptyNoteColumnLayout)

fun Map<String, DayPreview>.shownDayFor(dateString: String, isLive: Boolean, liveDay: DayPreview): DayPreview =
    if (isLive) liveDay else this[dateString] ?: EmptyDayPreview
