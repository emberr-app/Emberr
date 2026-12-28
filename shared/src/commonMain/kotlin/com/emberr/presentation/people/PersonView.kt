// A person's page: their name, photo, details, calendar items and notes.
package com.emberr.presentation.people

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.people.CalendarItemsWithPerson
import com.emberr.domain.people.PersonWithDetails
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.LocalImagePicker
import com.emberr.presentation.calendar.itemeditor.ItemEditorSheetHost
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.home.note.NoteEditorViewModel
import com.emberr.presentation.home.note.LocalNoteTabOpener
import com.emberr.presentation.home.note.NoteScreen
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.sheets.LocalDialogWindowTitleBar
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.emberr.presentation.shared.components.dialogs.fullScreenDialogProperties
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.x
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_untitled
import emberr.shared.generated.resources.people_call
import emberr.shared.generated.resources.people_change_icon
import emberr.shared.generated.resources.people_change_photo
import emberr.shared.generated.resources.people_copied
import emberr.shared.generated.resources.people_could_not_copy
import emberr.shared.generated.resources.people_could_not_open_link
import emberr.shared.generated.resources.people_email
import emberr.shared.generated.resources.people_message
import emberr.shared.generated.resources.people_more
import emberr.shared.generated.resources.people_move_to_trash
import emberr.shared.generated.resources.people_name
import emberr.shared.generated.resources.people_new_event
import emberr.shared.generated.resources.people_notes
import emberr.shared.generated.resources.people_open
import emberr.shared.generated.resources.people_remove_icon
import emberr.shared.generated.resources.people_remove_photo
import emberr.shared.generated.resources.people_write_anything_about
import emberr.shared.generated.resources.people_write_anything_about_them
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.PersonDetailKind
import com.emberr.domain.util.network.openLinkInRunningBrowser
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.LocalDocumentPicker
import com.emberr.presentation.LocalFileOpener
import com.emberr.presentation.LocalNoteOpener
import com.emberr.presentation.LocalPhotoTaker
import com.emberr.presentation.shared.icons.CategorizedEmojiPicker
import com.emberr.presentation.shared.icons.DesktopEmojiPickerHeight
import com.emberr.presentation.shared.icons.DesktopEmojiPickerWidth
import com.emberr.presentation.shared.icons.EmojiPickerSheetContent
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.dialogs.desktopDialogSize
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.ui.theme.PaperTextureBox
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.ghost_smile
import emberr.shared.generated.resources.mail
import emberr.shared.generated.resources.message
import emberr.shared.generated.resources.phone
import emberr.shared.generated.resources.user2

private const val ANDROID_NAME_SIZE_SCALE = 1.3f
private const val DESKTOP_NAME_SIZE_SCALE = 1.5f
private const val GLOW_FADE_START = 0.45f

private val TopBarButtonSize = 44.dp
private val TopButtonsPadding = 16.dp
private val AndroidAvatarSize = 96.dp
private val DesktopAvatarSize = 108.dp
private val AvatarRingWidth = 4.dp
private val AvatarShadowElevation = 16.dp
private val AvatarBadgeSize = 28.dp
private val QuickActionMinWidth = 58.dp
private val QuickActionTileSize = 48.dp
private val QuickActionShape = RoundedCornerShape(12.dp)
private val QuickActionIconSize = 20.dp
private val DesktopDialogShape = RoundedCornerShape(24.dp)
private val DesktopSidePadding = 28.dp
private val DesktopDetailsColumnWidth = 280.dp
private val EditorBlockSidePadding = if (isDesktopPlatform) 36.dp else 16.dp
private val SectionGap = 24.dp

