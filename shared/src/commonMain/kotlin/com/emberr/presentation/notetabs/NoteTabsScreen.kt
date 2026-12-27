// The phone's open notes screen: every open note as a card, to go to it or close it.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.MobileStartTitleExtraPadding
import com.emberr.presentation.shared.components.layout.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.EmptyStateTextColor
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.note_more_options
import emberr.shared.generated.resources.note_tabs_close_all
import emberr.shared.generated.resources.note_tabs_empty
import emberr.shared.generated.resources.note_tabs_title
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val CardMinWidth = 150.dp
private val CardSpacing = 12.dp
private val ScreenSidePadding = 16.dp

/** Shows the open notes of the space on screen, the last used first. */
@Composable
fun NoteTabsScreen(
    viewModel: NoteTabsViewModel,
    zoom: NoteTabZoom,
    pictures: NoteTabPictures,
    bottomContentPadding: Dp,
    onOpenNote: (noteId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabNotes by viewModel.tabNotes.collectAsState()
    val noteTitles by viewModel.noteTitlesInEverySpace.collectAsState()

    val closedNoteIds = remember { mutableSetOf<String>() }
    // Drops the pictures of closed tabs when the screen closes, so their cards keep them while fading out
    DisposableEffect(pictures) {
        onDispose { closedNoteIds.forEach { noteId -> pictures.forgetPictureOf(noteId) } }
    }

    val isDark = LocalAppIsDark.current
    val hazeState = remember { HazeState() }
    val gridState = rememberLazyGridState()
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) 1f else 0f
        }
    }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (tabNotes.isEmpty()) {
            Text(
                text = stringResource(Res.string.note_tabs_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = EmptyStateTextColor,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = ScreenSidePadding)
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = CardMinWidth),
            contentPadding = PaddingValues(
                start = ScreenSidePadding,
                end = ScreenSidePadding,
                top = headerHeight,
                bottom = bottomContentPadding + CardSpacing
            ),
            horizontalArrangement = Arrangement.spacedBy(CardSpacing),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
            modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)
        ) {
            itemsIndexed(tabNotes, key = { _, note -> note.noteId }) { position, note ->
                val picture = pictures.pictureOf(note, isDark)
                NoteTabCard(
                    note = note,
                    picture = picture,
                    isLastUsed = position == 0,
                    currentNoteTitleOf = { noteId -> noteTitles[noteId] },
                    onOpen = {
                        zoom.zoomedNoteId = note.noteId
                        zoom.cardPicture = picture
                        onOpenNote(note.noteId)
                    },
                    onClose = {
                        closedNoteIds += note.noteId
                        viewModel.close(note.noteId)
                    },
                    modifier = Modifier.animateItem(),
                    pageModifier = Modifier.noteTabZoomPage(zoom, note.noteId)
                )
            }
        }

        EmberrTopHeaderBar(
            modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { size -> headerHeightPx = size.height },
            title = stringResource(Res.string.note_tabs_title),
            titlePlacement = TopHeaderTitlePlacement.Start,
            titleStyle = MaterialTheme.typography.titleLarge,
            titleColor = MaterialTheme.colorScheme.onBackground,
            titlePadding = PaddingValues(top = 10.dp, bottom = 8.dp),
            titleModifier = Modifier.padding(start = MobileStartTitleExtraPadding),
            showBackButton = false,
            reserveBackButtonSpace = false,
            hazeState = hazeState,
            contentPadding = topHeaderBarPadding(top = 8.dp, bottom = 12.dp),
            topEdgeFadeAlpha = topEdgeFadeAlpha,
            actions = {
                if (tabNotes.isNotEmpty()) {
                    NoteTabsMenuButton(
                        hazeState = hazeState,
                        onCloseAll = {
                            closedNoteIds += tabNotes.map { note -> note.noteId }
                            viewModel.closeAll()
                        }
                    )
                }
            }
        )
    }
}

/** Shows the options button of the open notes screen, with its Close all menu. */
@Composable
private fun NoteTabsMenuButton(hazeState: HazeState, onCloseAll: () -> Unit) {
    val menuAnchor = rememberMobileMenuAnchor()
    var isMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .mobileMenuArea(menuAnchor)
            .mobileMenuTrigger(menuAnchor)
            .opensMobileMenuOnHold(menuAnchor) { isMenuOpen = true }
    ) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.ellipsis),
            contentDescription = stringResource(Res.string.note_more_options),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            onClick = { isMenuOpen = true }
        )
        EmberrMobileMenu(
            anchor = menuAnchor,
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false }
        ) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.note_tabs_close_all),
                icon = { EmberrMenuIcon(Res.drawable.x) },
                onClick = {
                    isMenuOpen = false
                    onCloseAll()
                }
            )
        }
    }
}
