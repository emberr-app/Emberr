// The account menu that opens the account, People, Properties, Settings and Trash: a desktop menu or a phone menu.
package com.emberr.presentation.shared

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.account.summary.AccountAvatar
import com.emberr.presentation.account.summary.AccountSummary
import com.emberr.presentation.account.summary.syncText
import com.emberr.presentation.account.summary.title
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cog
import emberr.shared.generated.resources.people2
import emberr.shared.generated.resources.people_title
import emberr.shared.generated.resources.properties_title
import emberr.shared.generated.resources.settings_title
import emberr.shared.generated.resources.sliders_horizontal
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.trash_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MenuWidth = 220.dp
private val MenuWithAccountWidth = 280.dp
private val MenuAvatarSize = 32.dp

/** Shows the account menu as a desktop menu or a phone menu, depending on the platform. */
@Composable
fun UserSettings(
    mobileMenuAnchor: MobileMenuAnchor,
    expanded: Boolean,
    account: AccountSummary,
    onDismiss: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit,
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(if (account.isAccountAvailable) MenuWithAccountWidth else MenuWidth)
        ) {
            UserSettingsDesktopMenu(
                account = account,
                onDismiss = onDismiss,
                onNavigateToAccount = onNavigateToAccount,
                onNavigateToPeople = onNavigateToPeople,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToProperties = onNavigateToProperties,
                onNavigateToTrash = onNavigateToTrash,
            )
        }
    } else {
        UserSettingsMobileMenu(
            anchor = mobileMenuAnchor,
            expanded = expanded,
            account = account,
            onDismiss = onDismiss,
            onNavigateToAccount = onNavigateToAccount,
            onNavigateToPeople = onNavigateToPeople,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToProperties = onNavigateToProperties,
            onNavigateToTrash = onNavigateToTrash
        )
    }
}

/** Shows the account menu's rows inside the desktop menu. */
@Composable
private fun UserSettingsDesktopMenu(
    account: AccountSummary,
    onDismiss: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit,
) {
    if (account.isAccountAvailable) {
        EmberrDesktopMenuOption(
            label = account.title(),
            subtitle = account.syncText(),
            icon = { AccountAvatar(email = account.email, size = MenuAvatarSize) },
            onClick = {
                onDismiss()
                onNavigateToAccount()
            }
        )
        EmberrDesktopMenuDivider()
    }
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.people_title),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.people2)) },
        onClick = {
            onDismiss()
            onNavigateToPeople()
        }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.properties_title),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.sliders_horizontal)) },
        onClick = {
            onDismiss()
            onNavigateToProperties()
        }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.settings_title),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.cog)) },
        onClick = {
            onDismiss()
            onNavigateToSettings()
        }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.trash_title),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.trash)) },
        onClick = {
            onDismiss()
            onNavigateToTrash()
        }
    )
}

/** Shows the account menu's rows as a phone menu at the anchor. */
@Composable
private fun UserSettingsMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    account: AccountSummary,
    onDismiss: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit
) {
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        if (account.isAccountAvailable) {
            EmberrMobileMenuOption(
                label = account.title(),
                subtitle = account.syncText(),
                icon = { AccountAvatar(email = account.email, size = MenuAvatarSize) },
                onClick = {
                    onDismiss()
                    onNavigateToAccount()
                }
            )
            EmberrMobileMenuDivider()
        }
        EmberrMobileMenuOption(
            label = stringResource(Res.string.people_title),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.people2)) },
            onClick = {
                onDismiss()
                onNavigateToPeople()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.properties_title),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.sliders_horizontal)) },
            onClick = {
                onDismiss()
                onNavigateToProperties()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.settings_title),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.cog)) },
            onClick = {
                onDismiss()
                onNavigateToSettings()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.trash_title),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.trash)) },
            onClick = {
                onDismiss()
                onNavigateToTrash()
            }
        )
    }
}
