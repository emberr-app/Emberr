// The floating bar shown while blocks are selected on phones, with pin, delete, color, style, copy and add actions.
package com.emberr.presentation.shared.editor.selection

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import com.emberr.presentation.shared.editor.blockViews.FloatingLinkedNotePreviewOptions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.canHaveBlockColors
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.blockViews.LinkedNoteOptionsMenu
import com.emberr.presentation.shared.editor.blockViews.callout.calloutBoxIconActionLabel
import com.emberr.presentation.shared.icons.PhoneIconSheetWithoutUploads
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.emoji_smile
import emberr.shared.generated.resources.eye_open
import emberr.shared.generated.resources.scissor2
import emberr.shared.generated.resources.select_all
import emberr.shared.generated.resources.text_tool_2
import emberr.shared.generated.resources.thumbtack
import emberr.shared.generated.resources.thumbtack_filled
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.shared.editor.toolbar.DefaultCornerShape
import com.emberr.presentation.shared.editor.toolbar.FloatingTextAndBackgroundColors
import emberr.shared.generated.resources.editor_pin
import emberr.shared.generated.resources.editor_pin_block
import emberr.shared.generated.resources.editor_unpin
import emberr.shared.generated.resources.editor_unpin_block
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.editor_color
import emberr.shared.generated.resources.background_color
import emberr.shared.generated.resources.editor_add_above
import emberr.shared.generated.resources.editor_add_below
import emberr.shared.generated.resources.editor_add_block_above_sentence_case
import emberr.shared.generated.resources.editor_add_block_below_sentence_case
import emberr.shared.generated.resources.editor_clear_selection_sentence_case
import emberr.shared.generated.resources.editor_copy
import emberr.shared.generated.resources.editor_cut
import emberr.shared.generated.resources.editor_preview
import emberr.shared.generated.resources.editor_select_all
import emberr.shared.generated.resources.editor_select_all_title_case
import emberr.shared.generated.resources.editor_style_blocks
import emberr.shared.generated.resources.editor_style_selected_blocks

@Composable
fun SelectionModeObserver(isSelectionMode: Boolean, onSelectionModeChange: (Boolean) -> Unit) {
    LaunchedEffect(isSelectionMode) { onSelectionModeChange(isSelectionMode) }
}