@Composable
fun PersonView(
    personNoteId: String,
    onDismiss: (notesEditor: NoteEditorViewModel) -> Unit,
    focusNameOnOpen: Boolean = false
) {
    val notesEditor: NoteEditorViewModel = koinViewModel(key = personNoteId)
    val personViewModel: PersonViewModel = koinViewModel(key = "person-$personNoteId") { parametersOf(personNoteId) }

    val personWithDetails by personViewModel.person.collectAsState()
    val calendarItemsWithPerson by personViewModel.calendarItems.collectAsState()
    val everyone by personViewModel.everyone.collectAsState()
    val categories by personViewModel.categories.collectAsState()
    val savedName by notesEditor.noteTitle.collectAsState()
    val photoPath by notesEditor.coverImagePath.collectAsState()
    val pickImage = LocalImagePicker.current

    var nameDraft by remember(personNoteId) { mutableStateOf<String?>(null) }
    var showsAllPast by remember(personNoteId) { mutableStateOf(false) }
    var openCalendarItem by remember(personNoteId) { mutableStateOf<CalendarItem?>(null) }
    var hasFocusedNameOnOpen by remember(personNoteId) { mutableStateOf(!focusNameOnOpen) }
    var detailPopup by remember(personNoteId) { mutableStateOf<PersonDetailPopup?>(null) }
    var showsIconPicker by remember(personNoteId) { mutableStateOf(false) }
    var isAddingEvent by remember(personNoteId) { mutableStateOf(false) }
    val noteOpener = LocalNoteOpener.current
    val uriHandler = LocalUriHandler.current
    val clipboardManager = LocalClipboardManager.current

    val commitName: () -> Unit = {
        val draft = nameDraft
        if (draft != null) {
            if (draft.trim() != savedName) notesEditor.updateTitle(draft.trim())
            nameDraft = null
        }
    }
    val dismiss: () -> Unit = {
        commitName()
        onDismiss(notesEditor)
    }
    val moveToTrash: () -> Unit = {
        commitName()
        notesEditor.moveToTrash { onDismiss(notesEditor) }
    }

    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val details = personWithDetails?.details.orEmpty()
    val detailEditing = PersonDetailEditing(
        popup = detailPopup,
        personName = savedName,
        hasBirthday = details.any { it.kind == PersonDetailKind.BIRTHDAY },
        today = today,
        onPopupChange = { detailPopup = it },
        onBack = {
            val shownPopup = detailPopup
            detailPopup = if (shownPopup is PersonDetailPopup.Editing && shownPopup.isFromPicker) {
                PersonDetailPopup.ChoosingKind(shownPopup.anchor)
            } else {
                null
            }
        },
        onSave = personViewModel::saveDetail,
        onRemove = personViewModel::removeDetail
    )
    val copiedMessage = stringResource(Res.string.people_copied)
    val couldNotCopyMessage = stringResource(Res.string.people_could_not_copy)
    val couldNotOpenLinkMessage = stringResource(Res.string.people_could_not_open_link)
    val detailActions = remember(uriHandler, clipboardManager, copiedMessage, couldNotCopyMessage, couldNotOpenLinkMessage) {
        PersonDetailActions(
            openLink = { link -> openPersonLink(link, uriHandler, couldNotOpenLinkMessage) },
            copy = { text ->
                try {
                    clipboardManager.setText(AnnotatedString(text))
                    showNativeToast(copiedMessage)
                } catch (e: Exception) {
                    e.printStackTrace()
                    showNativeToast(couldNotCopyMessage)
                }
            }
        )
    }
    val untitledName = stringResource(Res.string.common_untitled)
    val page = PersonPage(
        personNoteId = personNoteId,
        icon = personWithDetails?.person?.icon,
        photoPath = photoPath,
        shownName = nameDraft ?: savedName,
        savedName = savedName,
        personWithDetails = personWithDetails,
        calendarItems = calendarItemsWithPerson,
        today = today,
        calendarItemRowLook = PersonCalendarItemRowLook(
            namesByPersonNoteId = everyone.associate { person -> person.noteId to person.title.trim().ifEmpty { untitledName } },
            categoryColorsById = categories.filterNot { it.isDeleted }.associate { category -> category.categoryId to category.colorHex.toCategoryColor() },
            shownPersonNoteId = personNoteId
        ),
        showsAllPast = showsAllPast,
        onShowsAllPastChange = { showsAllPast = it },
        onNameChange = { nameDraft = it },
        onCommitName = commitName,
        shouldFocusName = !hasFocusedNameOnOpen,
        onNameFocused = { hasFocusedNameOnOpen = true },
        onOpenCalendarItem = { item -> openCalendarItem = item },
        onMoveToTrash = moveToTrash,
        detailEditing = detailEditing,
        detailActions = detailActions,
        showsIconPicker = showsIconPicker,
        onShowsIconPickerChange = { showsIconPicker = it },
        onIconChange = { icon ->
            notesEditor.updateIcon(icon)
            if (photoPath != null) notesEditor.removeCoverImage()
        },
        onChangePhoto = { pickImage { path -> notesEditor.handleCoverImagePicked(path) } },
        onRemovePhoto = if (photoPath != null) notesEditor::removeCoverImage else null,
        onNewEvent = { isAddingEvent = true },
        onOpenNote = noteOpener?.let { openNote ->
            { noteId ->
                dismiss()
                openNote(noteId)
            }
        }
    )

    val dialogWindowTitleBar = LocalDialogWindowTitleBar.current

    if (isDesktopPlatform) {
        Dialog(onDismissRequest = dismiss, properties = fullScreenDialogProperties()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = dismiss),
                contentAlignment = Alignment.Center
            ) {
                dialogWindowTitleBar?.invoke()
                PaperTextureBox(
                    modifier = Modifier
                        .desktopDialogSize()
                        .safeDrawingPadding()
                        .clip(DesktopDialogShape)
                        .background(personPageColor())
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                ) {
                    DesktopPersonLayout(page = page, notesEditor = notesEditor, onBack = dismiss)
                }
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = true,
            onDismiss = dismiss,
            contentHorizontalPadding = 0.dp,
            scrollsContent = false
        ) { closeAnd ->
            val hazeState = remember { HazeState() }
            Box(modifier = Modifier.fillMaxWidth()) {
                PersonNotes(page = page, notesEditor = notesEditor, hazeState = hazeState) {
                    AndroidPersonHeader(page = page)
                }
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(TopButtonsPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonMoreButton(page = page, hazeState = hazeState)
                    PersonTopBarButton(icon = Res.drawable.x, description = stringResource(Res.string.common_close), hazeState = hazeState, onClick = { closeAnd {} })
                }
            }
        }
    }

    PersonDetailSheet(editing = detailEditing)
    AndroidPersonIconSheet(page = page)

    ItemEditorSheetHost(
        targetItemId = openCalendarItem?.id,
        targetOccurrenceDate = openCalendarItem?.takeIf { it.recurrenceRule != null }?.dateString,
        onDismissTarget = {
            openCalendarItem = null
            isAddingEvent = false
        },
        newEventPersonNoteId = personNoteId.takeIf { isAddingEvent }
    )
}

