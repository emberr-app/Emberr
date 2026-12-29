// The desktop tab bar for the What's New previews, drawn with the parts of the app's own tabs.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.emberr.presentation.desktop.tabs.ACTIVE_TAB_Z_INDEX
import com.emberr.presentation.desktop.tabs.INACTIVE_TEXT_ALPHA
import com.emberr.presentation.desktop.tabs.TAB_CONTENT_END_PADDING
import com.emberr.presentation.desktop.tabs.TAB_CONTENT_GAP
import com.emberr.presentation.desktop.tabs.TAB_CONTENT_START_PADDING
import com.emberr.presentation.desktop.tabs.TAB_CORNER_RADIUS
import com.emberr.presentation.desktop.tabs.TAB_HEIGHT
import com.emberr.presentation.desktop.tabs.TAB_ICON_SIZE
import com.emberr.presentation.desktop.tabs.TabCloseButton
import com.emberr.presentation.desktop.tabs.TabTitle
import com.emberr.presentation.desktop.tabs.WIDEST_TAB
import com.emberr.presentation.desktop.tabs.tabBackground
import com.emberr.presentation.desktop.window.WindowTopRowHeight
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** One tab of a preview. */
internal class UpdatePreviewTab(val title: String, val icon: DrawableResource, val modifier: Modifier = Modifier)

/** Shows the tabs in the window's top row, with the active one joined to the page below. */
@Composable
internal fun UpdatePreviewTabRow(tabs: List<UpdatePreviewTab>, activeTabIndex: Int) {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .height(WindowTopRowHeight)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = TAB_CORNER_RADIUS)
    ) {
        tabs.forEachIndexed { index, tab -> PreviewTab(tab = tab, isActive = index == activeTabIndex) }
    }
}

/** One tab with its icon and title, and the close button while it is active. */
@Composable
private fun PreviewTab(tab: UpdatePreviewTab, isActive: Boolean) {
    val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isActive) 1f else INACTIVE_TEXT_ALPHA)
    Row(
        horizontalArrangement = Arrangement.spacedBy(TAB_CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
        modifier = tab.modifier
            .zIndex(if (isActive) ACTIVE_TAB_Z_INDEX else 0f)
            .size(width = WIDEST_TAB, height = TAB_HEIGHT)
            .tabBackground(isActive = isActive, isHovered = false, isDragged = false)
            .padding(start = TAB_CONTENT_START_PADDING, end = TAB_CONTENT_END_PADDING)
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(TAB_ICON_SIZE)
        )
        TabTitle(
            title = tab.title,
            isActive = isActive,
            showsFullTitleOnHover = false,
            color = textColor,
            modifier = Modifier.weight(1f)
        )
        if (isActive) TabCloseButton(tint = textColor, onClick = {})
    }
}
