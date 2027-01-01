// The header button that opens the account menu: the profile picture, or three dots where there is no account.
package com.emberr.presentation.account.summary

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonItem
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.home_more_settings
import emberr.shared.generated.resources.home_settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MenuButtonAvatarSize = 28.dp

/** Describes the menu button for a group of header buttons. */
@Composable
internal fun accountMenuButtonItem(
    account: AccountSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
): TopBarIconButtonItem {
    if (!account.isAccountAvailable) {
        return TopBarIconButtonItem(
            icon = painterResource(Res.drawable.ellipsis),
            contentDescription = stringResource(Res.string.home_settings),
            onClick = onClick,
            tooltip = stringResource(Res.string.home_more_settings),
            modifier = modifier
        )
    }
    return TopBarIconButtonItem(
        icon = null,
        contentDescription = stringResource(Res.string.cloud_account),
        onClick = onClick,
        tooltip = stringResource(Res.string.cloud_account),
        modifier = modifier,
        customContent = { AccountAvatar(email = account.email, size = MenuButtonAvatarSize) }
    )
}