private fun openPersonLink(link: String, uriHandler: UriHandler, failureMessage: String) {
    if (openLinkInRunningBrowser(link)) return
    try {
        uriHandler.openUri(link)
    } catch (e: Exception) {
        e.printStackTrace()
        showNativeToast(failureMessage)
    }
}

private class PersonPage(
    val personNoteId: String,
    val icon: String?,
    val photoPath: String?,
    val shownName: String,
    val savedName: String,
    val personWithDetails: PersonWithDetails?,
    val calendarItems: CalendarItemsWithPerson?,
    val today: LocalDate,
    val calendarItemRowLook: PersonCalendarItemRowLook,
    val showsAllPast: Boolean,
    val onShowsAllPastChange: (Boolean) -> Unit,
    val onNameChange: (String) -> Unit,
    val onCommitName: () -> Unit,
    val shouldFocusName: Boolean,
    val onNameFocused: () -> Unit,
    val onOpenCalendarItem: (CalendarItem) -> Unit,
    val onMoveToTrash: () -> Unit,
    val detailEditing: PersonDetailEditing,
    val detailActions: PersonDetailActions,
    val showsIconPicker: Boolean,
    val onShowsIconPickerChange: (Boolean) -> Unit,
    val onIconChange: (String?) -> Unit,
    val onChangePhoto: () -> Unit,
    val onRemovePhoto: (() -> Unit)?,
    val onNewEvent: () -> Unit,
    val onOpenNote: ((String) -> Unit)?
) {
    val firstName: String? get() = personFirstNameOrNull(savedName)
    val details: List<PersonDetailBlock> get() = personWithDetails?.details.orEmpty()
}

