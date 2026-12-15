// The home screen widget itself: draws one chosen note's title and its scrollable content.
package com.emberr.presentation.widget.note

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import com.emberr.presentation.widget.WidgetColorTheme
import com.emberr.presentation.widget.WidgetTopFade
import com.emberr.presentation.widget.widgetCornerRadius
import com.emberr.presentation.widget.widgetTopPadding
import com.emberr.presentation.widget.footerSpaceItem
import com.emberr.presentation.widget.headerSpaceItem
import com.emberr.R
import androidx.glance.layout.size
import androidx.glance.ImageProvider
import androidx.glance.Image
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.currentState
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.emberr.MainActivity
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.WidgetNoteSource
import com.emberr.presentation.widget.highlightedTextBackgroundColor
import com.emberr.presentation.widget.primaryTextColor
import com.emberr.presentation.widget.secondaryTextColor
import com.emberr.presentation.widget.separatorColor
import com.emberr.presentation.widget.surfaceColor
import com.emberr.presentation.widget.widgetNoteIdExtra
import com.emberr.presentation.widget.writeDeletedFlag
import com.emberr.presentation.widget.WidgetDeletedState
import com.emberr.presentation.widget.previewNoteId
import com.emberr.presentation.widget.previewNoteContent
import com.emberr.presentation.widget.RedrawIfStateChangedAtStart
import com.emberr.presentation.widget.readWidgetState
import com.emberr.presentation.widget.widgetText
import com.emberr.presentation.widget.uncheckedBoxColor
import com.emberr.presentation.widget.uncheckedBoxDescription
import com.emberr.domain.model.TaskPriority

private const val maximumIndentationLevels = 4
private const val indentationStepInDp = 12
private val recordLabelWidth = 92.dp
private val noteSidePadding = 22.dp
private val markerColumnWidth = 24.dp
private val noteTitleLineHeight = 20.dp
private val noteListTopSpace = widgetTopPadding + noteTitleLineHeight + 4.dp
private val checklistBoxSize = 17.dp
private val highlightHorizontalPadding = 2.dp
private const val safeRowWidthFraction = 0.94f

class NoteWidget : GlanceAppWidget(), KoinComponent {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stateAtStart = readWidgetState(context, id)
        val noteIdAtStart = readSelectedNoteId(context, id)?.takeIf { it.isNotBlank() }
        if (noteIdAtStart != null && loadAndCacheContent(context, id, noteIdAtStart) == null) {
            val noteSource = runCatching { get<WidgetNoteSource>() }.getOrNull()
            if (noteSource?.isNoteDeleted(noteIdAtStart) == true) writeDeletedFlag(context, id, noteDeletedKey)
        }

        val appWidgetId = resolveAppWidgetId(context, id)
        val reportedWidgetWidth = readWidgetWidth(context, appWidgetId)
        val stateChangedAtStart = readWidgetState(context, id) != stateAtStart

        provideContent {
            RedrawIfStateChangedAtStart(context, id, stateChangedAtStart)
            WidgetColorTheme {
                val savedState = currentState<Preferences>()
                val storedNoteId = savedState[selectedNoteIdKey]?.takeIf { it.isNotBlank() }
                val rawCachedContent = savedState[cachedContentKey]
                val content = remember(rawCachedContent) { decodeCachedContent(rawCachedContent) }

                WidgetBody(
                    context = context,
                    chosenNoteId = storedNoteId,
                    content = if (storedNoteId == null) null else content,
                    isNoteDeleted = savedState[noteDeletedKey] == true,
                    appWidgetId = appWidgetId,
                    reportedWidgetWidth = reportedWidgetWidth
                )
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetColorTheme(followsSettingChanges = false) {
                WidgetBody(
                    context = context,
                    chosenNoteId = previewNoteId,
                    content = previewNoteContent(),
                    isNoteDeleted = false,
                    appWidgetId = INVALID_APPWIDGET_ID
                )
            }
        }
    }

    private suspend fun loadAndCacheContent(
        context: Context,
        id: GlanceId,
        noteId: String
    ): WidgetNoteContent? {
        val contentReader = try {
            get<WidgetContentReader>()
        } catch (cause: Exception) {
            WidgetLog.e("Notes are not reachable yet", cause)
            return null
        }

        val freshContent = contentReader.readNoteContentOnce(noteId) ?: return null

        if (freshContent != readCachedContent(context, id)) {
            writeCachedContent(context, id, freshContent)
        }
        return freshContent
    }

    private fun resolveAppWidgetId(context: Context, id: GlanceId): Int =
        try {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        } catch (cause: Exception) {
            WidgetLog.e("Could not resolve the widget id", cause)
            INVALID_APPWIDGET_ID
        }
}

