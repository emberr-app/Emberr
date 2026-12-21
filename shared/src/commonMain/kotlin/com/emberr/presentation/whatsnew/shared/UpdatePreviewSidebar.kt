// The desktop sidebar and open note the What's New previews draw, sized like the real desktop window.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonItem
import com.emberr.presentation.shared.components.layout.EmberrSidebarSearchBar
import com.emberr.presentation.shared.components.visuals.AnimatedFolderIcon
import com.emberr.presentation.shared.components.visuals.flippedHorizontally
import com.emberr.ui.theme.SELECTED_ROW_TINT_ALPHA
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.app_shell_search_anything
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.desktop_collapse_sidebar
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.home_calendar
import emberr.shared.generated.resources.home_settings
import emberr.shared.generated.resources.inbox
import emberr.shared.generated.resources.inbox_title
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.whatsnew_preview_callout_box_flight
import emberr.shared.generated.resources.whatsnew_preview_callout_box_passport
import emberr.shared.generated.resources.whatsnew_preview_callout_box_tickets
import emberr.shared.generated.resources.whatsnew_preview_move_notes_packing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SIDEBAR_HOVER_ALPHA = 0.055f
private const val NOTE_ICON_ALPHA = 0.55f
private const val FOLDER_ICON_ALPHA = 0.6f
private const val NOTE_TITLE_ALPHA = 0.82f
private const val STRONG_ROW_ALPHA = 0.92f
private const val SECTION_HEADER_ALPHA = 0.6f
internal val UpdatePreviewSidebarWidth = 300.dp
private val SidebarSidePadding = 5.dp
private val TopRowSidePadding = 8.dp
private val TopRowTopPadding = 16.dp
private val SearchBarTopPadding = 14.dp
private val SidebarBaseStart = 8.dp
private val SidebarRowEndPadding = 8.dp
private val TreeIndentStep = 24.dp
private val RowMinHeight = 40.dp
private val RowVerticalPadding = 2.dp
private val RowInnerPadding = 4.dp
private val RowIconLeadingGap = 8.dp
private val RowIconSlot = 26.dp
private val RowIconSize = 24.dp
private val RowLabelGap = 10.dp
private val RowShape = RoundedCornerShape(12.dp)
private val SectionHeaderStart = SidebarBaseStart + RowInnerPadding + RowIconLeadingGap
private val SectionHeaderTopPadding = 26.dp
private val SectionHeaderBottomPadding = 4.dp
private val SectionChevronSize = 22.dp
private val SidebarToggleIconPadding = 12.dp
private val NotePaneTopPadding = 56.dp
private val NotePaneSidePadding = 56.dp
private val NoteTitleBottomSpace = 14.dp

/** The sidebar's surface down the left of the window, holding its top buttons, search bar and rows. */
@Composable
internal fun UpdatePreviewSidebar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = SidebarSidePadding),
        content = content
    )
}

/** The sidebar's top row: the sidebar button, then Inbox, Calendar and More grouped at the end. */
@Composable
internal fun UpdatePreviewSidebarTopRow() {
    val sidebarIcon = painterResource(Res.drawable.sidebar)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = TopRowSidePadding, end = TopRowSidePadding, top = TopRowTopPadding)
    ) {
        Icon(
            painter = remember(sidebarIcon) { sidebarIcon.flippedHorizontally() },
            contentDescription = stringResource(Res.string.desktop_collapse_sidebar),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(SidebarToggleIconPadding)
        )
        Spacer(modifier = Modifier.weight(1f))
        TopBarIconButtonGroup(
            bgColor = MaterialTheme.colorScheme.background,
            tint = MaterialTheme.colorScheme.primary,
            items = listOf(
                TopBarIconButtonItem(
                    icon = painterResource(Res.drawable.inbox),
                    contentDescription = stringResource(Res.string.inbox_title),
                    onClick = {}
                ),
                TopBarIconButtonItem(
                    icon = painterResource(Res.drawable.calendar),
                    contentDescription = stringResource(Res.string.home_calendar),
                    onClick = {}
                ),
                TopBarIconButtonItem(
                    icon = painterResource(Res.drawable.ellipsis),
                    contentDescription = stringResource(Res.string.home_settings),
                    onClick = {}
                )
            )
        )
    }
}