/** Shows the selection bar for the selected blocks; an icon button that opens the icon sheet appears when the only selected block is a Callout 2. */
@Composable
fun BlockSelectionPill(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    onAddBlockAbove: () -> Unit,
    onAddBlockBelow: () -> Unit,
    onTogglePin: () -> Unit,
    isSelectionPinned: Boolean = false,
    selectedBlocks: List<NoteBlock> = emptyList(),
    onUpdateLinkedNoteOptions: (id: String, showIcon: Boolean, showCoverImage: Boolean) -> Unit = { _, _, _ -> },
    showStyleButton: Boolean = false,
    isStyleBarOpen: Boolean = false,
    onToggleStyleBar: () -> Unit = {},
    onSetBackgroundColor: ((String?) -> Unit)? = null,
    onSetTextColor: ((String?) -> Unit)? = null,
    onSetCalloutBoxIcon: ((boxId: String, icon: String?) -> Unit)? = null,
    hazeState: HazeState,
    onSelectionBarWidthChange: (Dp) -> Unit = {}
) {
    val selectedLinkedNoteBlock = selectedBlocks.singleOrNull() as? LinkedNoteBlock
    val selectedCalloutBox = selectedBlocks.singleOrNull() as? CalloutBoxBlock
    var showLinkedNoteOptions by remember { mutableStateOf(false) }
    var selectionBarWidth by remember { mutableStateOf(Dp.Unspecified) }
    val density = LocalDensity.current
    var isChoosingColor by remember { mutableStateOf(false) }
    var isChoosingIcon by remember { mutableStateOf(false) }
    val showsColorButton = onSetBackgroundColor != null && onSetTextColor != null && selectedBlocks.any { it.canHaveBlockColors() }
    val showsIconButton = selectedCalloutBox != null && onSetCalloutBoxIcon != null

    val tint = MaterialTheme.colorScheme.primary

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showsIconButton) {
                PhoneIconSheetWithoutUploads(
                    expanded = isChoosingIcon,
                    currentIcon = selectedCalloutBox.icon,
                    onDismiss = { isChoosingIcon = false },
                    onIconChange = { savedIcon -> onSetCalloutBoxIcon(selectedCalloutBox.id, savedIcon) }
                )
            }
            if (!isDesktopPlatform && showLinkedNoteOptions && selectedLinkedNoteBlock != null) {
                FloatingLinkedNotePreviewOptions(
                    block = selectedLinkedNoteBlock,
                    hazeState = hazeState,
                    onUpdateOptions = { showIcon, showCoverImage ->
                        onUpdateLinkedNoteOptions(selectedLinkedNoteBlock.id, showIcon, showCoverImage)
                    },
                    modifier = Modifier.width(selectionBarWidth)
                )
            }
            if (isChoosingColor && showsColorButton) {
                FloatingTextAndBackgroundColors(
                    hazeState = hazeState,
                    onTextColorChosen = onSetTextColor,
                    onBackgroundColorChosen = onSetBackgroundColor,
                    onClose = { isChoosingColor = false },
                    modifier = Modifier.width(selectionBarWidth)
                )
            }
            Surface(
                shape = DefaultCornerShape,
                color = Color.Transparent,
                modifier = Modifier
                    .onSizeChanged { size ->
                        val measuredWidth = with(density) { size.width.toDp() }
                        if (measuredWidth != selectionBarWidth) {
                            selectionBarWidth = measuredWidth
                            onSelectionBarWidthChange(measuredWidth)
                        }
                    }
                    .padding(bottom = if (isDesktopPlatform) 32.dp else BOTTOM_BAR_BOTTOM_PADDING)
                    .emberrBorder(DefaultCornerShape)
                    .customEmberrShadow(DefaultCornerShape)
                    .clip(DefaultCornerShape)
                    .emberrBlur(hazeState, EmberrBlur.Regular)
            ) {
                val scrollState = rememberScrollState()
                val divider = @Composable {
                    Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(18.dp).background(tint.copy(alpha = 0.2f)))
                }

                Row(
                    modifier = Modifier
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val iconSize = 18.dp
                    IconTooltip(text = stringResource(Res.string.editor_clear_selection_sentence_case), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.x), null, modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onClearSelection() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    Text("$selectedCount", modifier = Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyLarge, color = tint)
                    divider()

                    IconTooltip(text = if (isSelectionPinned) stringResource(Res.string.editor_unpin) else stringResource(Res.string.editor_pin), position = IconTooltipPosition.Above) {
                        Box(
                            modifier = Modifier
                                .clip(SmallRoundedCornerShape)
                                .clickable { onTogglePin() }
                                .size(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(if (isSelectionPinned) Res.drawable.thumbtack_filled else Res.drawable.thumbtack),
                                if (isSelectionPinned) stringResource(Res.string.editor_unpin_block) else stringResource(Res.string.editor_pin_block),
                                modifier = Modifier.size(iconSize),
                                tint = tint
                            )
                        }
                    }
                    IconTooltip(text = stringResource(Res.string.common_delete), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.trash), stringResource(Res.string.common_delete), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onDelete() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    divider()

                    if (selectedLinkedNoteBlock != null) {
                        Box {
                            IconTooltip(text = stringResource(Res.string.editor_preview), position = IconTooltipPosition.Above) {
                                Box(
                                    modifier = Modifier
                                        .clip(SmallRoundedCornerShape)
                                        .background(
                                            if (showLinkedNoteOptions && !isDesktopPlatform) tint.copy(alpha = 0.15f) else Color.Transparent
                                        )
                                        .clickable { showLinkedNoteOptions = !showLinkedNoteOptions }
                                        .size(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painterResource(Res.drawable.eye_open),
                                        stringResource(Res.string.editor_preview),
                                        modifier = Modifier.size(iconSize + 3.dp),
                                        tint = tint
                                    )
                                }
                            }
                            if (isDesktopPlatform) LinkedNoteOptionsMenu(
                                expanded = showLinkedNoteOptions,
                                onDismiss = { showLinkedNoteOptions = false },
                                block = selectedLinkedNoteBlock,
                                onUpdateOptions = { showIcon, showCoverImage ->
                                    onUpdateLinkedNoteOptions(selectedLinkedNoteBlock.id, showIcon, showCoverImage)
                                }
                            )
                        }
                        divider()
                    }

                    if (showsIconButton) {
                        val iconButtonLabel = calloutBoxIconActionLabel(selectedCalloutBox.icon)
                        IconTooltip(text = iconButtonLabel, position = IconTooltipPosition.Above) {
                            Icon(
                                painterResource(Res.drawable.emoji_smile),
                                iconButtonLabel,
                                modifier = Modifier.clip(SmallRoundedCornerShape).clickable { isChoosingIcon = true }.padding(8.dp).size(iconSize),
                                tint = tint
                            )
                        }
                    }
                    if (showsColorButton) {
                        IconTooltip(text = stringResource(Res.string.editor_color), position = IconTooltipPosition.Above) {
                            Box(
                                modifier = Modifier
                                    .clip(SmallRoundedCornerShape)
                                    .background(if (isChoosingColor) tint.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { isChoosingColor = !isChoosingColor }
                                    .size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(Res.drawable.background_color), stringResource(Res.string.editor_color), modifier = Modifier.size(iconSize + 1.dp), tint = tint)
                            }
                        }
                    }
                    if (showStyleButton) {
                        IconTooltip(text = stringResource(Res.string.editor_style_blocks), position = IconTooltipPosition.Above) {
                            Box(
                                modifier = Modifier
                                    .clip(SmallRoundedCornerShape)
                                    .background(if (isStyleBarOpen) tint.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { onToggleStyleBar() }
                                    .size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(Res.drawable.text_tool_2), stringResource(Res.string.editor_style_selected_blocks), modifier = Modifier.size(iconSize + 3.dp), tint = tint)
                            }
                        }
                    }
                    if (showStyleButton || showsColorButton || showsIconButton) {
                        divider()
                    }

                    IconTooltip(text = stringResource(Res.string.editor_select_all), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.select_all), stringResource(Res.string.editor_select_all_title_case), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onSelectAll() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    IconTooltip(text = stringResource(Res.string.editor_copy), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.copy), stringResource(Res.string.editor_copy), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onCopy() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    IconTooltip(text = stringResource(Res.string.editor_cut), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.scissor2), stringResource(Res.string.editor_cut), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onCut() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    divider()
                    IconTooltip(text = stringResource(Res.string.editor_add_block_above_sentence_case), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.arrow_up), stringResource(Res.string.editor_add_above), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onAddBlockAbove() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                    IconTooltip(text = stringResource(Res.string.editor_add_block_below_sentence_case), position = IconTooltipPosition.Above) {
                        Icon(painterResource(Res.drawable.arrow_down), stringResource(Res.string.editor_add_below), modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onAddBlockBelow() }.padding(8.dp).size(iconSize), tint = tint)
                    }
                }
            }
        }
    }
}
