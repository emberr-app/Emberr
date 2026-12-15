package com.emberr.presentation.widget.upcomingevents

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.glance.currentState
import androidx.datastore.preferences.core.Preferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.emberr.MainActivity
import com.emberr.presentation.widget.WidgetColorTheme
import com.emberr.presentation.widget.WidgetTopFade
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import com.emberr.presentation.widget.calendarItemShownDateExtra
import com.emberr.presentation.widget.calendarItemUriScheme
import com.emberr.presentation.widget.widgetBirthdayPersonNoteIdExtra
import com.emberr.presentation.widget.WidgetAddButton
import com.emberr.presentation.widget.elevatedSurfaceColor
import com.emberr.presentation.widget.primaryTextColor
import com.emberr.presentation.widget.widgetCornerRadius
import com.emberr.presentation.widget.widgetSidePadding
import com.emberr.presentation.widget.widgetTopPadding
import com.emberr.presentation.widget.footerSpaceItem
import com.emberr.presentation.widget.headerSpaceItem
import com.emberr.presentation.widget.widgetHeaderRowHeight
import com.emberr.presentation.widget.widgetListTopSpace
import com.emberr.presentation.widget.secondaryTextColor
import com.emberr.presentation.widget.surfaceColor
import com.emberr.presentation.widget.widgetCalendarScreenExtra
import com.emberr.presentation.widget.widgetNewEventExtra
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import com.emberr.presentation.widget.previewUpcomingEventsContent
import com.emberr.presentation.widget.RedrawIfStateChangedAtStart
import com.emberr.presentation.widget.readWidgetState
import com.emberr.R
import com.emberr.presentation.widget.widgetText

private val dateColumnWidth = 30.dp
private val eventCardCornerRadius = 10.dp
private const val lightCardWhiteBlend = 0.5f
private const val eventCardTimeAlpha = 0.7f

class UpcomingEventsWidget : GlanceAppWidget(), KoinComponent {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Single

    /** Loads the upcoming events, to-dos and birthdays and draws the widget on the home screen, falling back to the last saved list. */
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stateAtStart = readWidgetState(context, id)
        val content = loadAndCacheUpcomingEvents(context, id) ?: readCachedUpcomingEvents(context, id)
        val stateChangedAtStart = readWidgetState(context, id) != stateAtStart

        provideContent {
            RedrawIfStateChangedAtStart(context, id, stateChangedAtStart)
            WidgetColorTheme {
                val rawCachedContent = currentState<Preferences>()[cachedUpcomingEventsKey]
                val savedContent = remember(rawCachedContent) { decodeCachedUpcomingEvents(rawCachedContent) }

                UpcomingEventsWidgetBody(context = context, content = savedContent ?: content)
            }
        }
    }

    /** Draws the sample widget shown in the phone's widget picker. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            WidgetColorTheme(followsSettingChanges = false) {
                UpcomingEventsWidgetBody(context = context, content = previewUpcomingEventsContent())
            }
        }
    }

    /** Reads fresh upcoming events, to-dos and birthdays from the app and saves them for the widget, or returns null if they can't be read. */
    private suspend fun loadAndCacheUpcomingEvents(
        context: Context,
        id: GlanceId
    ): UpcomingEventsWidgetContent? {
        val contentReader = runCatching { get<UpcomingEventsWidgetContentReader>() }.getOrNull() ?: return null
        val freshContent = contentReader.readContentOnce() ?: return null

        if (freshContent != readCachedUpcomingEvents(context, id)) {
            writeCachedUpcomingEvents(context, id, freshContent)
        }
        return freshContent
    }
}

/** The whole widget: the "Upcoming" title that opens the calendar, the add button, and the list of events, to-dos and birthdays below. */
@Composable
internal fun UpcomingEventsWidgetBody(
    context: Context,
    content: UpcomingEventsWidgetContent?
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(surfaceColor)
            .cornerRadius(widgetCornerRadius)
            .padding(start = widgetSidePadding)
    ) {
        UpcomingItemList(context = context, content = content)

        WidgetTopFade(height = widgetListTopSpace)

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(widgetHeaderRowHeight)
                .padding(top = widgetTopPadding, end = widgetSidePadding),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = widgetText(R.string.widget_upcoming),
                maxLines = 1,
                style = TextStyle(
                    color = primaryTextColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openCalendarScreenIntent(context)))
            )

            WidgetAddButton(
                contentDescription = widgetText(R.string.widget_new_event),
                onClick = actionStartActivity(newEventIntent(context))
            )
        }
    }
}

