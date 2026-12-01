package com.emberr.presentation.whatsnew

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.DefaultBlockShape
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_image_pasted
import emberr.shared.generated.resources.editor_paste
import emberr.shared.generated.resources.editor_paste_image
import emberr.shared.generated.resources.whatsnew_preview_images_note_text
import emberr.shared.generated.resources.whatsnew_preview_images_note_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val PASTED_COVER_PATH = "files/covers/gradient_sea.png"
private const val PASTED_IMAGE_WIDTH_TO_HEIGHT_RATIO = 8f / 3f
private val DesktopNoteMaxWidth = 620.dp

@Composable
internal fun PasteImagesUpdatePreview() {
    var isImagePasted by remember { mutableStateOf(false) }
    var areKeysShown by remember { mutableStateOf(false) }
    var isMenuShown by remember { mutableStateOf(false) }
    var isMenuItemPressed by remember { mutableStateOf(false) }
    var isToastShown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            isImagePasted = false
            isToastShown = false
            delay(1500.milliseconds)
            if (isDesktopPlatform) {
                areKeysShown = true
                delay(450.milliseconds)
                areKeysShown = false
            } else {
                isMenuShown = true
                delay(900.milliseconds)
                isMenuItemPressed = true
                delay(350.milliseconds)
                isMenuItemPressed = false
                isMenuShown = false
            }
            isImagePasted = true
            isToastShown = true
            delay(2000.milliseconds)
            isToastShown = false
            delay(2200.milliseconds)
        }
    }

    UpdatePreviewFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = UpdatePreviewNoteTopPadding)
        ) {
            UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(18.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                PastedImageNote(
                    isImagePasted = isImagePasted,
                    modifier = Modifier
                        .then(if (isDesktopPlatform) Modifier.widthIn(max = DesktopNoteMaxWidth) else Modifier)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )
                if (!isDesktopPlatform) {
                    PasteUpdatePreviewTextMenu(
                        labels = listOf(Res.string.editor_paste, Res.string.editor_paste_image),
                        pressedLabel = if (isMenuItemPressed) Res.string.editor_paste_image else null,
                        isShown = isMenuShown,
                        modifier = Modifier.padding(top = 34.dp)
                    )
                }
            }
        }
        if (isDesktopPlatform) {
            UpdatePreviewKeyCaps(
                keys = listOf("Ctrl", "V"),
                isShown = areKeysShown,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        }
        PasteUpdatePreviewToast(
            message = stringResource(Res.string.editor_image_pasted),
            isShown = isToastShown,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun PastedImageNote(isImagePasted: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(Res.string.whatsnew_preview_images_note_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(Res.string.whatsnew_preview_images_note_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Crossfade(
            targetState = isImagePasted,
            animationSpec = tween(300),
            label = "pasted_image",
            modifier = Modifier.animateContentSize(tween(300))
        ) { showsImage ->
            if (showsImage) {
                AsyncImage(
                    model = remember { Res.getUri(PASTED_COVER_PATH) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .aspectRatio(PASTED_IMAGE_WIDTH_TO_HEIGHT_RATIO)
                        .clip(DefaultBlockShape)
                )
            } else {
                UpdatePreviewCaret(height = 22.dp, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