private fun readWidgetWidth(context: Context, appWidgetId: Int): Dp? {
    if (appWidgetId == INVALID_APPWIDGET_ID) return null

    return try {
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
        val isLandscape =
            context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val widthKey = if (isLandscape) {
            AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
        } else {
            AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
        }

        options.getInt(widthKey, 0).takeIf { widthInDp -> widthInDp > 0 }?.dp
    } catch (cause: Exception) {
        WidgetLog.e("Could not read the widget width", cause)
        null
    }
}

private fun openPickerIntent(context: Context, appWidgetId: Int): Intent =
    Intent(context, NoteWidgetPickerActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

private fun openNoteIntent(context: Context, noteId: String): Intent =
    Intent(context, MainActivity::class.java)
        .setData("emberr://note/$noteId".toUri())
        .putExtra(widgetNoteIdExtra, noteId)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

@Composable
internal fun WidgetBody(
    context: Context,
    chosenNoteId: String?,
    content: WidgetNoteContent?,
    isNoteDeleted: Boolean,
    appWidgetId: Int,
    reportedWidgetWidth: Dp? = null
) {
    NoteSurface {
        when {
            chosenNoteId == null -> CenteredMessage(
                message = widgetText(R.string.widget_tap_to_choose_a_note),
                tapAction = actionStartActivity(openPickerIntent(context, appWidgetId))
            )

            isNoteDeleted -> DeletedNoteContent(
                title = content?.title,
                chooseAnotherNoteAction = actionStartActivity(openPickerIntent(context, appWidgetId))
            )

            content == null -> CenteredMessage(
                message = widgetText(R.string.widget_note_no_longer_available),
                tapAction = actionStartActivity(openPickerIntent(context, appWidgetId))
            )

            else -> NoteContent(
                content = content,
                openNoteAction = actionStartActivity(openNoteIntent(context, chosenNoteId)),
                reportedWidgetWidth = reportedWidgetWidth
            )
        }
    }
}

@Composable
private fun DeletedNoteContent(title: String?, chooseAnotherNoteAction: Action) {
    WidgetDeletedState(
        headerText = title ?: widgetText(R.string.widget_untitled),
        headerStyle = TextStyle(
            color = secondaryTextColor,
            fontSize = 14.sp,
            textDecoration = TextDecoration.LineThrough
        ),
        message = widgetText(R.string.widget_note_deleted_choose_another),
        messageFontSize = 15.sp,
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(top = widgetTopPadding, end = noteSidePadding)
            .clickable(chooseAnotherNoteAction)
    )
}

@Composable
private fun NoteSurface(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(surfaceColor)
            .cornerRadius(widgetCornerRadius)
            .padding(start = noteSidePadding)
    ) {
        content()
    }
}

@Composable
private fun CenteredMessage(message: String, tapAction: Action? = null) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(end = noteSidePadding).thenClickable(tapAction),
        verticalAlignment = Alignment.Vertical.CenterVertically,
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        Text(
            text = message,
            style = TextStyle(color = secondaryTextColor, fontSize = 15.sp)
        )
    }
}

@Composable
private fun NoteContent(
    content: WidgetNoteContent,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?
) {
    Box(modifier = GlanceModifier.fillMaxSize()) {
        if (content.elements.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(top = noteListTopSpace, end = noteSidePadding)
                    .thenClickable(openNoteAction)
            ) {
                Text(
                    text = widgetText(R.string.widget_note_is_empty),
                    style = TextStyle(color = secondaryTextColor, fontSize = 15.sp)
                )
            }
        } else {
            NoteElementList(
                content = content,
                openNoteAction = openNoteAction,
                reportedWidgetWidth = reportedWidgetWidth
            )
        }

        WidgetTopFade(height = noteListTopSpace)

        Text(
            text = content.title,
            maxLines = 1,
            style = TextStyle(color = secondaryTextColor, fontSize = 14.sp),
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = widgetTopPadding, end = noteSidePadding)
                .thenClickable(openNoteAction)
        )
    }
}

@Composable
private fun NoteElementList(
    content: WidgetNoteContent,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?
) {
    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        headerSpaceItem(height = noteListTopSpace)
        items(
            items = content.elements,
            itemId = { element -> element.key.hashCode().toLong() }
        ) { element ->
            Box(modifier = GlanceModifier.fillMaxWidth().padding(end = noteSidePadding)) {
                ContentElement(
                    element = element,
                    openNoteAction = openNoteAction,
                    reportedWidgetWidth = reportedWidgetWidth
                )
            }
        }
        footerSpaceItem()
    }
}