/** The list of upcoming events, to-dos and birthdays grouped under headings, or a short message when there is nothing to show. */
@Composable
private fun UpcomingItemList(context: Context, content: UpcomingEventsWidgetContent?) {
    val upcomingItems = content?.items.orEmpty()

    if (upcomingItems.isEmpty()) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(top = widgetListTopSpace, end = widgetSidePadding),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {
            Text(
                text = if (content == null) widgetText(R.string.widget_open_emberr_to_load_calendar) else widgetText(R.string.widget_nothing_coming_up),
                maxLines = 2,
                style = TextStyle(color = secondaryTextColor, fontSize = 15.sp)
            )
        }
        return
    }

    val upcomingItemsByDate = upcomingItems.groupBy { upcomingItem -> upcomingItem.dateGroupKey }

    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        headerSpaceItem()
        upcomingItemsByDate.forEach { (dateGroupKey, upcomingItemsOnDate) ->
            val firstUpcomingItem = upcomingItemsOnDate.first()
            val isRepeatingGroup = firstUpcomingItem.isRepeating
            val needsHeader = isRepeatingGroup || firstUpcomingItem.weekdayShortLabel.isBlank()

            if (needsHeader) {
                item(itemId = dateGroupKey.hashCode().toLong()) {
                    SectionHeader(label = firstUpcomingItem.dateLabel)
                }
            }

            items(items = upcomingItemsOnDate, itemId = { upcomingItem -> upcomingItem.itemId.hashCode().toLong() }) { upcomingItem ->
                UpcomingItemRow(
                    context = context,
                    upcomingItem = upcomingItem,
                    showsDate = isRepeatingGroup || upcomingItem == firstUpcomingItem
                )
            }
        }
        footerSpaceItem()
    }
}

/** A small faded heading above a group of events, to-dos and birthdays. */
@Composable
private fun SectionHeader(label: String) {
    Text(
        text = label,
        maxLines = 1,
        style = TextStyle(
            color = secondaryTextColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        ),
        modifier = GlanceModifier.padding(top = 2.dp, bottom = 4.dp, end = widgetSidePadding)
    )
}

/** One event, to-do or birthday in the list: its date on the left and a colored card with its title and time. */
@Composable
private fun UpcomingItemRow(context: Context, upcomingItem: UpcomingItem, showsDate: Boolean) {
    val categoryColor = categoryColorOf(upcomingItem.accentColorHex)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 6.dp, end = widgetSidePadding)
            .clickable(actionStartActivity(openItemIntent(context, upcomingItem.itemId, upcomingItem.shownDate, upcomingItem.birthdayPersonNoteId))),
        verticalAlignment = Alignment.Vertical.Top
    ) {
        Column(
            modifier = GlanceModifier.width(dateColumnWidth).padding(top = 4.dp),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {
            if (showsDate && upcomingItem.weekdayShortLabel.isNotBlank()) {
                Text(
                    text = upcomingItem.weekdayShortLabel,
                    maxLines = 1,
                    style = TextStyle(color = secondaryTextColor, fontSize = 10.sp)
                )
                Text(
                    text = upcomingItem.dayOfMonthLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = primaryTextColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .background(categoryColor?.let(::eventCardColorFor) ?: elevatedSurfaceColor)
                .cornerRadius(eventCardCornerRadius)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = upcomingItem.title,
                maxLines = 1,
                style = TextStyle(
                    color = categoryColor?.let { eventCardTextColorFor(it) } ?: primaryTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            )

            if (upcomingItem.timeLabel != null) {
                Text(
                    text = upcomingItem.timeLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = categoryColor?.let { eventCardTextColorFor(it, eventCardTimeAlpha) } ?: secondaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = if (upcomingItem.isOverdue) FontWeight.Medium else FontWeight.Normal
                    )
                )
            }
        }
    }
}

/** Turns a saved hex color into a color, or null if it is missing or not a valid color. */
private fun categoryColorOf(colorHex: String?): Color? =
    colorHex?.let { hex ->
        try {
            Color(hex.toColorInt())
        } catch (_: IllegalArgumentException) {
            null
        }
    }

/** Returns the event card's background: a lighter tint of the category color in light mode, the full color in dark mode. */
private fun eventCardColorFor(categoryColor: Color): ColorProvider =
    ColorProvider(
        day = lightEventCardColorOf(categoryColor),
        night = categoryColor
    )

/** Returns dark or white text for an event card, whichever is easier to read on its color in light and dark mode. */
private fun eventCardTextColorFor(categoryColor: Color, alpha: Float = 1f): ColorProvider =
    ColorProvider(
        day = readableTextColorOn(lightEventCardColorOf(categoryColor)).copy(alpha = alpha),
        night = readableTextColorOn(categoryColor).copy(alpha = alpha)
    )

/** Mixes the category color halfway with white, for event cards in light mode. */
private fun lightEventCardColorOf(categoryColor: Color): Color =
    lerp(categoryColor, Color.White, lightCardWhiteBlend)

/** Builds the tap action that opens one event, to-do or birthday in the app, on the day the widget shows it. */
private fun openItemIntent(context: Context, itemId: String, shownDate: String?, birthdayPersonNoteId: String?): Intent =
    Intent(context, MainActivity::class.java)
        .setData("$calendarItemUriScheme://event/$itemId".toUri())
        .putExtra(calendarItemShownDateExtra, shownDate)
        .putExtra(widgetBirthdayPersonNoteIdExtra, birthdayPersonNoteId)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Builds the tap action that opens the app's calendar screen. */
private fun openCalendarScreenIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .setData("emberr://calendar".toUri())
        .putExtra(widgetCalendarScreenExtra, true)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Builds the tap action that opens the app with a new event ready to fill in. */
private fun newEventIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .setData("emberr://calendar/new".toUri())
        .putExtra(widgetCalendarScreenExtra, true)
        .putExtra(widgetNewEventExtra, true)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
