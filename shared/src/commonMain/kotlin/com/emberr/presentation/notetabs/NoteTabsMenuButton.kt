// The options button of the Tabs screen: bring back a closed tab or close them all.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_reopen_closed_tab
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.note_more_options
import emberr.shared.generated.resources.note_tabs_close_all
import emberr.shared.generated.resources.undo_circle
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Shows the options button of the Tabs screen, with its menu to bring back a closed tab or close them all. */
@Composable
internal fun NoteTabsMenuButton(
    hazeState: HazeState,
    canReopenClosedTab: Boolean,
    canCloseAll: Boolean,
    onReopenClosedTab: () -> Unit,
    onCloseAll: () -> Unit
) {
    val menuAnchor = rememberMobileMenuAnchor()
    var isMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .mobileMenuArea(menuAnchor)
            .mobileMenuTrigger(menuAnchor)
            .opensMobileMenuOnHold(menuAnchor) { isMenuOpen = true }
    ) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.ellipsis),
            contentDescription = stringResource(Res.string.note_more_options),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            onClick = { isMenuOpen = true }
        )
        EmberrMobileMenu(
            anchor = menuAnchor,
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false }
        ) {
            if (canReopenClosedTab) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.common_reopen_closed_tab),
                    icon = { EmberrMenuIcon(Res.drawable.undo_circle) },
                    onClick = {
                        isMenuOpen = false
                        onReopenClosedTab()
                    }
                )
            }
            if (canCloseAll) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_tabs_close_all),
                    icon = { EmberrMenuIcon(Res.drawable.x) },
                    onClick = {
                        isMenuOpen = false
                        onCloseAll()
                    }
                )
            }
        }
    }
}