/** Shows the person's page as a note; its links never open tabs, because a tab would open behind this page. */
@Composable
private fun PersonNotes(
    page: PersonPage,
    notesEditor: NoteEditorViewModel,
    hazeState: HazeState? = null,
    header: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(background = personPageColor())) {
        CompositionLocalProvider(LocalNoteTabOpener provides null) {
            NoteScreen(
                noteId = page.personNoteId,
                onNavigateBack = {},
                onPickImage = LocalImagePicker.current,
                onTakePhoto = LocalPhotoTaker.current,
                onPickDocument = LocalDocumentPicker.current,
                onOpenFile = LocalFileOpener.current,
                onNavigateToEditor = page.onOpenNote ?: {},
                customHeader = { header() },
                emptyNotePlaceholder = page.firstName?.let { firstName -> stringResource(Res.string.people_write_anything_about, firstName) }
                    ?: stringResource(Res.string.people_write_anything_about_them),
                extraBlockSidePadding = SectionTitleInset,
                externalHazeState = hazeState,
                viewModel = notesEditor
            )
        }
    }
}

@Composable
private fun AndroidPersonHeader(page: PersonPage) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().personGlow(page.personNoteId)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(TopButtonsPadding + TopBarButtonSize))
                PersonHeroAvatar(page = page, size = AndroidAvatarSize)
                Spacer(modifier = Modifier.height(14.dp))
                PersonNameField(page = page, isCentered = true, sizeScale = ANDROID_NAME_SIZE_SCALE)
                PersonMetaLine(page = page, modifier = Modifier.padding(horizontal = 24.dp, vertical = 3.dp))
                PersonQuickActions(page = page, modifier = Modifier.padding(top = 20.dp))
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = EditorBlockSidePadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(SectionGap)
        ) {
            PersonDetailsSection(details = page.details, today = page.today, editing = page.detailEditing, actions = page.detailActions)
            PersonCalendarItemSections(page = page)
            PersonSectionHeader(title = stringResource(Res.string.people_notes))
        }
    }
}

