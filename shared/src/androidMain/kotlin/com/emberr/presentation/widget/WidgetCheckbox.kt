// The to-do checkbox that the widgets draw, with a priority-colored outline when unchecked and its left half filled when in progress.
package com.emberr.presentation.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import com.emberr.R
import com.emberr.domain.model.TaskPriority

private val checkboxIconSize = 24.dp

/** Draws a checked, unchecked or in-progress to-do box from the widget's checkbox images. */
@Composable
fun WidgetCheckbox(
    isChecked: Boolean,
    modifier: GlanceModifier = GlanceModifier,
    checkedFillColor: ColorProvider = elevatedSurfaceColor,
    iconAlignment: Alignment = Alignment.CenterStart,
    priority: TaskPriority = TaskPriority.NONE,
    isInProgress: Boolean = false
) {
    Box(modifier = modifier, contentAlignment = iconAlignment) {
        if (isChecked) {
            Box {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_checkbox_filled),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(checkedFillColor),
                    modifier = GlanceModifier.size(checkboxIconSize)
                )
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_checkbox_tick),
                    contentDescription = widgetText(R.string.widget_done),
                    colorFilter = ColorFilter.tint(highlightColor),
                    modifier = GlanceModifier.size(checkboxIconSize)
                )
            }
        } else {
            UncheckedWidgetBox(
                priority = priority,
                isInProgress = isInProgress,
                colorWithoutPriority = secondaryTextColor,
                boxSize = checkboxIconSize
            )
        }
    }
}

/** Draws an unchecked to-do box in its priority color, with its left half filled when in progress. */
@Composable
internal fun UncheckedWidgetBox(
    priority: TaskPriority,
    isInProgress: Boolean,
    colorWithoutPriority: ColorProvider,
    boxSize: Dp
) {
    val boxColor = uncheckedBoxColor(priority, colorWithoutPriority)
    Box {
        if (isInProgress) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_checkbox_half),
                contentDescription = null,
                colorFilter = ColorFilter.tint(boxColor),
                modifier = GlanceModifier.size(boxSize)
            )
        }
        Image(
            provider = ImageProvider(R.drawable.ic_widget_checkbox_empty),
            contentDescription = uncheckedBoxDescription(priority, isInProgress),
            colorFilter = ColorFilter.tint(boxColor),
            modifier = GlanceModifier.size(boxSize)
        )
    }
}

/** What screen readers say for an unchecked to-do box: "Not done" or "In progress", with its priority when it has one. */
@Composable
internal fun uncheckedBoxDescription(priority: TaskPriority, isInProgress: Boolean): String {
    if (isInProgress) {
        return when (priority) {
            TaskPriority.NONE -> widgetText(R.string.widget_in_progress)
            TaskPriority.LOW -> widgetText(R.string.widget_in_progress_low_priority)
            TaskPriority.MEDIUM -> widgetText(R.string.widget_in_progress_medium_priority)
            TaskPriority.HIGH -> widgetText(R.string.widget_in_progress_high_priority)
        }
    }
    return when (priority) {
        TaskPriority.NONE -> widgetText(R.string.widget_not_done)
        TaskPriority.LOW -> widgetText(R.string.widget_not_done_low_priority)
        TaskPriority.MEDIUM -> widgetText(R.string.widget_not_done_medium_priority)
        TaskPriority.HIGH -> widgetText(R.string.widget_not_done_high_priority)
    }
}
