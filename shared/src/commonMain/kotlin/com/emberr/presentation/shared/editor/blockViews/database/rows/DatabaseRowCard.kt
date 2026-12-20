// A database row shown as a card, with its preview image, icon, title, shown values and optional row menu from its three dots, a right-click or a phone long press, as Gallery and Board show it.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.shownCardPreview
import com.emberr.domain.database.visibleColumns
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCardPreview
import com.emberr.domain.model.DatabaseCardSize
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.cover.CoverDragHint
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowValue
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

internal val DatabaseCardShape = RoundedCornerShape(10.dp)
private val CardContentHorizontalPadding = 12.dp
private val CardContentVerticalPadding = 10.dp
private val CardContentGap = 6.dp

/** The width, cover height and most title lines of a card at one card size. */
internal data class DatabaseCardDimensions(val width: Dp, val coverHeight: Dp, val titleMaxLines: Int)

/** Returns the card width, cover height and most title lines for this card size. */
internal fun DatabaseCardSize.dimensions(): DatabaseCardDimensions = when (this) {
    DatabaseCardSize.SMALL -> DatabaseCardDimensions(width = 130.dp, coverHeight = 72.dp, titleMaxLines = 1)
    DatabaseCardSize.MEDIUM -> DatabaseCardDimensions(width = 210.dp, coverHeight = 120.dp, titleMaxLines = 2)
    DatabaseCardSize.LARGE -> DatabaseCardDimensions(width = 320.dp, coverHeight = 190.dp, titleMaxLines = 2)
}

/** Shows a row as a card with its picture, title and values; with [rowMenuEditor] it has a row menu, and with [rowSelection] a click selects it while selecting. */
@Composable
internal fun DatabaseRowCard(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    dimensions: DatabaseCardDimensions,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    gestureModifier: Modifier = Modifier,
    rowMenuEditor: DatabaseBlockEditor? = null,
    shownRowIds: List<String> = emptyList(),
    rowSelection: DatabaseRowSelection? = null,
    rowMenuState: DatabaseRowMenuState = rememberDatabaseRowMenuState()
) {
    val shownPreview = view.shownCardPreview()
    val shownImagePath = when (shownPreview) {
        DatabaseCardPreview.FIRST_IMAGE -> row.firstImagePath
        DatabaseCardPreview.COVER_IMAGE -> row.coverImagePath
        DatabaseCardPreview.NONE -> null
    }
    val repositionState = remember(row.noteId, shownImagePath) { CardImageRepositionState() }
    val allowsImageReposition = !inSelectionMode && !block.isLocked
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val cardHazeState = remember { HazeState() }
    var pressPlace by remember { mutableStateOf(IntOffset.Zero) }
    var opensMenuAtPointer by remember { mutableStateOf(false) }
    val isRowSelecting = rowSelection != null && rowSelection.isSelecting
    val canOpenRowMenu = rowMenuEditor != null && !inSelectionMode && !isRowSelecting && !repositionState.isRepositioning
    val isSelected = rowSelection != null && rowSelection.isSelected(row.noteId)
    val onCardClick: () -> Unit = {
        if (rowSelection != null && rowSelection.isSelecting) rowSelection.toggle(row.noteId) else onOpen()
    }
    val menuPlaceInCard: IntOffset? = when {
        !isDesktopPlatform -> IntOffset.Zero
        opensMenuAtPointer -> pressPlace
        else -> null
    }

    Box(
        modifier = modifier
            .phoneRowMenuArea(rowMenuState)
            .clip(DatabaseCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .hoverable(hoverSource)
            .reportsPressPlace { place -> pressPlace = place }
            .opensMenuOnRightClick(isEnabled = canOpenRowMenu) {
                opensMenuAtPointer = true
                rowMenuState.showsMenu = true
            }
            .clickable(enabled = !inSelectionMode, onClick = onCardClick)
            .then(if (repositionState.isRepositioning) Modifier else gestureModifier)
            .selectedRowHighlight(isSelected, DatabaseCardShape)
    ) {
        DatabaseRowCardContent(
            block = block,
            view = view,
            row = row,
            dimensions = dimensions,
            inSelectionMode = inSelectionMode,
            showsImageBand = shownPreview != DatabaseCardPreview.NONE,
            shownImagePath = shownImagePath,
            repositionState = repositionState,
            allowsImageReposition = allowsImageReposition,
            onOpen = onCardClick,
            modifier = Modifier.hazeSource(state = cardHazeState)
        )
        if (repositionState.isRepositioning && shownImagePath != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(dimensions.coverHeight)
            ) {
                CoverDragHint()
            }
            DatabaseCardRepositionButtons(
                noteId = row.noteId,
                imagePath = shownImagePath,
                repositionState = repositionState,
                hazeState = cardHazeState,
                modifier = Modifier.align(Alignment.TopEnd).padding(CardCornerButtonInset)
            )
        }
        if (isRowSelecting) {
            EmberrCheckbox(
                checked = isSelected,
                onCheckedChange = null,
                uncheckedBorderColor = if (shownImagePath != null) Color.White else MaterialTheme.colorScheme.outline,
                modifier = Modifier.align(Alignment.TopStart).padding(CardCornerButtonInset)
            )
        }
        if (rowMenuEditor != null && !inSelectionMode) {
            DatabaseCardRowMenu(
                block = block,
                row = row,
                editor = rowMenuEditor,
                menuState = rowMenuState,
                shownRowIds = shownRowIds,
                rowSelection = rowSelection,
                canReposition = shownImagePath != null && allowsImageReposition && repositionState.canReposition,
                isButtonShown = !repositionState.isRepositioning && (isHovered || !isDesktopPlatform),
                menuPlaceInCard = menuPlaceInCard,
                hazeState = cardHazeState,
                onOpen = onOpen,
                onReposition = { repositionState.start() },
                onOpenFromButton = {
                    opensMenuAtPointer = false
                    rowMenuState.showsMenu = true
                }
            )
        }
    }
}

