// The right-click menu of a desktop tab.
package com.emberr.presentation.desktop.tabs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import com.emberr.presentation.desktop.DesktopNavigationState
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuAtPosition
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_close_all_tabs
import emberr.shared.generated.resources.desktop_close_other_tabs
import emberr.shared.generated.resources.desktop_close_tab
import emberr.shared.generated.resources.desktop_close_tabs_to_the_left
import emberr.shared.generated.resources.desktop_close_tabs_to_the_right
import emberr.shared.generated.resources.desktop_reopen_closed_tab
import org.jetbrains.compose.resources.stringResource

/** What one tab's menu can do; an action is null when it would do nothing. */
internal class TabMenuActions(
    val close: () -> Unit,
    val closeOthers: (() -> Unit)?,
    val closeToTheLeft: (() -> Unit)?,
    val closeToTheRight: (() -> Unit)?,
    val closeAll: (() -> Unit)?,
    val reopenClosed: (() -> Unit)?
)

/** Picks the menu actions that make sense for a tab at its place in the row. */
internal fun tabMenuActionsFor(tab: DesktopTab, navigation: DesktopNavigationState): TabMenuActions {
    val hasOtherTabs = navigation.tabs.size > 1
    val hasTabsToTheLeft = tab != navigation.tabs.first()
    val hasTabsToTheRight = tab != navigation.tabs.last()
    return TabMenuActions(
        close = { navigation.closeTab(tab) },
        closeOthers = if (hasOtherTabs) ({ navigation.closeOtherTabs(tab) }) else null,
        closeToTheLeft = if (hasTabsToTheLeft) ({ navigation.closeTabsToTheLeftOf(tab) }) else null,
        closeToTheRight = if (hasTabsToTheRight) ({ navigation.closeTabsToTheRightOf(tab) }) else null,
        closeAll = if (hasOtherTabs) ({ navigation.closeAllTabs() }) else null,
        reopenClosed = if (navigation.canReopenClosedTab) ({ navigation.reopenClosedTab() }) else null
    )
}

/** Shows the actions of a tab where it was right-clicked. */
@Composable
internal fun DesktopTabMenu(position: IntOffset, actions: TabMenuActions, onDismiss: () -> Unit) {
    EmberrDesktopMenuAtPosition(position = position, onDismissRequest = onDismiss) {
        TabMenuOption(
            label = stringResource(Res.string.desktop_close_tab),
            action = actions.close,
            onDismiss = onDismiss,
            shortcutHint = CLOSE_TAB_SHORTCUT_HINT
        )
        TabMenuOption(
            label = stringResource(Res.string.desktop_close_other_tabs),
            action = actions.closeOthers,
            onDismiss = onDismiss
        )
        TabMenuOption(
            label = stringResource(Res.string.desktop_close_tabs_to_the_left),
            action = actions.closeToTheLeft,
            onDismiss = onDismiss
        )
        TabMenuOption(
            label = stringResource(Res.string.desktop_close_tabs_to_the_right),
            action = actions.closeToTheRight,
            onDismiss = onDismiss
        )
        TabMenuOption(
            label = stringResource(Res.string.desktop_close_all_tabs),
            action = actions.closeAll,
            onDismiss = onDismiss
        )
        if (actions.reopenClosed != null) {
            EmberrDesktopMenuDivider()
            TabMenuOption(
                label = stringResource(Res.string.desktop_reopen_closed_tab),
                action = actions.reopenClosed,
                onDismiss = onDismiss,
                shortcutHint = REOPEN_TAB_SHORTCUT_HINT
            )
        }
    }
}

/** One menu row that closes the menu and runs its action; it is left out when there is no action. */
@Composable
private fun TabMenuOption(label: String, action: (() -> Unit)?, onDismiss: () -> Unit, shortcutHint: String? = null) {
    if (action == null) return
    val shortcutText: (@Composable () -> Unit)? = if (shortcutHint == null) {
        null
    } else {
        {
            Text(
                text = shortcutHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
    EmberrDesktopMenuOption(
        label = label,
        trailing = shortcutText,
        onClick = {
            onDismiss()
            action()
        }
    )
}
