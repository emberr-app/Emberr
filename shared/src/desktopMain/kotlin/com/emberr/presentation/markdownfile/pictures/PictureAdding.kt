// Adds pictures to a text file by pasting them, picking them or dropping them on the page.
package com.emberr.presentation.markdownfile.pictures

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.emberr.domain.util.media.ClipboardImage
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.media.isImageExtension
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_failed_to_save_image
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.io.IOException

/** Saves pictures beside a text file and hands on their addresses; droppedAt is null for pictures that go to the cursor. */
class PictureAdder(
    private val textFile: File,
    private val scope: CoroutineScope,
    private val onAdded: (addresses: List<String>, droppedAt: Int?) -> Unit,
    private val onFailed: () -> Unit
) {

    /** Adds the pictures on the clipboard. */
    fun pasteFromClipboard() {
        // Reads and saves the pictures without holding up typing.
        scope.launch { save(ImageClipboard.readImages(), droppedAt = null) }
    }

    /** Adds the pictures among picked or dropped files. */
    fun addFiles(files: List<File>, droppedAt: Int?) {
        val pictures = files.filter { file -> file.isFile && isImageExtension(file.extension) }
        if (pictures.isEmpty()) return
        // Copies the pictures without holding up typing.
        scope.launch { save(pictures.map { file -> ClipboardImage.FromFile(file.path) }, droppedAt) }
    }

    /** Saves the pictures, adds the ones that worked and reports when any didn't. */
    private suspend fun save(pictures: List<ClipboardImage>, droppedAt: Int?) {
        val addresses = savePicturesBeside(textFile, pictures)
        if (addresses.isNotEmpty()) onAdded(addresses, droppedAt)
        if (addresses.isEmpty() || addresses.size < pictures.size) onFailed()
    }
}

/** Remembers the picture adder of a text file, which stops when its window closes. */
@Composable
fun rememberPictureAdder(textFile: File, onAdded: (addresses: List<String>, droppedAt: Int?) -> Unit): PictureAdder {
    val scope = rememberCoroutineScope()
    val latestOnAdded by rememberUpdatedState(onAdded)
    val latestFailureMessage by rememberUpdatedState(stringResource(Res.string.editor_failed_to_save_image))
    return remember(textFile, scope) {
        PictureAdder(
            textFile = textFile,
            scope = scope,
            onAdded = { addresses, droppedAt -> latestOnAdded(addresses, droppedAt) },
            onFailed = { showNativeToast(latestFailureMessage) }
        )
    }
}

/** Pastes with Ctrl+V when the clipboard holds a picture instead of text, and returns whether it did. */
fun handlePastePictureShortcut(event: KeyEvent, onPastePicture: (() -> Unit)?): Boolean {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    val isPasteShortcut = isCommandPressed && !event.isShiftPressed && !event.isAltPressed && event.key == Key.V
    if (onPastePicture == null || !isPasteShortcut || event.type != KeyEventType.KeyDown) return false
    if (!ImageClipboard.holdsImageToPasteAsBlock()) return false
    onPastePicture()
    return true
}

/** Takes files dropped on the page, with where in the window they were dropped. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.fileDropTarget(isEnabled: Boolean, onFilesDropped: (files: List<File>, positionInWindow: Offset) -> Unit): Modifier {
    val latestOnFilesDropped by rememberUpdatedState(onFilesDropped)
    val target = remember {
        /** Takes the drop with the newest callback. */
        object : DragAndDropTarget {
            /** Hands on the dropped files and returns whether there were any. */
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val files = droppedFilesOf(event)
                if (files.isEmpty()) return false
                latestOnFilesDropped(files, positionInWindowOf(event))
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            isEnabled && event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
        },
        target = target
    )
}

/** Reads the dropped files, or none when the other app takes them back. */
@OptIn(ExperimentalComposeUiApi::class)
private fun droppedFilesOf(event: DragAndDropEvent): List<File> = try {
    val files = event.awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
    files.orEmpty().filterIsInstance<File>()
} catch (_: UnsupportedFlavorException) {
    emptyList()
} catch (_: IOException) {
    emptyList()
}

/** Finds where files were dropped, in the pixels of the screen instead of the window system's units. */
@OptIn(ExperimentalComposeUiApi::class)
private fun positionInWindowOf(event: DragAndDropEvent): Offset {
    val dropEvent = event.nativeEvent as? DropTargetDropEvent ?: return Offset.Zero
    val screenScale = dropEvent.dropTargetContext.component.graphicsConfiguration.defaultTransform.scaleX.toFloat()
    return Offset(dropEvent.location.x * screenScale, dropEvent.location.y * screenScale)
}
