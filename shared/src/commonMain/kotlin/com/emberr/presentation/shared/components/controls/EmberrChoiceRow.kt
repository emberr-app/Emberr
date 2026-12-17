// Settings-style rows: a label with a value button that opens a choice menu, switch rows and space checkbox options.
package com.emberr.presentation.shared.components.controls

import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuPlacement
import com.emberr.presentation.shared.components.menus.isInsideMobileMenu
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuHighlight
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.sheets.OPTION_INNER_HORIZONTAL_PADDING
import com.emberr.presentation.shared.components.sheets.OPTION_OUTER_HORIZONTAL_PADDING
import com.emberr.presentation.shared.components.text.shownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.components_select_all
import emberr.shared.generated.resources.components_spaces_all
import emberr.shared.generated.resources.components_spaces_none
import emberr.shared.generated.resources.components_spaces_none_yet
import emberr.shared.generated.resources.components_spaces_some_of_total
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ChoiceMenuMinWidth = 160.dp
private val ChoiceMenuMaxWidth = 280.dp
private val ChoiceMenuGap = 6.dp
private val ChoiceRowIconSize = 18.dp
private val ValueButtonShape = RoundedCornerShape(8.dp)
private val ValueButtonIconSize = 14.dp
private val ValueButtonMaxTextWidth = 160.dp
private const val VALUE_BUTTON_BACKGROUND_ALPHA = 0.08f
private const val VALUE_BUTTON_CONTENT_ALPHA = 0.7f

@Composable
fun EmberrChoiceRow(
    label: String,
    value: String,
    icon: DrawableResource,
    outerHorizontalPadding: Dp = OPTION_OUTER_HORIZONTAL_PADDING,
    innerHorizontalPadding: Dp = OPTION_INNER_HORIZONTAL_PADDING,
    menuContent: @Composable (closeMenuAnd: (() -> Unit) -> Unit) -> Unit
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val choiceMenuAnchor = rememberMobileMenuAnchor()
    val longPressMillis = LocalViewConfiguration.current.longPressTimeoutMillis

    Box(
        modifier = if (isDesktopPlatform) {
            Modifier
        } else {
            Modifier
                .mobileMenuArea(choiceMenuAnchor)
                .mobileMenuTrigger(choiceMenuAnchor)
                .opensMobileMenuOnHold(choiceMenuAnchor, holdMillis = longPressMillis) { isMenuOpen = true }
        }
    ) {
        EmberrBottomSheetOption(
            label = label,
            outerHorizontalPadding = outerHorizontalPadding,
            innerHorizontalPadding = innerHorizontalPadding,
            icon = {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(ChoiceRowIconSize)
                )
            },
            trailing = {
                EmberrChoiceValueMenu(
                    value = value,
                    isMenuOpen = isMenuOpen,
                    onMenuOpenChange = { isOpen -> isMenuOpen = isOpen },
                    valueButtonModifier = if (isDesktopPlatform) Modifier else Modifier.mobileMenuHighlight(choiceMenuAnchor),
                    menuContent = menuContent
                )
            },
            onClick = { isMenuOpen = true }
        )

        if (!isDesktopPlatform) {
            EmberrMobileMenu(
                anchor = choiceMenuAnchor,
                expanded = isMenuOpen,
                onDismissRequest = { isMenuOpen = false },
                placement = MobileMenuPlacement.Highlight
            ) {
                menuContent { action ->
                    action()
                    isMenuOpen = false
                }
            }
        }
    }
}

@Composable
fun EmberrChoiceOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null
) {
    when {
        isDesktopPlatform -> EmberrDesktopMenuOption(
            label = label,
            onClick = onClick,
            modifier = modifier,
            isSelected = isSelected,
            subtitle = subtitle,
            icon = icon
        )
        isInsideMobileMenu() -> EmberrMobileMenuOption(
            label = label,
            onClick = onClick,
            modifier = modifier,
            isSelected = isSelected,
            subtitle = subtitle,
            icon = icon
        )
        else -> EmberrBottomSheetOption(
            label = label,
            onClick = onClick,
            modifier = modifier,
            isSelected = isSelected,
            subtitle = subtitle,
            icon = icon
        )
    }
}

