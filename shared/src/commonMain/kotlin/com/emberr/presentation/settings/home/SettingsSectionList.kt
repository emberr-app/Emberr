// Settings section lists: the home page section cards, and the desktop sidebar rows and search results.
package com.emberr.presentation.settings.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsCardCornerRadius
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.settingsCardColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.user2

private val SidebarRowShape = RoundedCornerShape(SettingsCardCornerRadius)
internal val SettingsSidebarGroupGap = 20.dp

/** The settings sections in cards; the first card starts with the account where it is available. */
@Composable
internal fun SettingsSectionCards(
    isAccountAvailable: Boolean,
    onAccountClick: () -> Unit,
    onSectionClick: (SettingsSection) -> Unit
) {
    settingsSectionGroups.forEachIndexed { groupIndex, sections ->
        SettingsGroup(title = null) {
            if (isAccountAvailable && groupIndex == 0) {
                SettingsActionRow(
                    icon = painterResource(Res.drawable.user2),
                    title = stringResource(Res.string.cloud_account),
                    onClick = onAccountClick
                )
                SettingsDivider()
            }
            sections.forEachIndexed { index, section ->
                if (index > 0) SettingsDivider()
                SettingsActionRow(
                    icon = painterResource(section.icon),
                    title = stringResource(section.titleResource),
                    onClick = { onSectionClick(section) }
                )
            }
        }
    }
}

/** The account, where it is available, and the settings sections in the wide sidebar, with the open one highlighted. */
@Composable
internal fun SettingsSidebarSections(
    isAccountAvailable: Boolean,
    isAccountSelected: Boolean,
    onAccountClick: () -> Unit,
    selectedSection: SettingsSection?,
    onSectionClick: (SettingsSection) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (isAccountAvailable) {
            SettingsSidebarRow(
                icon = painterResource(Res.drawable.user2),
                title = stringResource(Res.string.cloud_account),
                isSelected = isAccountSelected,
                onClick = onAccountClick
            )
        }
        settingsSectionGroups.forEachIndexed { groupIndex, sections ->
            if (groupIndex > 0) Spacer(modifier = Modifier.height(SettingsSidebarGroupGap))
            sections.forEach { section ->
                SettingsSidebarRow(
                    icon = painterResource(section.icon),
                    title = stringResource(section.titleResource),
                    isSelected = section == selectedSection,
                    onClick = { onSectionClick(section) }
                )
            }
        }
    }
}

/** The settings found by the search as sidebar rows, or a note that nothing was found. */
@Composable
internal fun SettingsSidebarSearchResults(
    results: List<SettingsSearchResult>,
    onResultClick: (SettingsSearchTarget) -> Unit
) {
    if (results.isEmpty()) {
        SettingsSearchNoResults(modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        results.forEach { result ->
            SettingsSidebarRow(
                icon = painterResource(result.icon),
                title = result.title,
                isSelected = false,
                onClick = { onResultClick(result.target) }
            )
        }
    }
}

/** A sidebar row without an icon, highlighted while its page is open. */
@Composable
internal fun SettingsSidebarLinkRow(title: String, isSelected: Boolean, onClick: () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSelected) 1f else 0.55f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(SidebarRowShape)
            .background(if (isSelected) settingsCardColor() else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    )
}

/** A sidebar row with an icon, highlighted while its page is open. */
@Composable
internal fun SettingsSidebarRow(
    icon: Painter,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val contentAlpha = if (isSelected) 1f else 0.75f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(SidebarRowShape)
            .background(if (isSelected) settingsCardColor() else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
