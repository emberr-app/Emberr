// The Appearance page of the settings: theme, header background, interface scale and fonts.
package com.emberr.presentation.settings.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.ui.theme.LocalEnabledPlugins
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.controls.emberrControlContainerColor
import com.emberr.ui.theme.LARGEST_INTERFACE_SCALE_PERCENT
import com.emberr.ui.theme.SMALLEST_INTERFACE_SCALE_PERCENT
import com.emberr.ui.theme.interfaceScalePercentMovedBySteps
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.settings_font_size
import emberr.shared.generated.resources.settings_font_style
import emberr.shared.generated.resources.settings_interface_scale
import emberr.shared.generated.resources.settings_interface_scale_bigger
import emberr.shared.generated.resources.settings_interface_scale_footnote
import emberr.shared.generated.resources.settings_interface_scale_reset
import emberr.shared.generated.resources.settings_interface_scale_smaller
import emberr.shared.generated.resources.settings_theme
import emberr.shared.generated.resources.settings_theme_mode
import emberr.shared.generated.resources.settings_top_bar_fade
import emberr.shared.generated.resources.settings_top_bar_fade_footnote
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsMenuToggle
import com.emberr.presentation.settings.components.SettingsRowLayout
import com.emberr.presentation.settings.components.SettingsRowTitle

/** Shows the appearance settings; the header background opens a menu on desktop and a sheet on phones. */
@Composable
internal fun AppearanceSettingsSection(
    themeModeLabel: String,
    themeModeChoices: List<SettingsChoice>,
    colorThemeLabel: String,
    fontSizeLabel: String,
    interfaceScalePercent: Int,
    fontStyleLabel: String,
    topBarFadeStyleLabel: String,
    fontSizeChoices: List<SettingsChoice>,
    fontStyleChoices: List<SettingsChoice>,
    topBarFadeStyleChoices: List<SettingsChoice>,
    topBarFadeProgressiveToggle: SettingsMenuToggle?,
    onColorThemeClick: () -> Unit,
    onInterfaceScaleChange: (Int) -> Unit,
    onTopBarFadeStyleClick: () -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = appearanceFootnote()
    ) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_theme_mode),
            value = themeModeLabel,
            choices = themeModeChoices
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(Res.string.settings_theme),
            trailingLabel = colorThemeLabel,
            onClick = onColorThemeClick
        )
        SettingsDivider()
        if (isDesktopPlatform) {
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_top_bar_fade),
                value = topBarFadeStyleLabel,
                choices = topBarFadeStyleChoices,
                menuToggle = topBarFadeProgressiveToggle
            )
        } else {
            SettingsActionRow(
                title = stringResource(Res.string.settings_top_bar_fade),
                trailingLabel = topBarFadeStyleLabel,
                onClick = onTopBarFadeStyleClick
            )
        }
        SettingsDivider()
        InterfaceScaleStepperRow(
            savedPercent = interfaceScalePercent,
            onPercentChosen = onInterfaceScaleChange
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_font_size),
            value = fontSizeLabel,
            choices = fontSizeChoices
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_font_style),
            value = fontStyleLabel,
            choices = fontStyleChoices
        )
    }
}

/** The note under the appearance settings; with desktop tabs it first lists the screens that have a header background, because the others have none. */
@Composable
private fun appearanceFootnote(): String {
    val interfaceScaleFootnote = stringResource(Res.string.settings_interface_scale_footnote)
    val areTabsOn = isDesktopPlatform && Plugin.TABS in LocalEnabledPlugins.current
    if (!areTabsOn) return interfaceScaleFootnote

    val topBarFadeFootnote = stringResource(Res.string.settings_top_bar_fade_footnote)
    return "$topBarFadeFootnote\n$interfaceScaleFootnote"
}

/** The row with the minus and plus buttons that make everything smaller or bigger; a click on the number resets it. */
@Composable
private fun InterfaceScaleStepperRow(
    savedPercent: Int,
    onPercentChosen: (Int) -> Unit
) {
    SettingsRowLayout(modifier = Modifier) {
        SettingsRowTitle(
            title = stringResource(Res.string.settings_interface_scale),
            subtitle = null,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier.clip(SmallRoundedCornerShape).background(emberrControlContainerColor()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InterfaceScaleStepButton(
                icon = painterResource(Res.drawable.minus),
                description = stringResource(Res.string.settings_interface_scale_smaller),
                isEnabled = savedPercent > SMALLEST_INTERFACE_SCALE_PERCENT,
                onClick = { onPercentChosen(interfaceScalePercentMovedBySteps(savedPercent, -1)) }
            )
            IconTooltip(text = stringResource(Res.string.settings_interface_scale_reset)) {
                Text(
                    text = stringResource(Res.string.common_percent_value, savedPercent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = if (isDesktopPlatform) 52.dp else 44.dp)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = stringResource(Res.string.settings_interface_scale_reset),
                            role = Role.Button
                        ) {
                            if (savedPercent != SyncConstants.DEFAULT_INTERFACE_SCALE_PERCENT) {
                                onPercentChosen(SyncConstants.DEFAULT_INTERFACE_SCALE_PERCENT)
                            }
                        }
                )
            }
            InterfaceScaleStepButton(
                icon = painterResource(Res.drawable.plus),
                description = stringResource(Res.string.settings_interface_scale_bigger),
                isEnabled = savedPercent < LARGEST_INTERFACE_SCALE_PERCENT,
                onClick = { onPercentChosen(interfaceScalePercentMovedBySteps(savedPercent, 1)) }
            )
        }
    }
}

/** The minus or plus button of the interface scale. */
@Composable
private fun InterfaceScaleStepButton(
    icon: Painter,
    description: String,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    IconTooltip(text = description) {
        Box(
            modifier = Modifier
                .size(if (isDesktopPlatform) 28.dp else 34.dp)
                .clickable(enabled = isEnabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isEnabled) 0.8f else 0.25f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
