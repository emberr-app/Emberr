// The options button in the corner of a movie or book card, with its menu.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.editor.blockViews.movie.BlockOptionsMenuAnchorInset
import com.emberr.presentation.shared.editor.blockViews.movie.MovieOptionsMenu
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.movie_change_title
import emberr.shared.generated.resources.movie_options
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DesktopOptionsIconPadding = 6.dp
private val DesktopOptionsIconSize = 16.dp
private val PhoneOptionsIconSize = 18.dp

/** Shows the three dots that open a card's menu; on desktop they appear only while the card is hovered or the menu is open. */
@Composable
internal fun TitleCardOptionsButton(
    title: String,
    isCardHovered: Boolean,
    onChangeTitle: (() -> Unit)?,
    onRefreshDetails: () -> Unit,
    deleteLabel: String,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    changeTitleLabel: String = stringResource(Res.string.movie_change_title)
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    Box(
        modifier = modifier.then(
            if (isDesktopPlatform) {
                Modifier
            } else {
                Modifier
                    .mobileMenuArea(optionsMenuAnchor)
                    .mobileMenuTrigger(optionsMenuAnchor)
                    .opensMobileMenuOnHold(optionsMenuAnchor) { runAfterKeyboardCloses { isMenuOpen = true } }
            }
        )
    ) {
        if (!isDesktopPlatform || isCardHovered || isMenuOpen) {
            val optionsLabel = stringResource(Res.string.movie_options)
            IconTooltip(text = optionsLabel) {
                Icon(
                    painter = painterResource(Res.drawable.ellipsis),
                    contentDescription = optionsLabel,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = if (isDesktopPlatform) LocalIndication.current else null
                        ) { runAfterKeyboardCloses { isMenuOpen = true } }
                        .padding(if (isDesktopPlatform) DesktopOptionsIconPadding else BlockOptionsMenuAnchorInset)
                        .size(if (isDesktopPlatform) DesktopOptionsIconSize else PhoneOptionsIconSize)
                )
            }
        }
        MovieOptionsMenu(
            anchor = optionsMenuAnchor,
            expanded = isMenuOpen,
            title = title,
            onDismiss = { isMenuOpen = false },
            onChangeTitle = onChangeTitle,
            changeTitleLabel = changeTitleLabel,
            onRefreshDetails = onRefreshDetails,
            deleteLabel = deleteLabel,
            onDelete = onDelete
        )
    }
}
