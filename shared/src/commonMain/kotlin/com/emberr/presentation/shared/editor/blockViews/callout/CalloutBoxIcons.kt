// Lays out an editor row with the icons of the Callout 2 boxes that start on it, opens the icon picker when one is tapped, and names the menu action that sets an icon.
package com.emberr.presentation.shared.editor.blockViews.callout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.editor.text.FirstTextLineCenter
import com.emberr.presentation.shared.icons.DesktopIconMenuContentWithoutUploads
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.presentation.shared.icons.PhoneIconSheetWithoutUploads
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_add_icon
import emberr.shared.generated.resources.note_choose_icon
import org.jetbrains.compose.resources.stringResource

private const val CALLOUT_BOX_ICON_LAYOUT_ID = "callout-box-icon"

/** Lays out a row's block with the Callout 2 icons that start on it, each centered on the block's first text line, or on the block when it has no text. */
@Composable
fun BlockWithCalloutBoxIcons(
    frames: List<CalloutFrame>,
    onIconChange: (boxId: String, icon: String?) -> Unit,
    block: @Composable () -> Unit
) {
    val iconPlaces = remember(frames) { calloutBoxIconPlacesOf(frames) }
    val blockTopPadding = calloutContentTopPaddingOf(frames)
    val blockBottomPadding = calloutContentBottomPaddingOf(frames)
    Layout(
        content = {
            block()
            iconPlaces.forEach { place ->
                CalloutBoxIcon(
                    icon = place.icon,
                    onIconChange = { icon -> onIconChange(place.boxId, icon) },
                    modifier = Modifier.layoutId(CALLOUT_BOX_ICON_LAYOUT_ID)
                )
            }
        }
    ) { measurables, constraints ->
        val (iconMeasurables, blockMeasurables) = measurables.partition { it.layoutId == CALLOUT_BOX_ICON_LAYOUT_ID }
        val blockPlaceables = blockMeasurables.map { it.measure(constraints) }
        val iconPlaceables = iconMeasurables.map { it.measure(Constraints()) }
        val width = (blockPlaceables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (blockPlaceables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            blockPlaceables.forEach { placeable -> placeable.place(0, 0) }
            if (iconPlaceables.isEmpty()) return@layout
            val blockCenter = (blockTopPadding.roundToPx() + height - blockBottomPadding.roundToPx()) / 2
            val iconCenter = firstTextLineCenterOf(blockPlaceables) ?: blockCenter
            iconPlaceables.forEachIndexed { index, iconPlaceable ->
                iconPlaceable.place(iconPlaces[index].start.roundToPx(), iconCenter - iconPlaceable.height / 2)
            }
        }
    }
}

/** Gives the middle of the topmost first text line among the measured block parts, or null when none of them shows text. */
private fun firstTextLineCenterOf(placeables: List<Placeable>): Int? =
    placeables.map { it[FirstTextLineCenter] }.filter { it != AlignmentLine.Unspecified }.minOrNull()

/** One Callout 2 icon; tapping it opens the icon picker, which sets or removes the icon. */
@Composable
private fun CalloutBoxIcon(icon: String, onIconChange: (String?) -> Unit, modifier: Modifier) {
    var showsPicker by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        NoteIconView(
            savedIcon = icon,
            iconSize = CalloutBoxIconSize,
            modifier = Modifier.clickable(interactionSource = null, indication = null) { showsPicker = true }
        ) { emoji ->
            Text(text = emoji, style = MaterialTheme.typography.bodyLarge)
        }
        CalloutBoxIconPicker(
            expanded = showsPicker,
            currentIcon = icon,
            onDismiss = { showsPicker = false },
            onIconChange = onIconChange
        )
    }
}

/** The icon picker for a Callout 2: a bottom sheet on phones and a menu under the icon on desktop, without uploads. */
@Composable
private fun CalloutBoxIconPicker(expanded: Boolean, currentIcon: String, onDismiss: () -> Unit, onIconChange: (String?) -> Unit) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DesktopIconMenuContentWithoutUploads(currentIcon = currentIcon, onIconChange = onIconChange, onDismiss = onDismiss)
        }
    } else {
        PhoneIconSheetWithoutUploads(expanded = expanded, currentIcon = currentIcon, onDismiss = onDismiss, onIconChange = onIconChange)
    }
}

/** The label of the menu action that sets a Callout 2's icon: Add Icon when it has none, Choose Icon when it has one. */
@Composable
fun calloutBoxIconActionLabel(icon: String?): String =
    stringResource(if (icon == null) Res.string.editor_add_icon else Res.string.note_choose_icon)
