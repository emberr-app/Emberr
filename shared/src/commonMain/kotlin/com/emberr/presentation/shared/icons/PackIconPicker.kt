// The icon picker for notes: a searchable grid of pack icons with emoji and upload buttons.
package com.emberr.presentation.shared.icons

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.domain.icons.NoteIconValue
import com.emberr.domain.icons.PackIconShape
import com.emberr.domain.icons.PackIconWeight
import com.emberr.domain.icons.ReiconPack
import com.emberr.domain.icons.matching
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.emoji_smile
import emberr.shared.generated.resources.note_icon_filled
import emberr.shared.generated.resources.note_icon_outline
import emberr.shared.generated.resources.note_no_icons_found
import emberr.shared.generated.resources.note_pick_emoji
import emberr.shared.generated.resources.note_search_icons
import emberr.shared.generated.resources.note_upload_icon
import emberr.shared.generated.resources.note_remove_icon
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.upload2
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val PhoneIconSheetGridHeight = 460.dp
private val PhoneIconSheetBarSpace = 78.dp
private val PhoneIconSheetSidePadding = 20.dp
private val FloatingIconButtonSize = 50.dp
private val DesktopIconGridWidth = 384.dp
private val DesktopIconPanelSidePadding = 8.dp
internal val DesktopIconMenuWidth = DesktopIconGridWidth + DesktopIconPanelSidePadding * 2
internal val DesktopEmojiPickerWidth = 340.dp
internal val DesktopEmojiPickerHeight = 380.dp
private val DesktopIconGridHeight = 300.dp
private val IconCellShape = RoundedCornerShape(8.dp)

/** The icon picker's chosen weight (outline or filled) and search text. */
private class PackIconPickerState(startingWeight: PackIconWeight) {
    var weight by mutableStateOf(startingWeight)
    var searchText by mutableStateOf("")
}

/** Keeps the picker state, starting on the weight of the current icon when it is a pack icon. */
@Composable
private fun rememberPackIconPickerState(currentIcon: String?): PackIconPickerState = remember {
    val currentWeight = (NoteIconValue.fromSaved(currentIcon) as? NoteIconValue.PackIcon)?.weight
    PackIconPickerState(currentWeight ?: PackIconWeight.OUTLINE)
}

/** Loads the icons of the chosen weight and filters them by the search text; null while they load. */
@Composable
private fun rememberShownPackIcons(state: PackIconPickerState): List<PackIconShape>? {
    var weightIcons by remember(state.weight) { mutableStateOf<List<PackIconShape>?>(null) }
    // Loads the icons of the chosen weight again whenever the weight changes.
    LaunchedEffect(state.weight) { weightIcons = ReiconPack.icons(state.weight) }
    val loadedIcons = weightIcons ?: return null
    return remember(loadedIcons, state.searchText) { loadedIcons.matching(state.searchText) }
}

