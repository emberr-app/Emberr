// A Gallery or Board card's three-dot button, which opens the row's menu below it.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.cover.coverButtonSurface
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_row_options
import emberr.shared.generated.resources.ellipsis
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val CardCornerButtonInset = 6.dp
private val MenuButtonVerticalPadding = 3.dp
private val MenuButtonHorizontalPadding = 7.5.dp
private val MenuButtonIconSize = 16.dp

/** Shows a card's three-dot button, blurring what [hazeState] holds, when [isButtonShown] or the row menu is open; it calls [onOpenMenu] and holds [rowMenu] when [hostsRowMenu], and on phones marks itself as where the menu opens from inside the card's menu area. */
@Composable
internal fun DatabaseCardMenuButton(
    menuState: DatabaseRowMenuState,
    isButtonShown: Boolean,
    hostsRowMenu: Boolean,
    hazeState: HazeState,
    onOpenMenu: () -> Unit,
    rowMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (isButtonShown || menuState.isOpen()) {
            Icon(
                painter = painterResource(Res.drawable.ellipsis),
                contentDescription = stringResource(Res.string.database_row_options),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .then(
                        if (isDesktopPlatform) {
                            Modifier
                        } else {
                            Modifier
                                .mobileMenuTrigger(menuState.anchor)
                                .opensMobileMenuOnHold(menuState.anchor) { onOpenMenu() }
                        }
                    )
                    .coverButtonSurface(hazeState)
                    .clickable(onClick = onOpenMenu)
                    .padding(horizontal = MenuButtonHorizontalPadding, vertical = MenuButtonVerticalPadding)
                    .size(MenuButtonIconSize)
            )
        }

        if (hostsRowMenu) rowMenu()
    }
}
