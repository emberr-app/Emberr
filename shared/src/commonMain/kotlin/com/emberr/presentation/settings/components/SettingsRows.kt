// Shared building blocks for settings screens: group cards, rows, switches and option pickers.
package com.emberr.presentation.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.controls.LocalSitsOnCard
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrChoiceValueMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.sync.text
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.triangle_alert
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.home.overview.label

private val DesktopSettingsCardCornerRadius = 12.dp
private val PhoneSettingsCardCornerRadius = 18.dp
internal val SettingsCardCornerRadius = if (isDesktopPlatform) DesktopSettingsCardCornerRadius else PhoneSettingsCardCornerRadius
private val SettingsCardShape = RoundedCornerShape(SettingsCardCornerRadius)
private val SegmentedOptionsPadding = 6.dp
internal val SettingsRowMinHeight = 60.dp
private val SettingsRowSidePadding = 16.dp
internal val SettingsGroupSidePadding = 16.dp
internal val SettingsGroupTopPadding = 22.dp
internal val SettingsGroupTitleStartPadding = 6.dp

/** Card color a screen sets for the settings cards inside it; null falls back to the surface color. */
val LocalSettingsCardColor = staticCompositionLocalOf<Color?> { null }

/** Color of a settings card: the one set through LocalSettingsCardColor, or the surface color. */
@Composable
fun settingsCardColor(): Color = LocalSettingsCardColor.current ?: MaterialTheme.colorScheme.surface

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f).orHighContrastLine()
    )
}

/** A rounded settings card with an optional small title above it and an optional footnote below it. */
@Composable
fun SettingsGroup(
    title: String?,
    cardColor: Color = settingsCardColor(),
    topPadding: Dp = SettingsGroupTopPadding,
    footnote: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsGroupSidePadding)
            .padding(top = topPadding)
    ) {
        if (title != null) {
            SettingsGroupTitle(title = title)
        }

        CompositionLocalProvider(LocalSitsOnCard provides true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsCardShape)
                    .background(cardColor)
                    .highContrastBorder(SettingsCardShape),
                content = content
            )
        }

        if (footnote != null) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

/** The small faded title above a settings card. */
@Composable
internal fun SettingsGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        modifier = Modifier.padding(start = SettingsGroupTitleStartPadding, bottom = 10.dp)
    )
}

@Composable
internal fun SettingsRowIcon(icon: Painter, isDestructive: Boolean = false) {
    val accentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Icon(
        icon,
        contentDescription = null,
        tint = accentColor.copy(alpha = if (isDestructive) 1f else 0.8f),
        modifier = Modifier.size(20.dp)
    )
}

@Composable
internal fun SettingsValuePill(label: String, isDestructive: Boolean = false) {
    val labelColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = labelColor.copy(alpha = if (isDestructive) 0.9f else 0.55f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 180.dp)
    )
}

@Composable
internal fun SettingsFootnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 14.dp)
    )
}

@Composable
internal fun SettingsWarningNotice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(Res.drawable.triangle_alert),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
internal fun <T> SettingsSegmentedOptions(
    options: List<T>,
    selectedOption: T,
    optionLabel: @Composable (T) -> String,
    onOptionSelected: (T) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .padding(SegmentedOptionsPadding),
        horizontalArrangement = Arrangement.spacedBy(SegmentedOptionsPadding)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(cornerRadius - SegmentedOptionsPadding))
                    .background(if (isSelected) SelectedOptionBackground else Color.Transparent)
                    .clickable { onOptionSelected(option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = optionLabel(option),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    }
                )
            }
        }
    }
}