/** The phone icon sheet's content: the icon grid with a search field, an emoji button and, when uploads are allowed, an upload button. */
@Composable
internal fun PhoneIconSheetBody(
    currentIcon: String?,
    onPackIconPicked: (savedIcon: String) -> Unit,
    onEmojiClick: () -> Unit,
    onUploadClick: (() -> Unit)?
) {
    val pickerState = rememberPackIconPickerState(currentIcon)
    val shownIcons = rememberShownPackIcons(pickerState)
    val gridHazeState = remember { HazeState() }
    val gridState = rememberLazyGridState()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val keyboardHeightNow = WindowInsets.ime.getBottom(density)
    val fullKeyboardHeight = fullKeyboardHeightPx()
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    val navigationBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var weightPillsHeightPx by remember { mutableIntStateOf(0) }
    val weightPillsHeight = with(density) { weightPillsHeightPx.toDp() }
    ReportSheetContentScrolled(gridState)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gridHeight = with(density) {
            heightWhileKeyboardMoves(PhoneIconSheetGridHeight + sheetHeaderHeight, maxHeight, keyboardHeightNow.toDp(), fullKeyboardHeight.toDp())
        }
        PackIconGrid(
            shownIcons = shownIcons,
            currentIcon = currentIcon,
            gridState = gridState,
            onPackIconPicked = onPackIconPicked,
            contentPadding = PaddingValues(
                start = PhoneIconSheetSidePadding,
                top = sheetHeaderHeight + 8.dp,
                end = PhoneIconSheetSidePadding,
                bottom = PhoneIconSheetBarSpace + weightPillsHeight + 8.dp + navigationBarHeight
            ),
            modifier = Modifier.fillMaxWidth().height(gridHeight).hazeSource(gridHazeState)
        )

        PackIconWeightPills(
            pickerState = pickerState,
            hazeState = gridHazeState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = PhoneIconSheetSidePadding, bottom = PhoneIconSheetBarSpace)
                .onSizeChanged { size -> weightPillsHeightPx = size.height }
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = PhoneIconSheetSidePadding, vertical = 14.dp)
                .hidesEditorToolbarWhileFocused()
        ) {
            EmberrSearchTextField(
                value = pickerState.searchText,
                onValueChange = { pickerState.searchText = it },
                placeholder = stringResource(Res.string.note_search_icons),
                hazeState = gridHazeState,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = { focusManager.clearFocus() },
                modifier = Modifier.weight(1f)
            )
            FloatingIconSheetButton(
                icon = painterResource(Res.drawable.emoji_smile),
                label = stringResource(Res.string.note_pick_emoji),
                hazeState = gridHazeState,
                onClick = onEmojiClick
            )
            if (onUploadClick != null) {
                FloatingIconSheetButton(
                    icon = painterResource(Res.drawable.upload2),
                    label = stringResource(Res.string.note_upload_icon),
                    hazeState = gridHazeState,
                    onClick = onUploadClick
                )
            }
        }
    }
}

/** The desktop icon menu's content: the icon panel, and a Remove Icon row when there is an icon; no upload button when onUploadIcon is null. */
@Composable
internal fun DesktopIconOptionsContent(
    noteIcon: String?,
    onIconPicked: (savedIcon: String) -> Unit,
    onUploadIcon: (() -> Unit)?,
    onRemoveIcon: () -> Unit,
    onDismiss: () -> Unit
) {
    val closeAndUpload: (() -> Unit)? = if (onUploadIcon != null) {
        { onDismiss(); onUploadIcon() }
    } else {
        null
    }
    DesktopIconPanel(
        currentIcon = noteIcon,
        onIconPicked = { savedIcon -> onDismiss(); onIconPicked(savedIcon) },
        onUploadClick = closeAndUpload,
        modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
    )
    if (noteIcon != null) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.note_remove_icon),
            icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = {
                onDismiss()
                onRemoveIcon()
            }
        )
    }
}

/** The desktop icon grid with its search field, emoji button and, when uploads are allowed, an upload button. */
@Composable
private fun DesktopIconPanel(
    currentIcon: String?,
    onIconPicked: (savedIcon: String) -> Unit,
    onUploadClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val pickerState = rememberPackIconPickerState(currentIcon)
    val shownIcons = rememberShownPackIcons(pickerState)
    val gridState = rememberLazyGridState()
    val gridHazeState = remember { HazeState() }
    var weightPillsHeightPx by remember { mutableIntStateOf(0) }
    val weightPillsHeight = with(LocalDensity.current) { weightPillsHeightPx.toDp() }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EmberrTextField(
                value = pickerState.searchText,
                onValueChange = { pickerState.searchText = it },
                placeholder = stringResource(Res.string.note_search_icons),
                modifier = Modifier.weight(1f)
            )
            DesktopEmojiSubmenuButton(onEmojiPicked = onIconPicked)
            if (onUploadClick != null) {
                DesktopIconPanelButton(
                    icon = painterResource(Res.drawable.upload2),
                    label = stringResource(Res.string.note_upload_icon),
                    onClick = onUploadClick
                )
            }
        }
        Box(modifier = Modifier.padding(top = 10.dp).size(width = DesktopIconGridWidth, height = DesktopIconGridHeight)) {
            PackIconGrid(
                shownIcons = shownIcons,
                currentIcon = currentIcon,
                gridState = gridState,
                onPackIconPicked = onIconPicked,
                contentPadding = PaddingValues(top = weightPillsHeight + 8.dp, bottom = 4.dp),
                modifier = Modifier.fillMaxSize().hazeSource(gridHazeState)
            )
            PackIconWeightPills(
                pickerState = pickerState,
                hazeState = gridHazeState,
                modifier = Modifier.align(Alignment.TopStart).onSizeChanged { size -> weightPillsHeightPx = size.height }
            )
        }
    }
}

