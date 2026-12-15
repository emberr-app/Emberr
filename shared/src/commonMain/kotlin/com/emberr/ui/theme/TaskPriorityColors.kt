// The colors that mark a to-do's priority in notes, the calendar and widgets.
package com.emberr.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.emberr.domain.model.TaskPriority

private val HighPriorityOnLight = Color(0xFFC92A2A)
private val MediumPriorityOnLight = Color(0xFFE67700)
private val LowPriorityOnLight = Color(0xFF1971C2)
private val HighPriorityOnDark = Color(0xFFFF6B6B)
private val MediumPriorityOnDark = Color(0xFFFFA94D)
private val LowPriorityOnDark = Color(0xFF4DABF7)

/** The priority's color for the app's current light or dark theme, or null for no priority. */
@Composable
fun TaskPriority.markerColor(): Color? = markerColor(isDarkTheme = LocalAppIsDark.current)

/** The priority's color for a light or dark background, or null for no priority; widgets use it outside the app theme. */
fun TaskPriority.markerColor(isDarkTheme: Boolean): Color? = when (this) {
    TaskPriority.NONE -> null
    TaskPriority.LOW -> if (isDarkTheme) LowPriorityOnDark else LowPriorityOnLight
    TaskPriority.MEDIUM -> if (isDarkTheme) MediumPriorityOnDark else MediumPriorityOnLight
    TaskPriority.HIGH -> if (isDarkTheme) HighPriorityOnDark else HighPriorityOnLight
}

/** The outline of an unchecked to-do's checkbox: the priority's color, or the usual outline color for no priority. */
@Composable
fun TaskPriority.checkboxBorderColor(): Color = markerColor() ?: MaterialTheme.colorScheme.outline