/** Shows the card's three-dot button and the row menu, which opens at [menuPlaceInCard] when given and under the dots otherwise. */
@Composable
private fun BoxScope.DatabaseCardRowMenu(
    block: DatabaseBlock,
    row: DatabaseRow,
    editor: DatabaseBlockEditor,
    menuState: DatabaseRowMenuState,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection?,
    canReposition: Boolean,
    isButtonShown: Boolean,
    menuPlaceInCard: IntOffset?,
    hazeState: HazeState,
    onOpen: () -> Unit,
    onReposition: () -> Unit,
    onOpenFromButton: () -> Unit
) {
    val rowMenu: @Composable () -> Unit = {
        DatabaseRowMenu(
            block = block,
            row = row,
            editor = editor,
            menuState = menuState,
            shownRowIds = shownRowIds,
            onOpen = onOpen,
            onSelect = if (rowSelection != null) ({ rowSelection.select(row.noteId) }) else null,
            canReposition = canReposition,
            onReposition = onReposition
        )
    }
    DatabaseCardMenuButton(
        menuState = menuState,
        isButtonShown = isButtonShown,
        hostsRowMenu = menuPlaceInCard == null,
        hazeState = hazeState,
        onOpenMenu = onOpenFromButton,
        rowMenu = rowMenu,
        modifier = Modifier.align(Alignment.TopEnd).padding(CardCornerButtonInset)
    )
    if (menuPlaceInCard != null) DatabaseRowMenuAtPlace(place = menuPlaceInCard, menu = rowMenu)
}

/** Shows the card's picture band, then its icon, title and the values of its shown columns. */
@Composable
private fun DatabaseRowCardContent(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    dimensions: DatabaseCardDimensions,
    inSelectionMode: Boolean,
    showsImageBand: Boolean,
    shownImagePath: String?,
    repositionState: CardImageRepositionState,
    allowsImageReposition: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (showsImageBand) {
            DatabaseCardImage(
                noteId = row.noteId,
                imagePath = shownImagePath,
                height = dimensions.coverHeight,
                repositionState = repositionState,
                allowsReposition = allowsImageReposition
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardContentHorizontalPadding, vertical = CardContentVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(CardContentGap)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (view.showsIcon) {
                    DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.width(CardContentGap))
                }
                Text(
                    text = shownNoteTitle(row.title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                    maxLines = dimensions.titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
            block.visibleColumns().forEach { column ->
                DatabaseRowValue(block = block, row = row, column = column, inSelectionMode = inSelectionMode, onOpen = onOpen)
            }
        }
    }
}
