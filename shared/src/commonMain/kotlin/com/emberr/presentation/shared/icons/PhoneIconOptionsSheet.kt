// The phone sheet for choosing a note icon, and the emoji sheet it opens.
package com.emberr.presentation.shared.icons

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_choose_icon
import emberr.shared.generated.resources.note_pick_emoji
import emberr.shared.generated.resources.note_remove_icon
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The phone icon sheet with its emoji sheet, a trash button when there is an icon, and no upload button when onUploadClick is null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneIconOptionsSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    noteIcon: String?,
    onIconPicked: (savedIcon: String) -> Unit,
    onUploadClick: (() -> Unit)?,
    onRemoveIcon: () -> Unit
) {
    var showsEmojiSheet by remember { mutableStateOf(false) }
    // Closes the emoji sheet whenever the icon sheet closes, so the next open starts on the icon grid.
    LaunchedEffect(expanded) {
        if (!expanded) showsEmojiSheet = false
    }

    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.note_choose_icon),
        headerAction = if (noteIcon != null) {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.note_remove_icon),
                tint = MaterialTheme.colorScheme.error,
                tooltip = stringResource(Res.string.note_remove_icon),
                closesSheet = true,
                onClick = onRemoveIcon
            )
        } else {
            null
        },
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        val closeAndUpload: (() -> Unit)? = if (onUploadClick != null) {
            { closeAnd(onUploadClick) }
        } else {
            null
        }
        PhoneIconSheetBody(
            currentIcon = noteIcon,
            onPackIconPicked = { savedIcon -> closeAnd { onIconPicked(savedIcon) } },
            onEmojiClick = { showsEmojiSheet = true },
            onUploadClick = closeAndUpload
        )
      }
    }

    EmberrBottomSheet(
        expanded = expanded && showsEmojiSheet,
        onDismiss = { showsEmojiSheet = false },
        title = stringResource(Res.string.note_pick_emoji),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { _ ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        EmojiPickerSheetContent(
            onEmojiSelected = { emoji ->
                showsEmojiSheet = false
                onDismiss()
                onIconPicked(emoji)
            }
        )
      }
    }
}
