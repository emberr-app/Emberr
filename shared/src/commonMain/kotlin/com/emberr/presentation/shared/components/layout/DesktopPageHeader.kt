// Decides what page headers show on desktop: their title, background and back button.
package com.emberr.presentation.shared.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.emberr.domain.util.system.isDesktopPlatform

/** True where a desktop tab shows the name of the screen; false on phones, while tabs are off, and in splits, linked notes and sticky notes. */
internal val LocalIsTitleShownInTab = compositionLocalOf { false }

/** True on desktop pages while tabs are off, where headers have a background and a back button; false in pop-ups. */
internal val LocalIsPageWithoutTabs = compositionLocalOf { false }

/** Returns the header title of a screen, or no title where the tab above it already shows it. */
@Composable
internal fun titleUnlessShownInTab(title: String): String = if (LocalIsTitleShownInTab.current) "" else title

/** True when a page needs its own back button: always on phones, and on desktop while tabs are off. */
@Composable
internal fun pageHasBackButton(): Boolean = !isDesktopPlatform || LocalIsPageWithoutTabs.current
