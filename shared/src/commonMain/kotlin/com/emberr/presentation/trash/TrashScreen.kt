// The Trash screen: trashed notes as cards with restore and delete-for-good menus.
package com.emberr.presentation.trash

import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.home.NoteCard
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.layout.titleUnlessShownInTab
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.milliseconds
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.trash_delete_permanently
import emberr.shared.generated.resources.trash_empty_trash
import emberr.shared.generated.resources.trash_empty_trash_question
import emberr.shared.generated.resources.trash_empty_trash_subtitle
import emberr.shared.generated.resources.trash_empty_trash_tooltip
import emberr.shared.generated.resources.trash_is_empty
import emberr.shared.generated.resources.trash_restore_note
import emberr.shared.generated.resources.trash_title
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.undo_circle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val HORIZONTAL_PADDING = 16.dp

/** Shows the Trash: every trashed note as a card, with restore, delete for good and Empty Trash. */
@Composable
fun TrashScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: TrashViewModel = koinViewModel()
) {
    val trashedNotes by viewModel.trashedNotes.collectAsState()
    val parentTitlesByNoteId by viewModel.parentTitlesByNoteId.collectAsState()
    val noteTitlesInEverySpace by viewModel.noteTitlesInEverySpace.collectAsState()
    var noteToManage by remember { mutableStateOf<NoteMetadataEntity?>(null) }
    var isManageMenuOpen by remember { mutableStateOf(false) }
    val manageMenuAnchor = rememberMobileMenuAnchor()
    val longPressMillis = LocalViewConfiguration.current.longPressTimeoutMillis
    val openManageMenu = { note: NoteMetadataEntity ->
        noteToManage = note
        isManageMenuOpen = true
    }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

    val backgroundColor = if (isDesktopPlatform) Color.Transparent else MaterialTheme.colorScheme.background
    val hazeState = remember { HazeState() }

    val gridState = rememberLazyGridState()
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) 1f else 0f
        }
    }

    Box(modifier = Modifier.fillMaxSize().mobileMenuArea(manageMenuAnchor)) {
        if (trashedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .background(backgroundColor)
                    .padding(top = topBarHeightDp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.trash_is_empty),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 150.dp),
                contentPadding = PaddingValues(
                    top = topBarHeightDp + 8.dp,
                    bottom = 80.dp,
                    start = HORIZONTAL_PADDING,
                    end = HORIZONTAL_PADDING
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .background(backgroundColor)
            ) {
                items(trashedNotes, key = { it.noteId }) { note ->
                    if (isDesktopPlatform) {
                        DesktopTrashNoteCard(
                            note = note,
                            parentTitle = parentTitlesByNoteId[note.noteId],
                            currentNoteTitleOf = { noteId -> noteTitlesInEverySpace[noteId] },
                            onRestore = { viewModel.restoreNote(note.noteId) },
                            onPermanentlyDelete = { viewModel.permanentlyDelete(note.noteId, note.filePath) }
                        )
                    } else {
                        NoteCard(
                            note = note,
                            isSelected = false,
                            onClick = { openManageMenu(note) },
                            onLongClick = { openManageMenu(note) },
                            parentTitle = parentTitlesByNoteId[note.noteId],
                            currentNoteTitleOf = { noteId -> noteTitlesInEverySpace[noteId] },
                            modifier = Modifier
                                .mobileMenuTrigger(manageMenuAnchor)
                                .opensMobileMenuOnHold(manageMenuAnchor, holdMillis = longPressMillis) { openManageMenu(note) }
                        )
                    }
                }
            }

            EmberrVerticalScrollbar(
                gridState = gridState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = topBarHeightDp + 8.dp, bottom = 24.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(10f)
                .onGloballyPositioned { coordinates -> topBarHeightPx = coordinates.size.height.toFloat() }
        ) {
            EmberrTopHeaderBar(
                title = titleUnlessShownInTab(stringResource(Res.string.trash_title)),
                hazeState = hazeState,
                contentPadding = topHeaderBarPadding(top = PageHeaderTopPadding, bottom = 16.dp),
                showBackButton = pageHasBackButton(),
                topEdgeFadeAlpha = topEdgeFadeAlpha,
                backTooltip = stringResource(Res.string.common_back),
                onBackClick = onNavigateBack,
                actions = {
                    if (trashedNotes.isNotEmpty()) {
                        TopBarIconButton(
                            icon = painterResource(Res.drawable.trash),
                            contentDescription = stringResource(Res.string.trash_empty_trash),
                            bgColor = Color.Transparent,
                            tint = MaterialTheme.colorScheme.error,
                            hazeState = hazeState,
                            hazeStyle = EmberrBlur.Regular,
                            tooltip = stringResource(Res.string.trash_empty_trash_tooltip),
                            onClick = { showEmptyTrashConfirm = true }
                        )
                    }
                }
            )
        }

        if (!isDesktopPlatform) {
            TrashNoteMobileMenu(
                anchor = manageMenuAnchor,
                expanded = isManageMenuOpen,
                onDismiss = { isManageMenuOpen = false },
                onRestore = { noteToManage?.let { note -> viewModel.restoreNote(note.noteId) } },
                onPermanentlyDelete = { noteToManage?.let { note -> viewModel.permanentlyDelete(note.noteId, note.filePath) } }
            )
        }

        EmptyTrashBottomSheet(
            expanded = showEmptyTrashConfirm,
            onDismiss = { showEmptyTrashConfirm = false },
            onConfirmEmpty = {
                showEmptyTrashConfirm = false
                viewModel.emptyTrash()
            }
        )
    }
}

