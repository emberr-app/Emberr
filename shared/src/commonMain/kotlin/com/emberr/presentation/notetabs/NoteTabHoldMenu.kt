// The menu that opens when a card on the Tabs screen is held: close this tab or all the others.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.emberr.domain.notetabs.NoteTabsToClose
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuPlacement
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.circle_x
import emberr.shared.generated.resources.common_close_other_tabs
import emberr.shared.generated.resources.common_close_tab
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Shows a card that opens its menu at the finger when held; closing the other tabs is only offered when there are any. */
@Composable
internal fun NoteTabHoldMenu(
    hasOtherTabs: Boolean,
    onClose: (NoteTabsToClose) -> Unit,
    modifier: Modifier = Modifier,
    card: @Composable () -> Unit
) {
    val menuAnchor = rememberMobileMenuAnchor()
    var isMenuOpen by remember { mutableStateOf(false) }

    /** Closes the menu, then the chosen tabs. */
    fun choose(tabsToClose: NoteTabsToClose) {
        isMenuOpen = false
        onClose(tabsToClose)
    }

    Box(
        modifier = modifier
            .mobileMenuArea(menuAnchor)
            .mobileMenuTrigger(menuAnchor)
            .opensMobileMenuOnHold(menuAnchor) { isMenuOpen = true }
    ) {
        card()
        EmberrMobileMenu(
            anchor = menuAnchor,
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
            placement = MobileMenuPlacement.Finger
        ) {
            CloseOption(Res.string.common_close_tab, Res.drawable.x) { choose(NoteTabsToClose.THIS) }
            if (hasOtherTabs) {
                CloseOption(Res.string.common_close_other_tabs, Res.drawable.circle_x) { choose(NoteTabsToClose.OTHERS) }
            }
        }
    }
}

/** Shows one row of the menu. */
@Composable
private fun CloseOption(label: StringResource, icon: DrawableResource, onClick: () -> Unit) {
    EmberrMobileMenuOption(
        label = stringResource(label),
        icon = { EmberrMenuIcon(icon) },
        onClick = onClick
    )
}
