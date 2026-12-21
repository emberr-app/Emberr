// The What's New preview that switches a database from Table to List, Calendar and Timeline, then zooms the Timeline out.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewHeader
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewMenuButton
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseInlineIconSize
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.databaseInlineIconTint
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.iconResource
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_MONTH
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_YEAR
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.database_calendar_by_date_property
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.property_type_date
import emberr.shared.generated.resources.property_type_name
import emberr.shared.generated.resources.whatsnew_preview_database_flights
import emberr.shared.generated.resources.whatsnew_preview_database_hotel
import emberr.shared.generated.resources.whatsnew_preview_database_plan
import emberr.shared.generated.resources.whatsnew_preview_database_title
import emberr.shared.generated.resources.whatsnew_preview_move_notes_packing
import emberr.shared.generated.resources.whatsnew_preview_move_notes_paris
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal const val DATABASE_PREVIEW_ZOOM_TARGET = "zoom"
private const val VIEW_FADE_OUT_MILLIS = 150
private const val VIEW_FADE_IN_MILLIS = 200
private const val LINE_ALPHA = 0.12f
private val ShownViewTypes = listOf(DatabaseViewType.TABLE, DatabaseViewType.LIST, DatabaseViewType.CALENDAR, DatabaseViewType.TIMELINE)
private val OpenedViewTypes = listOf(DatabaseViewType.LIST, DatabaseViewType.CALENDAR, DatabaseViewType.TIMELINE)
private val SceneTopPadding = 28.dp
private val SceneSidePadding = if (isDesktopPlatform) 40.dp else 20.dp
private val TitleBottomPadding = 12.dp
private val TabGap = if (isDesktopPlatform) 4.dp else 2.dp
private val TabShape = RoundedCornerShape(8.dp)
private val TabHorizontalPadding = if (isDesktopPlatform) 12.dp else 6.dp
private val TabVerticalPadding = 6.dp
private val TabIconGap = if (isDesktopPlatform) 6.dp else 4.dp
private val TabsBottomPadding = 14.dp
private val RowHeight = 40.dp
private val TableNameColumnWidth = if (isDesktopPlatform) 320.dp else 190.dp
private val ListIconGap = 8.dp
private val DateViewHeaderBottomGap = 8.dp
internal val DatabasePreviewHeaderButtonGap = 6.dp
private val PointerRestX = 260.dp
private val PointerRestY = 420.dp

/** One row of the sample database: its title, first day and how many days it lasts. */
internal class DatabasePreviewRow(val title: String, val firstDay: Int, val dayCount: Int) {
    val date: LocalDate get() = LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, firstDay)

    /** Every day the row covers, from its first day on. */
    val days: ClosedRange<LocalDate> get() = date..date.plus(dayCount - 1, DateTimeUnit.DAY)

    /** The row as the database views' own row type, so the real row chip can draw it. */
    val asDatabaseRow: DatabaseRow get() = DatabaseRow(noteId = title, title = title, createdAt = 0L, cellsByColumn = emptyMap())
}