@Composable
private fun DesktopPersonLayout(page: PersonPage, notesEditor: NoteEditorViewModel, onBack: () -> Unit) {
    val hazeState = remember { HazeState() }
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.matchParentSize().hazeSource(hazeState).personGlow(page.personNoteId))
            Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp + TopBarButtonSize)) {
                Row(
                    modifier = Modifier.padding(horizontal = DesktopSidePadding - 20.dp).padding(bottom = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PersonHeroAvatar(page = page, size = DesktopAvatarSize)
                    Column(modifier = Modifier.weight(1f)) {
                        PersonNameField(page = page, isCentered = false, sizeScale = DESKTOP_NAME_SIZE_SCALE)
                        PersonMetaLine(page = page, modifier = Modifier.padding(top = 4.dp))
                    }
                    PersonQuickActions(page = page, modifier = Modifier)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PersonTopBarButton(icon = Res.drawable.chevron_left, description = stringResource(Res.string.common_back), hazeState = hazeState, onClick = onBack)
                PersonMoreButton(page = page, hazeState = hazeState)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(
                modifier = Modifier
                    .padding(start = DesktopSidePadding)
                    .width(DesktopDetailsColumnWidth)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 6.dp, bottom = DesktopSidePadding)
            ) {
                PersonDetailsSection(details = page.details, today = page.today, editing = page.detailEditing, actions = page.detailActions)
            }
            Box(modifier = Modifier.weight(1f)) {
                PersonNotes(page = page, notesEditor = notesEditor) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorBlockSidePadding).padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(SectionGap)
                    ) {
                        PersonCalendarItemSections(page = page)
                        PersonSectionHeader(title = stringResource(Res.string.people_notes))
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonCalendarItemSections(page: PersonPage) {
    PersonUpcomingSection(
        upcoming = page.calendarItems?.upcoming.orEmpty(),
        firstName = page.firstName,
        look = page.calendarItemRowLook,
        onOpenCalendarItem = page.onOpenCalendarItem
    )
    PersonPastSection(
        past = page.calendarItems?.past.orEmpty(),
        showsAll = page.showsAllPast,
        onShowsAllChange = page.onShowsAllPastChange,
        look = page.calendarItemRowLook,
        onOpenCalendarItem = page.onOpenCalendarItem
    )
}

/** The large avatar at the top of a person's page, with the desktop emoji menu that changes it. */
@Composable
private fun PersonHeroAvatar(page: PersonPage, size: Dp) {
    val glow = personGlowColors(page.personNoteId)
    Box {
        Box(
            modifier = Modifier
                .shadow(AvatarShadowElevation, CircleShape, ambientColor = glow.avatarShadow, spotColor = glow.avatarShadow)
                .background(personPageColor(), CircleShape)
                .padding(AvatarRingWidth)
                .clip(CircleShape)
                .clickable { page.onShowsIconPickerChange(true) }
        ) {
            PersonAvatar(personNoteId = page.personNoteId, name = page.savedName, icon = page.icon, photoPath = page.photoPath, size = size)
        }
        val hasIcon = !page.icon.isNullOrBlank()
        val badgeLabel = stringResource(if (hasIcon) Res.string.people_remove_icon else Res.string.people_change_icon)
        Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 6.dp)) {
            IconTooltip(text = badgeLabel) {
                Box(
                    modifier = Modifier
                        .size(AvatarBadgeSize)
                        .clip(CircleShape)
                        .background(personCardColor())
                        .emberrBorder(CircleShape)
                        .clickable { if (hasIcon) page.onIconChange(null) else page.onShowsIconPickerChange(true) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(if (hasIcon) Res.drawable.x else Res.drawable.ghost_smile),
                        contentDescription = badgeLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        if (isDesktopPlatform) {
            EmberrDesktopMenu(expanded = page.showsIconPicker, onDismissRequest = { page.onShowsIconPickerChange(false) }) {
                Box(modifier = Modifier.size(width = DesktopEmojiPickerWidth, height = DesktopEmojiPickerHeight).padding(EmberrDesktopMenuFieldPadding)) {
                    CategorizedEmojiPicker(
                        onEmojiSelected = { emoji ->
                            page.onIconChange(emoji)
                            page.onShowsIconPickerChange(false)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun AndroidPersonIconSheet(page: PersonPage) {
    if (isDesktopPlatform) return
    EmberrBottomSheet(
        expanded = page.showsIconPicker,
        onDismiss = { page.onShowsIconPickerChange(false) },
        title = stringResource(Res.string.people_change_icon),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
        EmojiPickerSheetContent(onEmojiSelected = { emoji -> closeAnd { page.onIconChange(emoji) } })
    }
}

@Composable
private fun PersonQuickActions(page: PersonPage, modifier: Modifier) {
    val firstPhone = page.details.firstOrNull { it.kind == PersonDetailKind.PHONE }?.value
    val firstEmail = page.details.firstOrNull { it.kind == PersonDetailKind.EMAIL }?.value
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        if (firstPhone != null && !isDesktopPlatform) {
            QuickActionButton(
                label = stringResource(Res.string.people_call),
                icon = Res.drawable.phone,
                onClick = { page.detailActions.openLink(phoneCallLink(firstPhone)) }
            )
            QuickActionButton(
                label = stringResource(Res.string.people_message),
                icon = Res.drawable.message,
                onClick = { page.detailActions.openLink(phoneMessageLink(firstPhone)) }
            )
        }
        if (firstEmail != null) {
            QuickActionButton(
                label = stringResource(Res.string.people_email),
                icon = Res.drawable.mail,
                onClick = { page.detailActions.openLink(emailLink(firstEmail)) }
            )
        }
        QuickActionButton(
            label = stringResource(Res.string.people_new_event),
            icon = Res.drawable.calendar_add,
            onClick = page.onNewEvent
        )
    }
}

@Composable
private fun QuickActionButton(label: String, icon: DrawableResource, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(min = QuickActionMinWidth)
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(QuickActionTileSize)
                .clip(QuickActionShape)
                .background(personCardColor()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(QuickActionIconSize)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PersonNameField(page: PersonPage, isCentered: Boolean, sizeScale: Float) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var isNameFocused by remember { mutableStateOf(false) }
    val titleStyle = MaterialTheme.typography.titleLarge
    val nameStyle: TextStyle = titleStyle.copy(
        fontSize = titleStyle.fontSize * sizeScale,
        lineHeight = titleStyle.lineHeight * sizeScale,
        fontWeight = FontWeight.Bold,
        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
    )
    LaunchedEffect(page.shouldFocusName) {
        if (!page.shouldFocusName) return@LaunchedEffect
        waitOneFrame()
        runCatching { focusRequester.requestFocus() }
        page.onNameFocused()
    }
    val submitName = {
        page.onCommitName()
        focusManager.clearFocus()
    }
    val fieldModifier = Modifier
        .fillMaxWidth()
        .focusRequester(focusRequester)
        .onFocusChanged { focusState ->
            isNameFocused = focusState.isFocused
            if (!focusState.isFocused) page.onCommitName()
        }
        .hidesEditorToolbarWhileFocused()
    if (isCentered) {
        val placeholderColor = mutedTextColor()
        val shownNameStyle = nameStyle.copy(color = MaterialTheme.colorScheme.onSurface)
        val showsScrollingName = !isNameFocused && page.shownName.isNotEmpty()
        BasicTextField(
            value = page.shownName,
            onValueChange = page.onNameChange,
            singleLine = true,
            textStyle = shownNameStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submitName() }),
            modifier = fieldModifier.padding(horizontal = 24.dp),
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (page.shownName.isEmpty()) Text(text = stringResource(Res.string.people_name), style = nameStyle, color = placeholderColor)
                    Box(modifier = Modifier.alpha(if (showsScrollingName) 0f else 1f)) { innerTextField() }
                    if (showsScrollingName) {
                        Text(
                            text = page.shownName,
                            style = shownNameStyle,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }
                }
            }
        )
    } else {
        EmberrTextField(
            value = page.shownName,
            onValueChange = page.onNameChange,
            placeholder = stringResource(Res.string.people_name),
            textStyle = nameStyle,
            hasBackground = false,
            onSubmit = submitName,
            modifier = fieldModifier
        )
    }
}

@Composable
private fun PersonMetaLine(page: PersonPage, modifier: Modifier) {
    Text(
        text = personMetaLine(page.calendarItems?.upcoming?.firstOrNull(), page.calendarItems?.past?.firstOrNull(), page.today),
        style = MaterialTheme.typography.labelSmall,
        color = secondaryTextColor(),
        modifier = modifier
    )
}

@Composable
private fun PersonTopBarButton(icon: DrawableResource, description: String, hazeState: HazeState, onClick: () -> Unit) {
    TopBarIconButton(
        icon = painterResource(icon),
        contentDescription = description,
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        size = TopBarButtonSize,
        tooltip = description,
        onClick = onClick
    )
}

@Composable
private fun PersonMoreButton(page: PersonPage, hazeState: HazeState) {
    var showsMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(
        modifier = if (isDesktopPlatform) {
            Modifier
        } else {
            Modifier
                .mobileMenuArea(menuAnchor)
                .mobileMenuTrigger(menuAnchor)
                .opensMobileMenuOnHold(menuAnchor) { showsMenu = true }
        }
    ) {
        PersonTopBarButton(icon = Res.drawable.ellipsis, description = stringResource(Res.string.people_more), hazeState = hazeState, onClick = { showsMenu = true })
        PersonActionsMenu(
            anchor = menuAnchor,
            expanded = showsMenu,
            onDismiss = { showsMenu = false },
            onOpen = null,
            onChangeIcon = { page.onShowsIconPickerChange(true) },
            onChangePhoto = page.onChangePhoto,
            onRemovePhoto = page.onRemovePhoto,
            onMoveToTrash = page.onMoveToTrash
        )
    }
}

@Composable
internal fun PersonActionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)?,
    onMoveToTrash: () -> Unit,
    onChangeIcon: (() -> Unit)? = null,
    onChangePhoto: (() -> Unit)? = null,
    onRemovePhoto: (() -> Unit)? = null
) {
    val trashColor = MaterialTheme.colorScheme.error
    val openLabel = stringResource(Res.string.people_open)
    val changeIconLabel = stringResource(Res.string.people_change_icon)
    val changePhotoLabel = stringResource(Res.string.people_change_photo)
    val removePhotoLabel = stringResource(Res.string.people_remove_photo)
    val moveToTrashLabel = stringResource(Res.string.people_move_to_trash)
    val options = buildList {
        if (onOpen != null) add(PersonMenuOption(openLabel, Res.drawable.square_arrow_out_up_right, color = null, onClick = onOpen))
        if (onChangeIcon != null) add(PersonMenuOption(changeIconLabel, Res.drawable.ghost_smile, color = null, onClick = onChangeIcon))
        if (onChangePhoto != null) add(PersonMenuOption(changePhotoLabel, Res.drawable.image, color = null, onClick = onChangePhoto))
        if (onRemovePhoto != null) add(PersonMenuOption(removePhotoLabel, Res.drawable.user2, color = null, onClick = onRemovePhoto))
        add(PersonMenuOption(moveToTrashLabel, Res.drawable.trash, color = trashColor, onClick = onMoveToTrash))
    }
    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismiss) {
            options.forEach { option ->
                EmberrDesktopMenuOption(
                    label = option.label,
                    icon = { EmberrMenuIcon(icon = option.icon, tint = option.color ?: MaterialTheme.colorScheme.onSurface) },
                    labelColor = option.color,
                    onClick = {
                        onDismiss()
                        option.onClick()
                    }
                )
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
            options.forEach { option ->
                if (option.color != null) {
                    EmberrMobileMenuDivider()
                }
                EmberrMobileMenuOption(
                    label = option.label,
                    icon = { EmberrMenuIcon(icon = option.icon, tint = option.color ?: MaterialTheme.colorScheme.onSurface) },
                    labelColor = option.color,
                    onClick = {
                        onDismiss()
                        option.onClick()
                    }
                )
            }
        }
    }
}

private class PersonMenuOption(
    val label: String,
    val icon: DrawableResource,
    val color: Color?,
    val onClick: () -> Unit
)

@Composable
private fun Modifier.personGlow(personNoteId: String): Modifier {
    val colors = personGlowColors(personNoteId)
    val pageColor = personPageColor()
    return drawBehind {
        val longestSide = maxOf(size.width, size.height)
        drawRect(Brush.verticalGradient(listOf(colors.wash, pageColor)))
        drawRect(
            Brush.radialGradient(
                colors = listOf(colors.topLeftSpot, colors.topLeftSpot.copy(alpha = 0f)),
                center = Offset(size.width * 0.18f, size.height * 0.12f),
                radius = longestSide * 0.6f
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(colors.topRightSpot, colors.topRightSpot.copy(alpha = 0f)),
                center = Offset(size.width * 0.86f, size.height * 0.18f),
                radius = longestSide * 0.5f
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(colors.lowerSpot, colors.lowerSpot.copy(alpha = 0f)),
                center = Offset(size.width * 0.5f, size.height * 0.7f),
                radius = longestSide * 0.65f
            )
        )
        drawRect(
            Brush.verticalGradient(
                0f to pageColor.copy(alpha = 0f),
                GLOW_FADE_START to pageColor.copy(alpha = 0f),
                1f to pageColor
            )
        )
    }
}

private suspend fun waitOneFrame() {
    withFrameNanos { }
}
