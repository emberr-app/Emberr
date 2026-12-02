package com.emberr.presentation.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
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

@Composable
fun UserSettings(
    mobileMenuAnchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit,
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            UserSettingsDesktopMenu(
                onDismiss = onDismiss,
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
            onDismiss = onDismiss,
            onNavigateToPeople = onNavigateToPeople,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToProperties = onNavigateToProperties,
            onNavigateToTrash = onNavigateToTrash
        )
    }
}

// Desktop Popup Menu
@Composable
private fun UserSettingsDesktopMenu(
    onDismiss: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit,
) {
    Column(modifier = Modifier.width(MenuWidth).padding(vertical = 4.dp)) {

        UserSettingsMenuRow(
            text = stringResource(Res.string.people_title),
            icon = painterResource(Res.drawable.people2),
            onClick = {
                onDismiss()
                onNavigateToPeople()
            }
        )

        UserSettingsMenuRow(
            text = stringResource(Res.string.properties_title),
            icon = painterResource(Res.drawable.sliders_horizontal),
            onClick = {
                onDismiss()
                onNavigateToProperties()
            }
        )

        UserSettingsMenuRow(
            text = stringResource(Res.string.settings_title),
            icon = painterResource(Res.drawable.cog),
            onClick = {
                onDismiss()
                onNavigateToSettings()
            }
        )

        UserSettingsMenuRow(
            text = stringResource(Res.string.trash_title),
            icon = painterResource(Res.drawable.trash),
            onClick = {
                onDismiss()
                onNavigateToTrash()
            }
        )
    }
}

@Composable
private fun UserSettingsMenuRow(
    text: String,
    icon: Painter,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun UserSettingsMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit
) {
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.people_title),
            icon = { UserSettingsMenuIcon(painterResource(Res.drawable.people2)) },
            onClick = {
                onDismiss()
                onNavigateToPeople()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.properties_title),
            icon = { UserSettingsMenuIcon(painterResource(Res.drawable.sliders_horizontal)) },
            onClick = {
                onDismiss()
                onNavigateToProperties()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.settings_title),
            icon = { UserSettingsMenuIcon(painterResource(Res.drawable.cog)) },
            onClick = {
                onDismiss()
                onNavigateToSettings()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.trash_title),
            icon = { UserSettingsMenuIcon(painterResource(Res.drawable.trash)) },
            onClick = {
                onDismiss()
                onNavigateToTrash()
            }
        )
    }
}

@Composable
private fun UserSettingsMenuIcon(icon: Painter) {
    Icon(
        painter = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(20.dp)
    )
}