/** Loops the view steps: open List, Calendar and Timeline in turn, then zoom the Timeline out to a quarter. */
@Composable
internal fun DatabaseViewsUpdatePreview() {
    val rows = listOf(
        DatabasePreviewRow(stringResource(Res.string.whatsnew_preview_database_flights), firstDay = 2, dayCount = 2),
        DatabasePreviewRow(stringResource(Res.string.whatsnew_preview_database_hotel), firstDay = 5, dayCount = 4),
        DatabasePreviewRow(stringResource(Res.string.whatsnew_preview_database_plan), firstDay = 11, dayCount = 6),
        DatabasePreviewRow(stringResource(Res.string.whatsnew_preview_move_notes_paris), firstDay = 17, dayCount = 3),
        DatabasePreviewRow(stringResource(Res.string.whatsnew_preview_move_notes_packing), firstDay = 23, dayCount = 1)
    )
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var activeView by remember { mutableStateOf(DatabaseViewType.TABLE) }
    var isZoomedOut by remember { mutableStateOf(false) }

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                activeView = DatabaseViewType.TABLE
                isZoomedOut = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                delay(UpdatePreviewStepPause)
                isPointerShown = true
                OpenedViewTypes.forEach { viewType ->
                    pointer.moveTo(targets.pointIn(viewType.name))
                    delay(UpdatePreviewShortPause)
                    activeView = viewType
                    delay(UpdatePreviewLongPause)
                }
                pointer.moveTo(targets.pointIn(DATABASE_PREVIEW_ZOOM_TARGET))
                delay(UpdatePreviewShortPause)
                isZoomedOut = true
                delay(UpdatePreviewStepPause)
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            Column(
                modifier = Modifier
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .padding(top = SceneTopPadding, start = SceneSidePadding, end = SceneSidePadding)
            ) {
                Text(
                    text = stringResource(Res.string.whatsnew_preview_database_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = TitleBottomPadding)
                )
                ViewTabs(activeView = activeView, targets = targets)
                AnimatedContent(
                    targetState = activeView,
                    transitionSpec = {
                        fadeIn(tween(VIEW_FADE_IN_MILLIS, delayMillis = VIEW_FADE_OUT_MILLIS)) togetherWith fadeOut(tween(VIEW_FADE_OUT_MILLIS))
                    }
                ) { shownView ->
                    when (shownView) {
                        DatabaseViewType.LIST -> ListView(rows)
                        DatabaseViewType.CALENDAR -> DatabasePreviewCalendarView(rows)
                        DatabaseViewType.TIMELINE -> DatabasePreviewTimelineView(rows = rows, isZoomedOut = isZoomedOut, targets = targets)
                        else -> TableView(rows)
                    }
                }
            }
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The view tabs above the database, the active one on a soft background. */
@Composable
private fun ViewTabs(activeView: DatabaseViewType, targets: UpdatePreviewTargets) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(TabGap),
        modifier = Modifier
            .wrapContentWidth(align = Alignment.Start, unbounded = true)
            .padding(bottom = TabsBottomPadding)
    ) {
        ShownViewTypes.forEach { viewType ->
            val isActive = viewType == activeView
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = targets.targetModifier(viewType.name)
                    .clip(TabShape)
                    .background(if (isActive) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .padding(horizontal = TabHorizontalPadding, vertical = TabVerticalPadding)
            ) {
                Icon(
                    painter = painterResource(viewType.iconResource()),
                    contentDescription = null,
                    tint = databaseInlineIconTint(mobileTint = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(DatabaseInlineIconSize)
                )
                Spacer(modifier = Modifier.width(TabIconGap))
                Text(
                    text = viewType.displayName(),
                    style = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
            }
        }
    }
}

/** The faint line drawn between database rows. */
@Composable
private fun RowLine() {
    HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = LINE_ALPHA))
}

/** The row's first day as short text, such as "Jan 5", in the current language. */
private fun DatabasePreviewRow.dateText(): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY)

/** The Table view: Name and Date columns with a line under every row. */
@Composable
private fun TableView(rows: List<DatabasePreviewRow>) {
    Column {
        TableRow(name = stringResource(Res.string.property_type_name), date = stringResource(Res.string.property_type_date), isHeader = true)
        rows.forEach { row -> TableRow(name = row.title, date = row.dateText(), isHeader = false) }
    }
}

/** One table row, or the header row in faded small text. */
@Composable
private fun TableRow(name: String, date: String, isHeader: Boolean) {
    val textStyle = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyLarge
    val textColor = if (isHeader) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onBackground
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(RowHeight)) {
            Text(text = name, style = textStyle, color = textColor, maxLines = 1, modifier = Modifier.width(TableNameColumnWidth))
            Text(text = date, style = textStyle, color = textColor, maxLines = 1)
        }
        RowLine()
    }
}

/** The List view: each row's page icon and title with its date at the end. */
@Composable
private fun ListView(rows: List<DatabasePreviewRow>) {
    Column {
        rows.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(RowHeight)) {
                Icon(
                    painter = painterResource(Res.drawable.file_text),
                    contentDescription = null,
                    tint = databaseInlineIconTint(mobileTint = MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(DatabaseInlineIconSize)
                )
                Spacer(modifier = Modifier.width(ListIconGap))
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(text = row.dateText(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
            RowLine()
        }
    }
}

/** The real date view header with the given title and arrow names, its buttons doing nothing. */
@Composable
internal fun DatabasePreviewDateHeader(title: String, previousDescription: String, nextDescription: String, endButtons: @Composable () -> Unit) {
    DatabaseDateViewHeader(
        title = title,
        previousDescription = previousDescription,
        nextDescription = nextDescription,
        inSelectionMode = false,
        onPrevious = {},
        onNext = {},
        onToday = {},
        modifier = Modifier.padding(bottom = DateViewHeaderBottomGap),
        endButtons = endButtons
    )
}

/** The desktop header's "By Date" button, naming the date property that places the rows. */
@Composable
internal fun DatabasePreviewDatePropertyButton() {
    Spacer(modifier = Modifier.width(DatabasePreviewHeaderButtonGap))
    DatabaseDateViewMenuButton(
        text = stringResource(Res.string.database_calendar_by_date_property, stringResource(Res.string.property_type_date)),
        enabled = true,
        onClick = {},
        isMenuOpen = false,
        leadingIcon = Res.drawable.calendar_day
    )
}


/** Draws a database view's thin grid line along the bottom edge, rounded to whole pixels, as the real Calendar and Timeline do. */
internal fun Modifier.databasePreviewGridBottomLine(color: Color): Modifier = drawBehind {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    drawLine(color, Offset(0f, size.height - lineWidth / 2), Offset(size.width, size.height - lineWidth / 2), lineWidth)
}
