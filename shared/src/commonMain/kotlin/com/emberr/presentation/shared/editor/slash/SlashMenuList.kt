// Draws a slash or block menu's sections and rows, with keyboard selection and side menus.
package com.emberr.presentation.shared.editor.slash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.colorpicker.EmberrDesktopColorPickerSubmenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowInnerPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowOuterPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.editor.text.LocalIsEditingTemplate
import com.emberr.presentation.shared.icons.DesktopIconMenuContentWithoutUploads
import com.emberr.presentation.shared.icons.DesktopIconMenuWidth
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.swatchColorOver
import com.emberr.ui.theme.textColorFor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.image
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt
import emberr.shared.generated.resources.editor_no_results_found
import org.jetbrains.compose.resources.stringResource

@Composable
fun DesktopSlashMenuContent(
    query: String,
    onChangeBlockType: (String) -> Unit,
    onToggleFormat: (String) -> Unit,
    onAdjustIndentation: (Boolean) -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onInsertMediaBlock: (String) -> Unit,
    onInsertText: (String) -> Unit,
    selectedIndex: Int = -1,
    customProperties: List<CustomPropertyEntity> = emptyList()
) {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val isEditingTemplate = LocalIsEditingTemplate.current
    val slashMenuLabels = rememberSlashMenuLabels()
    val filteredSections = remember(
        slashMenuLabels,
        query,
        onChangeBlockType,
        onToggleFormat,
        onAdjustIndentation,
        onSetAlignment,
        onInsertMediaBlock,
        onInsertText,
        usesTwentyFourHourClock,
        customProperties,
        isEditingTemplate
    ) {
        filteredSlashMenuSections(
            slashMenuLabels,
            query,
            onChangeBlockType,
            onToggleFormat,
            onAdjustIndentation,
            onSetAlignment,
            onInsertMediaBlock,
            onInsertText,
            usesTwentyFourHourClock,
            customProperties,
            isEditingTemplate
        )
    }

    SlashMenuList(sections = filteredSections, selectedIndex = selectedIndex)
}