@Composable
fun SettingsActionRow(
    icon: Painter? = null,
    title: String,
    trailingLabel: String? = null,
    subtitle: String? = null,
    isDestructive: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit
) {
    val titleColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    val contentAlpha = if (isEnabled) 1f else 0.38f

    SettingsRowLayout(modifier = Modifier.clickable(enabled = isEnabled) { onClick() }) {
        if (icon != null) {
            Box(modifier = Modifier.alpha(contentAlpha)) {
                SettingsRowIcon(icon = icon, isDestructive = isDestructive)
            }

            Spacer(modifier = Modifier.width(16.dp))
        }

        SettingsRowTitle(
            title = title,
            subtitle = subtitle,
            titleColor = titleColor,
            titleFontWeight = if (isDestructive) FontWeight.Medium else FontWeight.Normal,
            titleAlpha = contentAlpha,
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier.alpha(contentAlpha),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (trailingLabel != null) {
                SettingsValuePill(label = trailingLabel, isDestructive = isDestructive)
                Spacer(modifier = Modifier.width(8.dp))
            }

            if (!isDestructive) {
                Icon(
                    painterResource(Res.drawable.chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsRowLayout(
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .settingsRowSize(),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
internal fun SettingsRowTitle(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    titleFontWeight: FontWeight = FontWeight.Normal,
    titleAlpha: Float = 1f
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = titleFontWeight,
            color = titleColor,
            modifier = Modifier.alpha(titleAlpha)
        )

        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

internal class SettingsChoice(
    val label: String,
    val isSelected: Boolean,
    val labelFontFamily: FontFamily? = null,
    val subtitle: String? = null,
    val onSelect: () -> Unit
)

/** A switch shown under the choices of a settings menu. */
internal class SettingsMenuToggle(
    val label: String,
    val isOn: Boolean,
    val onToggle: () -> Unit
)

/** A row that shows the chosen value and opens a menu on desktop or a sheet on phones to change it. */
@Composable
internal fun SettingsChoiceRow(
    icon: Painter? = null,
    title: String,
    value: String,
    choices: List<SettingsChoice>,
    menuToggle: SettingsMenuToggle? = null,
    subtitle: String? = null,
    searchPlaceholder: String? = null,
    desktopMenuMaxHeight: Dp = Dp.Unspecified
) {
    var isMenuOpen by remember { mutableStateOf(false) }

    if (isDesktopPlatform) {
        SettingsRowLayout(modifier = Modifier) {
            if (icon != null) {
                SettingsRowIcon(icon = icon)

                Spacer(modifier = Modifier.width(16.dp))
            }

            SettingsRowTitle(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))

            Spacer(modifier = Modifier.width(12.dp))

            EmberrChoiceValueMenu(
                value = value,
                isMenuOpen = isMenuOpen,
                onMenuOpenChange = { isOpen -> isMenuOpen = isOpen },
                menuMaxHeight = desktopMenuMaxHeight
            ) { closeMenuAnd ->
                choices.forEach { choice ->
                    EmberrDesktopMenuOption(
                        label = choice.label,
                        isSelected = choice.isSelected,
                        labelFontFamily = choice.labelFontFamily,
                        subtitle = choice.subtitle,
                        onClick = { closeMenuAnd(choice.onSelect) }
                    )
                }

                if (menuToggle != null) {
                    EmberrDesktopMenuOption(
                        label = menuToggle.label,
                        onClick = menuToggle.onToggle,
                        trailing = { EmberrSwitch(isOn = menuToggle.isOn) }
                    )
                }
            }
        }
    } else {
        SettingsActionRow(
            icon = icon,
            title = title,
            trailingLabel = value,
            subtitle = subtitle,
            onClick = { isMenuOpen = true }
        )

        val sheetOption: @Composable (SettingsChoice) -> Unit = { choice ->
            EmberrBottomSheetOption(
                label = choice.label,
                isSelected = choice.isSelected,
                labelFontFamily = choice.labelFontFamily,
                subtitle = choice.subtitle,
                onClick = {
                    choice.onSelect()
                    isMenuOpen = false
                }
            )
        }

        if (searchPlaceholder != null) {
            EmberrBottomSheet(
                expanded = isMenuOpen,
                onDismiss = { isMenuOpen = false },
                title = title,
                contentHorizontalPadding = 0.dp,
                scrollsContent = false
            ) {
                var searchText by remember { mutableStateOf("") }
                val matchingChoices = choices.filter { choice ->
                    choice.label.contains(searchText.trim(), ignoreCase = true) ||
                        choice.subtitle?.contains(searchText.trim(), ignoreCase = true) == true
                }
                EmberrSearchSheetBody(
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    placeholder = searchPlaceholder
                ) {
                    matchingChoices.forEach { choice -> sheetOption(choice) }
                }
            }
        } else {
            EmberrBottomSheet(
                expanded = isMenuOpen,
                onDismiss = { isMenuOpen = false },
                title = title,
                contentHorizontalPadding = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    choices.forEach { choice -> sheetOption(choice) }

                    if (menuToggle != null) {
                        EmberrBottomSheetOption(
                            label = menuToggle.label,
                            onClick = menuToggle.onToggle,
                            trailing = { EmberrSwitch(isOn = menuToggle.isOn) }
                        )
                    }

                    EmberrButtonPrimary(
                        text = stringResource(Res.string.common_close),
                        onClick = { isMenuOpen = false },
                        modifier = Modifier.fillMaxWidth()
                            .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsToggleRow(
    icon: Painter? = null,
    title: String,
    isChecked: Boolean,
    subtitle: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRowLayout(modifier = Modifier.clickable { onCheckedChange(!isChecked) }) {
        if (icon != null) {
            SettingsRowIcon(icon = icon)

            Spacer(modifier = Modifier.width(16.dp))
        }

        SettingsRowTitle(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))

        Spacer(modifier = Modifier.width(12.dp))

        if (trailingAction != null) {
            trailingAction()

            Spacer(modifier = Modifier.width(10.dp))
        }

        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Switch(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.surface,
                    checkedTrackColor = MaterialTheme.colorScheme.secondary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

internal fun Modifier.settingsRowSize(verticalPadding: Dp = 12.dp): Modifier =
    heightIn(min = SettingsRowMinHeight).padding(horizontal = SettingsRowSidePadding, vertical = verticalPadding)