/** The grid of icons, with a "no icons found" line when the search matches nothing. */
@Composable
private fun PackIconGrid(
    shownIcons: List<PackIconShape>?,
    currentIcon: String?,
    gridState: LazyGridState,
    onPackIconPicked: (savedIcon: String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 44.dp),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        if (shownIcons != null && shownIcons.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "no_icons") {
                Text(
                    text = stringResource(Res.string.note_no_icons_found),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth()
                )
            }
        }
        items(items = shownIcons.orEmpty(), key = { icon -> icon.savedText }, contentType = { "pack_icon" }) { icon ->
            PackIconCell(
                icon = icon,
                isSelected = icon.savedText == currentIcon,
                onClick = { onPackIconPicked(icon.savedText) }
            )
        }
    }
}

/** One icon in the grid, with a background when it is the current icon. */
@Composable
private fun PackIconCell(icon: PackIconShape, isSelected: Boolean, onClick: () -> Unit) {
    val vector = remember(icon) { icon.cachedImageVector() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(IconCellShape)
            .background(if (isSelected) SelectedOptionBackground else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Icon(vector, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
    }
}

/** The Outline and Filled pills that switch the grid between icon weights. */
@Composable
private fun PackIconWeightPills(pickerState: PackIconPickerState, hazeState: HazeState, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        PackIconWeightPill(
            label = stringResource(Res.string.note_icon_outline),
            isSelected = pickerState.weight == PackIconWeight.OUTLINE,
            hazeState = hazeState,
            onClick = { pickerState.weight = PackIconWeight.OUTLINE }
        )
        PackIconWeightPill(
            label = stringResource(Res.string.note_icon_filled),
            isSelected = pickerState.weight == PackIconWeight.FILLED,
            hazeState = hazeState,
            onClick = { pickerState.weight = PackIconWeight.FILLED }
        )
    }
}

/** One weight pill, filled with the primary color while selected. */
@Composable
private fun PackIconWeightPill(label: String, isSelected: Boolean, hazeState: HazeState, onClick: () -> Unit) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "PackIconWeightPillBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "PackIconWeightPillContent"
    )
    val borderColor = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
        modifier = Modifier
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .background(backgroundColor)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** A round blurred button floating over the phone icon grid, with a tooltip above it. */
@Composable
private fun FloatingIconSheetButton(icon: Painter, label: String, hazeState: HazeState, onClick: () -> Unit) {
    IconTooltip(text = label, position = IconTooltipPosition.Above) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FloatingIconButtonSize)
                .emberrBorder(CircleShape)
                .customEmberrShadow(CircleShape)
                .clip(CircleShape)
                .emberrBlur(hazeState, EmberrBlur.Regular)
                .clickable(interactionSource = null, indication = null, onClick = onClick)
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
    }
}

/** The desktop emoji button; it opens the emoji picker as a submenu beside it. */
@Composable
private fun DesktopEmojiSubmenuButton(onEmojiPicked: (emoji: String) -> Unit) {
    EmberrDesktopSubmenu(
        opensOnHover = false,
        menuWidthEstimate = DesktopEmojiPickerWidth,
        anchor = { openSubmenu, _ ->
            DesktopIconPanelButton(
                icon = painterResource(Res.drawable.emoji_smile),
                label = stringResource(Res.string.note_pick_emoji),
                onClick = openSubmenu
            )
        }
    ) { isOpen, onDismissRequest ->
        EmberrDesktopMenu(expanded = isOpen, onDismissRequest = onDismissRequest) {
            Box(modifier = Modifier.size(width = DesktopEmojiPickerWidth, height = DesktopEmojiPickerHeight).padding(EmberrDesktopMenuFieldPadding)) {
                CategorizedEmojiPicker(
                    onEmojiSelected = { emoji -> onDismissRequest(); onEmojiPicked(emoji) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** A round icon button beside the desktop search field, with a tooltip. */
@Composable
private fun DesktopIconPanelButton(icon: Painter, label: String, onClick: () -> Unit) {
    IconTooltip(text = label) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}
