// Decides which header titles desktop leaves to the tab.
package com.emberr.presentation.shared.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** True where a desktop tab shows the name of the screen; false on phones, in splits, linked notes and sticky notes. */
internal val LocalIsTitleShownInTab = compositionLocalOf { false }

/** Returns the header title of a screen, or no title where the tab above it already shows it. */
@Composable
internal fun titleUnlessShownInTab(title: String): String = if (LocalIsTitleShownInTab.current) "" else title
