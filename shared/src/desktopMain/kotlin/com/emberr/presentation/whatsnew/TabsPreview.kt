// The What's New preview where links in a note open in tabs of their own.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.presentation.shared.editor.blockViews.LinkedNoteBlockView
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBlockPlace
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTextLine
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTodo
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.pauseUpdatePreview
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.whatsnew_preview_callout_box_flight
import emberr.shared.generated.resources.whatsnew_preview_callout_box_passport
import emberr.shared.generated.resources.whatsnew_preview_callout_box_tickets
import emberr.shared.generated.resources.whatsnew_preview_move_notes_packing
import emberr.shared.generated.resources.whatsnew_preview_move_notes_paris
import emberr.shared.generated.resources.whatsnew_preview_move_notes_trips
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val LINK_X_SHARE = 0.25f
private val PointerRestX = 560.dp
private val PointerRestY = 430.dp

/** The notes of the preview; the first one links to the other two. */
private enum class SampleNote(val title: StringResource) {
    TRIPS(Res.string.whatsnew_preview_move_notes_trips),
    PACKING(Res.string.whatsnew_preview_move_notes_packing),
    PARIS(Res.string.whatsnew_preview_move_notes_paris);

    val tabTarget: String get() = "tab_$name"
    val linkTarget: String get() = "link_$name"
}

/** Loops the tabs: a middle-click opens a link in a new tab, a click on the first tab goes back, and the other link gets its own tab too. */
@Composable
internal fun TabsPreview() {
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var openNotes by remember { mutableStateOf(listOf(SampleNote.TRIPS)) }
    var activeNote by remember { mutableStateOf(SampleNote.TRIPS) }

    /** Moves the pointer to a note's link and opens the note in a new tab at the end. */
    suspend fun openFromLink(note: SampleNote) {
        pointer.moveTo(targets.pointIn(note.linkTarget, xShare = LINK_X_SHARE))
        pauseUpdatePreview(UpdatePreviewShortPause)
        openNotes = openNotes + note
        activeNote = note
        pauseUpdatePreview(UpdatePreviewLongPause)
    }

    // Replays the preview steps while the page is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                openNotes = listOf(SampleNote.TRIPS)
                activeNote = SampleNote.TRIPS
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                pauseUpdatePreview(UpdatePreviewStepPause)
                isPointerShown = true
                openFromLink(SampleNote.PACKING)
                pointer.moveTo(targets.pointIn(SampleNote.TRIPS.tabTarget))
                pauseUpdatePreview(UpdatePreviewShortPause)
                activeNote = SampleNote.TRIPS
                pauseUpdatePreview(UpdatePreviewStepPause)
                openFromLink(SampleNote.PARIS)
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            Column {
                UpdatePreviewTabRow(
                    tabs = openNotes.map { note ->
                        UpdatePreviewTab(stringResource(note.title), Res.drawable.file_text, targets.targetModifier(note.tabTarget))
                    },
                    activeTabIndex = openNotes.indexOf(activeNote)
                )
                UpdatePreviewNote(title = stringResource(activeNote.title)) {
                    when (activeNote) {
                        SampleNote.TRIPS -> {
                            LinkToNote(SampleNote.PACKING, targets)
                            LinkToNote(SampleNote.PARIS, targets)
                        }
                        SampleNote.PACKING -> {
                            UpdatePreviewTodo(
                                CheckboxBlock(id = "passport", text = stringResource(Res.string.whatsnew_preview_callout_box_passport), isChecked = true)
                            )
                            UpdatePreviewTodo(CheckboxBlock(id = "tickets", text = stringResource(Res.string.whatsnew_preview_callout_box_tickets)))
                        }
                        SampleNote.PARIS ->
                            UpdatePreviewTextLine(AnnotatedString(stringResource(Res.string.whatsnew_preview_callout_box_flight)))
                    }
                }
            }
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The app's own block that links to another note. */
@Composable
private fun LinkToNote(note: SampleNote, targets: UpdatePreviewTargets) {
    val block = LinkedNoteBlock(id = note.name, linkedNoteId = note.name)
    val metadata = sampleMetadata(noteId = note.name, title = stringResource(note.title))
    UpdatePreviewBlockPlace(block, modifier = targets.targetModifier(note.linkTarget)) {
        Box(modifier = blockContentModifier(block)) {
            LinkedNoteBlockView(
                block = block,
                inSelectionMode = false,
                onToggleSelection = {},
                onOpenNote = {},
                getNoteMetadata = { metadata }
            )
        }
    }
}

/** The saved details a link block reads for its title. */
private fun sampleMetadata(noteId: String, title: String): NoteMetadataEntity = NoteMetadataEntity(
    noteId = noteId,
    title = title,
    folderId = null,
    isDaily = false,
    dateString = null,
    createdAt = 0L,
    updatedAt = 0L,
    filePath = ""
)