/** Shows a trashed note's card on desktop, with a click or right-click menu to restore or delete it for good. */
@Composable
private fun DesktopTrashNoteCard(
    note: NoteMetadataEntity,
    parentTitle: String?,
    currentNoteTitleOf: (noteId: String) -> String?,
    onRestore: () -> Unit,
    onPermanentlyDelete: () -> Unit
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }

    Box(
        modifier = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                var pressEvent = awaitPointerEvent()
                while (pressEvent.type != PointerEventType.Press) pressEvent = awaitPointerEvent()
                val press = pressEvent.changes.first()
                val isRightClick = pressEvent.buttons.isSecondaryPressed
                val isClickFinished = isRightClick || waitForUpOrCancellation() != null
                if (isClickFinished) {
                    menuOffset = DpOffset(press.position.x.toDp(), press.position.y.toDp())
                    isMenuOpen = true
                }
            }
        }
    ) {
        NoteCard(
            note = note,
            isSelected = false,
            onClick = {},
            onLongClick = {},
            handlesGestures = false,
            parentTitle = parentTitle,
            currentNoteTitleOf = currentNoteTitleOf
        )

        Box(modifier = Modifier.offset(x = menuOffset.x, y = menuOffset.y)) {
            EmberrDesktopMenu(
                expanded = isMenuOpen,
                onDismissRequest = { isMenuOpen = false }
            ) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.trash_restore_note),
                    icon = { EmberrMenuIcon(Res.drawable.undo_circle, MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        isMenuOpen = false
                        onRestore()
                    }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.trash_delete_permanently),
                    icon = { EmberrMenuIcon(Res.drawable.trash, MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        isMenuOpen = false
                        onPermanentlyDelete()
                    }
                )
            }
        }
    }
}

/** Shows the phone menu to restore a trashed note or delete it for good. */
@Composable
private fun TrashNoteMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onPermanentlyDelete: () -> Unit
) {
    fun closeMenuAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    EmberrMobileMenu(
        anchor = anchor,
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.trash_restore_note),
            icon = { EmberrMenuIcon(Res.drawable.undo_circle, MaterialTheme.colorScheme.onSurface) },
            onClick = { closeMenuAnd(onRestore) }
        )
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(
            label = stringResource(Res.string.trash_delete_permanently),
            icon = { EmberrMenuIcon(Res.drawable.trash, MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeMenuAnd(onPermanentlyDelete) }
        )
    }
}

/** Shows the sheet that asks before emptying the trash. */
@Composable
fun EmptyTrashBottomSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onConfirmEmpty: () -> Unit
) {
    val scope = rememberCoroutineScope()

    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.trash_empty_trash_question),
        subtitle = stringResource(Res.string.trash_empty_trash_subtitle)
    ) { closeAnd ->

        Column(modifier = Modifier.fillMaxWidth()) {
            BottomSheetActionItem(Res.drawable.trash, stringResource(Res.string.trash_empty_trash), isDestructive = true) {
                closeAnd {
                    scope.launch { delay(250.milliseconds); onConfirmEmpty() }
                }
            }

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_cancel),
                onClick = { closeAnd(onDismiss) },
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
            )
        }
    }
}

/** Shows one tappable icon-and-label row in a bottom sheet, red when it destroys data. */
@Composable
private fun BottomSheetActionItem(icon: DrawableResource, text: String, isDestructive: Boolean = false, onClick: () -> Unit) {
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onClick() }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = textColor)
    }
}
