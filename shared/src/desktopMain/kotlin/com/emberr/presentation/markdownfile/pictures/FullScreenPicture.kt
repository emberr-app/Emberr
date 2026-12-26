// Shows a clicked picture over the whole page, the same way notes do.
package com.emberr.presentation.markdownfile.pictures

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.media.ImageDownloader
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.markdownfile.preview.PreviewPicture
import com.emberr.presentation.shared.editor.components.FullScreenImageScreen
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_failed_to_copy_image
import emberr.shared.generated.resources.editor_failed_to_save_image
import emberr.shared.generated.resources.editor_image_copied
import emberr.shared.generated.resources.editor_image_saved_to_downloads
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

/** A picture that was clicked, the section it is in and where it is in the window, which is where it grows from. */
data class OpenedPicture(val sectionId: String, val picture: PreviewPicture, val boundsInRoot: Rect?)

/** Shows the picture with its buttons; Escape closes it, and it can't be deleted while onDelete is null. */
@Composable
fun FullScreenPicture(openedPicture: OpenedPicture, onClose: () -> Unit, onDelete: (() -> Unit)?) {
    val shownPicture = openedPicture.picture.shownPicture ?: return
    val file = shownPicture.pictureFile.file
    val scope = rememberCoroutineScope()
    val imageDownloader = koinInject<ImageDownloader>()
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            val isEscape = event.key == Key.Escape && event.type == KeyEventType.KeyDown
            if (isEscape) onClose()
            isEscape
        }
    ) {
        FullScreenImageScreen(
            request = rememberPictureRequest(shownPicture.pictureFile),
            localImagePath = file.path,
            hasLocalFile = true,
            thumbnailBoundsInRoot = openedPicture.boundsInRoot,
            imageWidthToHeightRatio = shownPicture.width / shownPicture.height,
            onBack = onClose,
            onDownload = {
                // Copies the picture to Downloads and says whether it worked.
                scope.launch {
                    val isSaved = imageDownloader.downloadImage(file.path, file.name)
                    val message = if (isSaved) Res.string.editor_image_saved_to_downloads else Res.string.editor_failed_to_save_image
                    showNativeToast(getString(message))
                }
            },
            onCopy = {
                // Puts the picture on the clipboard and says whether it worked.
                scope.launch {
                    val isCopied = ImageClipboard.copyImageToClipboard(file.path)
                    val message = if (isCopied) Res.string.editor_image_copied else Res.string.editor_failed_to_copy_image
                    showNativeToast(getString(message))
                }
            },
            onDelete = onDelete
        )
    }
}