@Composable
private fun ContentElement(
    element: WidgetElement,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?
) {
    when (element) {
        is WidgetElement.DividerLine -> if (element.isDotted) {
            DottedDivider(openNoteAction = openNoteAction)
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .thenClickable(openNoteAction)
            ) {
                Spacer(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(separatorColor)
                )
            }
        }

        is WidgetElement.TextLine -> {
            val marker = element.marker
            if (marker == null) {
                TextLineContent(
                    line = element,
                    openNoteAction = openNoteAction,
                    reportedWidgetWidth = reportedWidgetWidth
                )
            } else {
                MarkedTextLine(
                    line = element,
                    marker = marker,
                    openNoteAction = openNoteAction,
                    reportedWidgetWidth = reportedWidgetWidth
                )
            }
        }

        is WidgetElement.Record -> RecordElement(record = element, openNoteAction = openNoteAction)
    }
}

@Composable
private fun TextLineContent(
    line: WidgetElement.TextLine,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?,
    spaceTakenByMarker: Dp = 0.dp
) {
    when {
        line.isHighlighted -> HighlightedTextLine(line = line, openNoteAction = openNoteAction)

        line.highlightedRanges.isNotEmpty() -> PartlyHighlightedTextLine(
            line = line,
            openNoteAction = openNoteAction,
            reportedWidgetWidth = reportedWidgetWidth,
            spaceTakenByMarker = spaceTakenByMarker
        )

        else -> Text(
            text = line.text,
            style = resolveTextStyle(line),
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(start = startPaddingFor(line.indentationLevel), top = 4.dp, bottom = 4.dp)
                .thenClickable(openNoteAction)
        )
    }
}

/** Draws a text line with its bullet or to-do box in a column to the left. */
@Composable
private fun MarkedTextLine(
    line: WidgetElement.TextLine,
    marker: WidgetLineMarker,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?
) {
    val indentation = startPaddingFor(line.indentationLevel)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(start = indentation)
            .thenClickable(openNoteAction),
        verticalAlignment = Alignment.Vertical.Top
    ) {
        Box(
            modifier = GlanceModifier.width(markerColumnWidth).padding(top = markerTopPaddingFor(marker)),
            contentAlignment = Alignment.TopStart
        ) {
            LineMarker(marker = marker, checkboxPriority = line.checkboxPriority)
        }

        Box(modifier = GlanceModifier.defaultWeight()) {
            TextLineContent(
                line = line.copy(indentationLevel = 0),
                openNoteAction = openNoteAction,
                reportedWidgetWidth = reportedWidgetWidth,
                spaceTakenByMarker = indentation + markerColumnWidth
            )
        }
    }
}

/** Draws a line's bullet or to-do box; an unchecked box takes the to-do's priority color. */
@Composable
private fun LineMarker(marker: WidgetLineMarker, checkboxPriority: TaskPriority) {
    when (marker) {
        WidgetLineMarker.BULLET -> Text(
            text = "•",
            style = TextStyle(color = primaryTextColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        )

        WidgetLineMarker.UNCHECKED_BOX -> Image(
            provider = ImageProvider(R.drawable.ic_widget_checkbox_empty),
            contentDescription = uncheckedBoxDescription(checkboxPriority),
            colorFilter = ColorFilter.tint(uncheckedBoxColor(checkboxPriority, colorWithoutPriority = primaryTextColor)),
            modifier = GlanceModifier.size(checklistBoxSize)
        )

        WidgetLineMarker.CHECKED_BOX -> Image(
            provider = ImageProvider(R.drawable.ic_widget_checkbox_filled),
            contentDescription = widgetText(R.string.widget_done),
            colorFilter = ColorFilter.tint(primaryTextColor),
            modifier = GlanceModifier.size(checklistBoxSize)
        )
    }
}

private fun markerTopPaddingFor(marker: WidgetLineMarker) = when (marker) {
    WidgetLineMarker.BULLET -> 4.dp
    WidgetLineMarker.UNCHECKED_BOX, WidgetLineMarker.CHECKED_BOX -> 6.dp
}

@Composable
private fun DottedDivider(openNoteAction: Action?) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .thenClickable(openNoteAction),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "•  •  •",
            style = TextStyle(color = secondaryTextColor, fontSize = 12.sp)
        )
    }
}