/** Shows menu sections with their titles, dividers and rows, scrolling past maxHeight and keeping the keyboard-selected row in view. */
@Composable
fun SlashMenuList(sections: List<SlashMenuSectionData>, selectedIndex: Int = -1, maxHeight: Dp = 320.dp, bottomPadding: Dp = 0.dp) {
    val rows = remember(sections) {
        buildList {
            var flatIndex = 0
            sections.forEachIndexed { sectionIndex, section ->
                if (section.title.isNotEmpty()) {
                    add(SlashMenuRow.SectionHeader(section.title))
                }
                section.items.forEach { menuItem ->
                    add(SlashMenuRow.Entry(menuItem, flatIndex))
                    flatIndex++
                }
                val nextSection = sections.getOrNull(sectionIndex + 1)
                if (nextSection != null) {
                    add(if (nextSection.title.isEmpty()) SlashMenuRow.SectionDivider else SlashMenuRow.SectionSpacer)
                }
            }
        }
    }

    val listEdgePadding = if (isDesktopPlatform) 0.dp else PhoneSlashListEdgePadding
    val scrollState = rememberScrollState()
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val itemBoundsByFlatIndex = remember(sections) { mutableStateMapOf<Int, ClosedFloatingPointRange<Float>>() }

    // Scrolls just enough to show the keyboard-selected row when it moves out of view.
    LaunchedEffect(selectedIndex, sections) {
        val bounds = itemBoundsByFlatIndex[selectedIndex] ?: return@LaunchedEffect
        val viewportStart = scrollState.value.toFloat()
        val viewportEnd = viewportStart + viewportHeightPx

        if (bounds.endInclusive > viewportEnd) {
            scrollState.animateScrollTo((scrollState.value + (bounds.endInclusive - viewportEnd)).roundToInt())
        } else if (bounds.start < viewportStart) {
            scrollState.animateScrollTo(bounds.start.roundToInt())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .onGloballyPositioned { viewportHeightPx = it.size.height.toFloat() }
            .verticalScroll(scrollState)
            .padding(top = listEdgePadding, bottom = listEdgePadding + bottomPadding)
    ) {
        if (sections.isEmpty()) {
            Text(
                text = stringResource(Res.string.editor_no_results_found),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = if (isDesktopPlatform) {
                    Modifier.desktopMenuTextPadding()
                } else {
                    Modifier.padding(PhoneNoResultsPadding)
                }
            )
        } else {
            rows.forEach { row ->
                when (row) {
                    is SlashMenuRow.SectionHeader -> SlashMenuHeader(row.title)
                    is SlashMenuRow.Entry -> {
                        val boundsModifier = Modifier.onGloballyPositioned { coordinates ->
                            val top = coordinates.positionInParent().y
                            val bottom = top + coordinates.size.height
                            itemBoundsByFlatIndex[row.flatIndex] = top..bottom
                        }
                        val submenuSections = row.item.submenuSections
                        val customColorPick = row.item.customColorPick
                        val iconPick = row.item.iconPick
                        if (iconPick != null) {
                            SlashMenuIconPickItem(
                                item = row.item,
                                iconPick = iconPick,
                                isSelected = row.flatIndex == selectedIndex,
                                modifier = boundsModifier
                            )
                        } else if (customColorPick != null) {
                            SlashMenuCustomColorItem(
                                item = row.item,
                                customColorPick = customColorPick,
                                isSelected = row.flatIndex == selectedIndex,
                                modifier = boundsModifier
                            )
                        } else if (submenuSections == null) {
                            SlashMenuItem(
                                text = row.item.label,
                                icon = row.item.icon,
                                isSelected = row.flatIndex == selectedIndex,
                                onClick = row.item.action,
                                modifier = boundsModifier,
                                shortcutHint = row.item.shortcutHint
                            )
                        } else {
                            SlashMenuItemWithSubmenu(
                                item = row.item,
                                submenuSections = submenuSections,
                                isSelected = row.flatIndex == selectedIndex,
                                submenuMaxHeight = maxHeight,
                                modifier = boundsModifier
                            )
                        }
                    }
                    SlashMenuRow.SectionSpacer -> Spacer(modifier = Modifier.height(12.dp))
                    SlashMenuRow.SectionDivider -> SlashMenuDivider()
                }
            }
        }
    }
}

private sealed interface SlashMenuRow {
    data class SectionHeader(val title: String) : SlashMenuRow
    data class Entry(val item: SlashMenuItemData, val flatIndex: Int) : SlashMenuRow
    data object SectionSpacer : SlashMenuRow
    data object SectionDivider : SlashMenuRow
}

private val SlashSubmenuWidth = 260.dp
private val PhoneSlashRowOuterPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
private val PhoneSlashRowInnerPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
private val PhoneSlashListEdgePadding = 4.dp
private val PhoneNoResultsPadding = 16.dp
private val PhoneDividerPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
private const val PhoneDividerAlpha = 0.15f

@Composable
private fun SlashMenuItemWithSubmenu(
    item: SlashMenuItemData,
    submenuSections: List<SlashMenuSectionData>,
    isSelected: Boolean,
    submenuMaxHeight: Dp,
    modifier: Modifier = Modifier
) {
    EmberrDesktopSubmenu(
        modifier = modifier,
        menuWidthEstimate = SlashSubmenuWidth,
        anchor = { openSubmenu, isSubmenuOpen ->
            SlashMenuItem(
                text = item.label,
                icon = item.icon,
                isSelected = isSelected || isSubmenuOpen,
                onClick = openSubmenu,
                showsSubmenuChevron = true
            )
        }
    ) { isSubmenuOpen, closeSubmenu ->
        EmberrDesktopMenu(
            expanded = isSubmenuOpen,
            onDismissRequest = closeSubmenu,
            modifier = Modifier.width(SlashSubmenuWidth)
        ) {
            SlashMenuList(sections = submenuSections, maxHeight = submenuMaxHeight)
        }
    }
}

@Composable
private fun SlashMenuCustomColorItem(
    item: SlashMenuItemData,
    customColorPick: SlashMenuCustomColorPick,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    EmberrDesktopColorPickerSubmenu(
        startColorHex = customColorPick.startColorHex,
        onColorPicked = customColorPick.onColorPicked,
        modifier = modifier,
        anchor = { openPicker, isPickerOpen ->
            SlashMenuItem(
                text = item.label,
                icon = item.icon,
                isSelected = isSelected || isPickerOpen,
                onClick = openPicker,
                showsSubmenuChevron = true
            )
        }
    )
}

/** A menu row that opens the icon picker in a menu beside it, without uploads, with Remove when an icon is set. */
@Composable
private fun SlashMenuIconPickItem(
    item: SlashMenuItemData,
    iconPick: SlashMenuIconPick,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    EmberrDesktopSubmenu(
        modifier = modifier,
        opensOnHover = false,
        menuWidthEstimate = DesktopIconMenuWidth,
        anchor = { openPicker, isPickerOpen ->
            SlashMenuItem(
                text = item.label,
                icon = item.icon,
                isSelected = isSelected || isPickerOpen,
                onClick = openPicker,
                showsSubmenuChevron = true
            )
        }
    ) { isPickerOpen, closePicker ->
        EmberrDesktopMenu(expanded = isPickerOpen, onDismissRequest = closePicker) {
            DesktopIconMenuContentWithoutUploads(currentIcon = iconPick.currentIcon, onIconChange = iconPick.onIconChange, onDismiss = closePicker)
        }
    }
}

/** Shows one slash menu row: icon, label, an optional shortcut hint and an optional submenu arrow. */
@Composable
private fun SlashMenuItem(
    text: String,
    icon: SlashMenuIcon,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showsSubmenuChevron: Boolean = false,
    shortcutHint: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowOuterPadding else PhoneSlashRowOuterPadding)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { onClick() }
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneSlashRowInnerPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(SlashMenuIconSlot),
            contentAlignment = Alignment.Center
        ) {
            when (icon) {
                is SlashMenuIcon.Drawable -> Icon(
                    painterResource(icon.resource),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(icon.size)
                )
                is SlashMenuIcon.Vector -> Icon(
                    icon.image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(icon.size)
                )
                is SlashMenuIcon.Label -> Text(
                    icon.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                is SlashMenuIcon.NoteIcon -> NoteIconView(savedIcon = icon.savedIcon, iconSize = SlashMenuIconSize) { emoji ->
                    Text(emoji, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                is SlashMenuIcon.ColorDot -> SlashMenuColorDot(icon.color)
                is SlashMenuIcon.NoteColorDot -> {
                    val isDarkTheme = LocalAppIsDark.current
                    val color = HighlightColor.named(icon.colorName)
                    SlashMenuColorDot(
                        if (icon.isTextColor) color.textColorFor(isDarkTheme)
                        else color.swatchColorOver(MaterialTheme.colorScheme.background, isDarkTheme)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (shortcutHint != null) 1 else Int.MAX_VALUE,
            autoSize = if (shortcutHint != null) shrinkToFitOneLine(MaterialTheme.typography.bodyLarge) else null,
            modifier = if (showsSubmenuChevron || shortcutHint != null) Modifier.weight(1f) else Modifier
        )
        if (shortcutHint != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                shortcutHint,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                maxLines = 1
            )
        }
        if (showsSubmenuChevron) {
            Icon(
                painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** The line between untitled sections: the shared desktop menu divider, or the phone's own line. */
@Composable
private fun SlashMenuDivider() {
    if (isDesktopPlatform) {
        EmberrDesktopMenuDivider()
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(PhoneDividerPadding),
        color = MaterialTheme.colorScheme.outline.copy(alpha = PhoneDividerAlpha).orHighContrastLine()
    )
}

/** A section's title: the shared desktop menu heading, or the phone's own bold faded title. */
@Composable
private fun SlashMenuHeader(title: String) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuSectionHeading(title)
        return
    }
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
    )
}

private val SlashMenuColorDotSize = 14.dp

@Composable
private fun SlashMenuColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(SlashMenuColorDotSize)
            .clip(CircleShape)
            .background(color)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
    )
}
