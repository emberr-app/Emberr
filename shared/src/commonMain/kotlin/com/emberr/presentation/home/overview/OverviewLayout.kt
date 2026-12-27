// Sizes shared by the overview screens: Tasks, Bookmarks, Images and Documents.
package com.emberr.presentation.home.overview

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform

/** Space above the first row of the overview screens, so it starts below their header. */
val OverviewContentTopPadding: Dp
    get() = if (isDesktopPlatform) 72.dp else 110.dp