@Composable
private fun HighlightedTextLine(line: WidgetElement.TextLine, openNoteAction: Action?) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(start = startPaddingFor(line.indentationLevel), top = 4.dp, bottom = 4.dp)
            .thenClickable(openNoteAction),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = GlanceModifier
                .background(highlightedTextBackgroundColor(line.highlightColorName))
                .cornerRadius(4.dp)
                .padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(text = line.text, style = resolveTextStyle(line))
        }
    }
}

@Composable
private fun PartlyHighlightedTextLine(
    line: WidgetElement.TextLine,
    openNoteAction: Action?,
    reportedWidgetWidth: Dp?,
    spaceTakenByMarker: Dp
) {
    val context = LocalContext.current
    val pixelsPerDp = context.resources.displayMetrics.density
    val sharedTextStyle = resolveTextStyle(line)
    val indentation = startPaddingFor(line.indentationLevel)
    val widgetWidth = reportedWidgetWidth ?: LocalSize.current.width
    val availableWidth = widgetWidth - noteSidePadding * 2 - indentation - spaceTakenByMarker

    val wrappedRows = wrapRunsIntoRows(
        runs = splitIntoHighlightRuns(line),
        availableWidthInPixels = availableWidth.value * pixelsPerDp * safeRowWidthFraction,
        highlightPaddingInPixels = highlightHorizontalPadding.value * 2 * pixelsPerDp,
        maximumRows = maximumWrappedRows,
        measureTextWidth = buildTextWidthMeasurer(context, line.style)
    )

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(start = indentation, top = 4.dp, bottom = 4.dp)
            .thenClickable(openNoteAction)
    ) {
        wrappedRows.chunked(maximumChildrenPerGlanceContainer).forEach { rowGroup ->
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                rowGroup.forEach { runsInRow ->
                    HighlightedRunsRow(runsInRow = runsInRow, textStyle = sharedTextStyle)
                }
            }
        }
    }
}

@Composable
private fun HighlightedRunsRow(runsInRow: List<TextRun>, textStyle: TextStyle) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        runsInRow.forEach { run ->
            if (run.isHighlighted) {
                Box(
                    modifier = GlanceModifier
                        .background(highlightedTextBackgroundColor(run.highlightColorName))
                        .cornerRadius(4.dp)
                        .padding(horizontal = highlightHorizontalPadding, vertical = 1.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(text = run.text, maxLines = 1, style = textStyle)
                }
            } else {
                Text(text = run.text, maxLines = 1, style = textStyle)
            }
        }
    }
}

@Composable
private fun RecordElement(record: WidgetElement.Record, openNoteAction: Action?) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(start = startPaddingFor(record.indentationLevel), top = 7.dp, bottom = 7.dp)
            .thenClickable(openNoteAction)
    ) {
        Spacer(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(separatorColor)
        )

        record.fields.forEachIndexed { fieldIndex, field ->
            Row(modifier = GlanceModifier.fillMaxWidth().padding(top = if (fieldIndex == 0) 7.dp else 4.dp)) {
                Text(
                    text = field.label,
                    maxLines = 1,
                    style = TextStyle(color = secondaryTextColor, fontSize = 13.sp),
                    modifier = GlanceModifier.width(recordLabelWidth)
                )
                Text(
                    text = field.value,
                    maxLines = 3,
                    style = TextStyle(color = primaryTextColor, fontSize = 15.sp),
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }
    }
}

private fun GlanceModifier.thenClickable(action: Action?): GlanceModifier =
    if (action == null) this else this.clickable(action)

private fun startPaddingFor(indentationLevel: Int) =
    (minOf(indentationLevel, maximumIndentationLevels) * indentationStepInDp).dp

@Composable
private fun resolveTextStyle(line: WidgetElement.TextLine): TextStyle {
    val appearance = appearanceFor(line.style)

    return TextStyle(
        color = textColorFor(line),
        fontSize = appearance.fontSizeInSp.sp,
        fontWeight = glanceFontWeightFor(appearance.fontWeight),
        fontStyle = if (appearance.isItalic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = if (appearance.isMonospace) FontFamily.Monospace else null,
        textDecoration = if (line.isStruckThrough) TextDecoration.LineThrough else TextDecoration.None
    )
}

@Composable
private fun textColorFor(line: WidgetElement.TextLine) = when {
    line.marker == WidgetLineMarker.CHECKED_BOX -> secondaryTextColor
    line.style == WidgetTextStyleName.QUOTE || line.style == WidgetTextStyleName.SUBTLE -> secondaryTextColor
    else -> primaryTextColor
}

private fun glanceFontWeightFor(fontWeight: Int): FontWeight = when {
    fontWeight >= 700 -> FontWeight.Bold
    fontWeight >= 500 -> FontWeight.Medium
    else -> FontWeight.Normal
}