@Composable
fun EmberrChoiceValueMenu(
    value: String,
    isMenuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    menuMaxHeight: Dp = Dp.Unspecified,
    valueButtonModifier: Modifier = Modifier,
    menuContent: @Composable (closeMenuAnd: (() -> Unit) -> Unit) -> Unit
) {
    EmberrChoiceMenu(
        isMenuOpen = isMenuOpen,
        onMenuOpenChange = onMenuOpenChange,
        anchor = {
            ChoiceValueButton(value = value, isMenuOpen = isMenuOpen, onClick = { onMenuOpenChange(true) }, modifier = valueButtonModifier)
        },
        menuMaxHeight = menuMaxHeight,
        menuContent = menuContent
    )
}

/** Draws the anchor and, on desktop, opens the choices in a dropdown under it; phones open nothing here. */
@Composable
fun EmberrChoiceMenu(
    isMenuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    anchor: @Composable () -> Unit,
    menuMaxHeight: Dp = Dp.Unspecified,
    menuContent: @Composable (closeMenuAnd: (() -> Unit) -> Unit) -> Unit
) {
    Box {
        anchor()
        if (isDesktopPlatform) {
            EmberrDesktopMenu(
                expanded = isMenuOpen,
                onDismissRequest = { onMenuOpenChange(false) },
                offset = DpOffset(x = 0.dp, y = ChoiceMenuGap),
                modifier = Modifier.widthIn(min = ChoiceMenuMinWidth, max = ChoiceMenuMaxWidth).heightIn(max = menuMaxHeight)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    menuContent { action ->
                        action()
                        onMenuOpenChange(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceValueButton(value: String, isMenuOpen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val showsBackground = isHovered || isMenuOpen || !isDesktopPlatform
    val contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = VALUE_BUTTON_CONTENT_ALPHA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(ValueButtonShape)
            .background(
                if (showsBackground) MaterialTheme.colorScheme.onSurface.copy(alpha = VALUE_BUTTON_BACKGROUND_ALPHA) else Color.Transparent
            )
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = ValueButtonMaxTextWidth)
        )
        Icon(
            painter = painterResource(Res.drawable.chevron_down),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.padding(start = 4.dp).size(ValueButtonIconSize)
        )
    }
}

@Composable
fun EmberrSwitchRow(label: String, icon: DrawableResource, isOn: Boolean, onClick: () -> Unit) {
    EmberrBottomSheetOption(
        label = label,
        icon = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(ChoiceRowIconSize)
            )
        },
        trailing = { EmberrSwitch(isOn = isOn) },
        onClick = onClick
    )
}

@Composable
fun EmberrCheckboxOption(label: String, isChecked: Boolean, onClick: () -> Unit) {
    EmberrChoiceOption(
        label = label,
        icon = { EmberrCheckbox(checked = isChecked, onCheckedChange = null) },
        onClick = onClick
    )
}

@Composable
fun EmberrSpaceCheckboxOptions(
    spaces: List<SpaceEntity>,
    checkedSpaceIds: Set<String>,
    onCheckedSpaceIdsChange: (Set<String>) -> Unit
) {
    val allSpaceIds = spaces.map { it.spaceId }.toSet()
    EmberrCheckboxOption(
        label = stringResource(Res.string.components_select_all),
        isChecked = checkedSpaceIds == allSpaceIds,
        onClick = { onCheckedSpaceIdsChange(if (checkedSpaceIds == allSpaceIds) emptySet() else allSpaceIds) }
    )
    spaces.forEach { space ->
        EmberrCheckboxOption(
            label = shownSpaceName(space.displayName),
            isChecked = space.spaceId in checkedSpaceIds,
            onClick = {
                onCheckedSpaceIdsChange(
                    if (space.spaceId in checkedSpaceIds) checkedSpaceIds - space.spaceId else checkedSpaceIds + space.spaceId
                )
            }
        )
    }
}

@Composable
fun checkedSpacesLabel(spaces: List<SpaceEntity>, checkedSpaceIds: Set<String>): String = when {
    spaces.isEmpty() -> stringResource(Res.string.components_spaces_none_yet)
    checkedSpaceIds.isEmpty() -> stringResource(Res.string.components_spaces_none)
    checkedSpaceIds.size == spaces.size && spaces.size == 1 -> shownSpaceName(spaces.single().displayName)
    checkedSpaceIds.size == spaces.size -> pluralStringResource(Res.plurals.components_spaces_all, spaces.size, spaces.size)
    else -> pluralStringResource(Res.plurals.components_spaces_some_of_total, spaces.size, checkedSpaceIds.size, spaces.size)
}