/** The sidebar's empty search bar under its top row. */
@Composable
internal fun UpdatePreviewSidebarSearchBar() {
    EmberrSidebarSearchBar(
        query = "",
        onQueryChange = {},
        placeholder = stringResource(Res.string.app_shell_search_anything),
        modifier = Modifier.padding(start = TopRowSidePadding, end = TopRowSidePadding, top = SearchBarTopPadding)
    )
}

/** A faded sidebar section title with its arrow, like the Notes heading. */
@Composable
internal fun UpdatePreviewSidebarSectionHeader(title: String) {
    val headerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SECTION_HEADER_ALPHA)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = SectionHeaderStart, top = SectionHeaderTopPadding, bottom = SectionHeaderBottomPadding)
    ) {
        Text(text = title, style = MaterialTheme.typography.labelSmall, color = headerColor)
        Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = null, tint = headerColor, modifier = Modifier.size(SectionChevronSize))
    }
}

/** One sidebar folder row with the folder icon that opens while the folder is expanded. */
@Composable
internal fun UpdatePreviewSidebarFolderRow(title: String, isExpanded: Boolean) {
    SidebarRow(
        level = 0,
        background = Color.Transparent,
        title = title,
        titleColor = MaterialTheme.colorScheme.onSurface.copy(alpha = STRONG_ROW_ALPHA),
        isActive = false
    ) {
        AnimatedFolderIcon(
            isExpanded = isExpanded,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = FOLDER_ICON_ALPHA),
            modifier = Modifier.size(RowIconSize - 1.dp)
        )
    }
}

/** One sidebar note row, tinted while its note is open or while its menu is open. */
@Composable
internal fun UpdatePreviewSidebarNoteRow(
    title: String,
    modifier: Modifier = Modifier,
    level: Int = 0,
    isActive: Boolean = false,
    isHovered: Boolean = false
) {
    val background = when {
        isActive -> MaterialTheme.colorScheme.onSurface.copy(alpha = SELECTED_ROW_TINT_ALPHA)
        isHovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = SIDEBAR_HOVER_ALPHA)
        else -> Color.Transparent
    }
    val iconAlpha = if (isActive || isHovered) STRONG_ROW_ALPHA else NOTE_ICON_ALPHA
    SidebarRow(
        level = level,
        background = background,
        title = title,
        titleColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isActive) 1f else NOTE_TITLE_ALPHA),
        isActive = isActive,
        modifier = modifier
    ) {
        Icon(
            painter = painterResource(Res.drawable.file_text),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = iconAlpha),
            modifier = Modifier.size(RowIconSize)
        )
    }
}

/** The shape every sidebar row shares: indent, rounded tint, icon slot and title, medium weight while its note is open. */
@Composable
private fun SidebarRow(
    level: Int,
    background: Color,
    title: String,
    titleColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SidebarBaseStart + TreeIndentStep * level, end = SidebarRowEndPadding, top = RowVerticalPadding, bottom = RowVerticalPadding)
            .clip(RowShape)
            .background(background)
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowInnerPadding)
    ) {
        Spacer(modifier = Modifier.width(RowIconLeadingGap))
        Box(modifier = Modifier.width(RowIconSlot), contentAlignment = Alignment.Center) { icon() }
        Spacer(modifier = Modifier.width(RowLabelGap))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp),
            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The open Packing list note on the right of the desktop window. */
@Composable
internal fun UpdatePreviewOpenNotePane(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = NotePaneTopPadding, start = NotePaneSidePadding, end = NotePaneSidePadding)
    ) {
        Text(
            text = stringResource(Res.string.whatsnew_preview_move_notes_packing),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = NoteTitleBottomSpace)
        )
        Text(
            text = stringResource(Res.string.whatsnew_preview_callout_box_flight),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_callout_box_passport), isChecked = true)
        UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_callout_box_tickets), isChecked = false)
    }
}
