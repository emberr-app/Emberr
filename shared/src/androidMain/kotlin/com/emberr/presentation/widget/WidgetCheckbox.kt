// The to-do checkbox that the task widgets draw, with a priority-colored outline when unchecked.
package com.emberr.presentation.widget

import androidx.compose.runtime.Composable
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

/** Draws a checked or unchecked to-do box from the widget's checkbox images. */
@Composable
fun WidgetCheckbox(
    isChecked: Boolean,
    modifier: GlanceModifier = GlanceModifier,
    checkedFillColor: ColorProvider = elevatedSurfaceColor,
    iconAlignment: Alignment = Alignment.CenterStart,
    priority: TaskPriority = TaskPriority.NONE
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
            Image(
                provider = ImageProvider(R.drawable.ic_widget_checkbox_empty),
                contentDescription = uncheckedBoxDescription(priority),
                colorFilter = ColorFilter.tint(uncheckedBoxColor(priority, colorWithoutPriority = secondaryTextColor)),
                modifier = GlanceModifier.size(checkboxIconSize)
            )
        }
    }
}

/** What screen readers say for an unchecked to-do box: "Not done", with its priority when it has one. */
@Composable
internal fun uncheckedBoxDescription(priority: TaskPriority): String = when (priority) {
    TaskPriority.NONE -> widgetText(R.string.widget_not_done)
    TaskPriority.LOW -> widgetText(R.string.widget_not_done_low_priority)
    TaskPriority.MEDIUM -> widgetText(R.string.widget_not_done_medium_priority)
    TaskPriority.HIGH -> widgetText(R.string.widget_not_done_high_priority)
}
