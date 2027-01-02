// Clears what app-wide objects remember about the set of data that was closed.
package com.emberr.presentation.desktop.dataside

import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.selfhost.sync.SelfHostUpdateRequiredSignal
import com.emberr.domain.sync.MediaTransferStatusBus
import com.emberr.domain.util.eventbus.AiEventBus
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.formatting.NoteCustomColorPicker

/** Forgets ids, copied blocks and sync messages of the closed side, because they mean nothing on the other one. */
fun forgetLeftoversOfClosedSide() {
    SelfHostUpdateRequiredSignal.forget()
    MediaTransferStatusBus.forgetAll()
    ReminderClickBus.consumePendingReminderId()
    AiEventBus.activeNoteId = null
    NoteCustomColorPicker.openRequest = null
    GlobalEditorState.forgetClosedEditors()
}
