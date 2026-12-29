// The movie block's menus: a desktop dropdown or phone sheet, with their shared rows, labels, dividers and buttons.
package com.emberr.presentation.shared.editor.blockViews.movie

import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.movie_refresh_details
import org.jetbrains.compose.resources.stringResource

private val DesktopMenuMinWidth = 240.dp
private val DesktopMenuMaxWidth = 300.dp
private val MenuTextInset = 20.dp
private val PhoneSectionLabelTopPadding = 8.dp
private val PhoneSectionLabelBottomPadding = 10.dp
private val SheetActionRowShape = RoundedCornerShape(12.dp)
private val SheetActionRowSpacing = 2.dp
private val SheetActionRowIconGap = 12.dp
private val MenuContentInset = if (isDesktopPlatform) 8.dp else 20.dp

/** A movie block menu: a dropdown on desktop and a titled bottom sheet on phones. */
@Composable
internal fun MovieMenu(
    expanded: Boolean,
    title: String,
    onDismiss: () -> Unit,
    showsCloseButton: Boolean = true,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = DesktopMenuMinWidth, max = DesktopMenuMaxWidth)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content { action ->
                    action()
                    onDismiss()
                }
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = expanded,
            onDismiss = onDismiss,
            title = title,
            contentHorizontalPadding = 0.dp
        ) { closeAnd ->
            Column(modifier = Modifier.fillMaxWidth()) {
                content(closeAnd)
                if (showsCloseButton) {
                    EmberrButtonPrimary(
                        text = stringResource(Res.string.common_close),
                        onClick = { closeAnd { } },
                        modifier = Modifier.fillMaxWidth().padding(start = MenuTextInset, end = MenuTextInset, top = 12.dp)
                    )
                }
            }
        }
    }
}

/** Shows a movie or book card's options: change it, refresh its details or delete it. */
@Composable
internal fun MovieOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onChangeTitle: (() -> Unit)?,
    onRefreshDetails: () -> Unit,
    deleteLabel: String,
    onDelete: () -> Unit,
    changeTitleLabel: String
) {
    if (!isDesktopPlatform) {
        /** Closes the menu, then runs the chosen action. */
        fun closeMenuAnd(action: () -> Unit) {
            onDismiss()
            action()
        }
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss, anchorVerticalInset = BlockOptionsMenuAnchorInset) {
            if (onChangeTitle != null) {
                EmberrMobileMenuOption(
                    label = changeTitleLabel,
                    icon = { EmberrMenuIcon(Res.drawable.search, MaterialTheme.colorScheme.onSurface) },
                    onClick = { closeMenuAnd(onChangeTitle) }
                )
            }
            EmberrMobileMenuOption(
                label = stringResource(Res.string.movie_refresh_details),
                icon = { EmberrMenuIcon(Res.drawable.refresh_cw, MaterialTheme.colorScheme.onSurface) },
                onClick = { closeMenuAnd(onRefreshDetails) }
            )
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(
                label = deleteLabel,
                icon = { EmberrMenuIcon(Res.drawable.trash, MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeMenuAnd(onDelete) }
            )
        }
        return
    }
    MovieMenu(expanded = expanded, title = title, onDismiss = onDismiss) { closeAnd ->
        if (onChangeTitle != null) {
            MovieMenuOption(label = changeTitleLabel, icon = Res.drawable.search, onClick = { closeAnd(onChangeTitle) })
        }
        MovieMenuOption(label = stringResource(Res.string.movie_refresh_details), icon = Res.drawable.refresh_cw, onClick = { closeAnd(onRefreshDetails) })
        MovieMenuOption(
            label = deleteLabel,
            icon = Res.drawable.trash,
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeAnd(onDelete) }
        )
    }
}

internal val BlockOptionsMenuAnchorInset = 11.dp

@Composable
internal fun MovieMenuLayer(
    title: String,
    anchor: @Composable (openLayer: () -> Unit) -> Unit,
    showsCloseButton: Boolean = true,
    anchorIsMenuRow: Boolean = true,
    content: @Composable ColumnScope.(closeLayerAnd: (() -> Unit) -> Unit) -> Unit
) {
    EmberrDesktopSubmenu(
        opensOnHover = anchorIsMenuRow,
        menuWidthEstimate = DesktopMenuMaxWidth,
        anchor = { openLayer, _ -> anchor(openLayer) }
    ) { isOpen, closeLayer ->
        MovieMenu(
            expanded = isOpen,
            title = title,
            onDismiss = closeLayer,
            showsCloseButton = showsCloseButton,
            content = content
        )
    }
}

@Composable
internal fun MovieMenuContent(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = MenuContentInset), content = content)
}

@Composable
internal fun MovieMenuButtons(cancelText: String, onCancel: () -> Unit, confirmText: String, onConfirm: () -> Unit) {
    MovieMenuContent {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = cancelText, onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = confirmText, onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun MovieMenuOption(
    label: String,
    onClick: () -> Unit,
    isSelected: Boolean? = null,
    icon: DrawableResource? = null,
    labelColor: Color? = null,
    trailingText: String? = null
) {
    val trailingContent: (@Composable () -> Unit)? = trailingText?.let {
        {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
    val iconContent: (@Composable () -> Unit)? = icon?.let {
        {
            Icon(
                painter = painterResource(it),
                contentDescription = null,
                tint = labelColor ?: MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
    when {
        isDesktopPlatform -> EmberrDesktopMenuOption(
            label = label,
            onClick = onClick,
            isSelected = isSelected == true,
            icon = iconContent,
            trailing = trailingContent,
            labelColor = labelColor
        )
        isSelected != null -> EmberrBottomSheetOption(
            label = label,
            onClick = onClick,
            isSelected = isSelected,
            icon = iconContent,
            trailing = trailingContent,
            labelColor = labelColor
        )
        else -> MovieSheetActionRow(label = label, onClick = onClick, icon = iconContent, labelColor = labelColor, trailing = trailingContent)
    }
}

@Composable
private fun MovieSheetActionRow(
    label: String,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)?,
    labelColor: Color?,
    trailing: (@Composable () -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MenuTextInset, vertical = SheetActionRowSpacing)
            .heightIn(min = 48.dp)
            .clip(SheetActionRowShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(SheetActionRowIconGap))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

/** A small faded title above a group of menu rows: the shared desktop menu heading, or the phone's own. */
@Composable
internal fun MovieMenuSectionLabel(text: String) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuSectionHeading(text)
        return
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = MenuTextInset, end = MenuTextInset, top = PhoneSectionLabelTopPadding, bottom = PhoneSectionLabelBottomPadding)
    )
}

/** A line between groups of menu rows: the shared desktop menu divider, or the phone's own. */
@Composable
internal fun MovieMenuDivider() {
    if (isDesktopPlatform) {
        EmberrDesktopMenuDivider()
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = MenuTextInset, vertical = 8.dp),
        thickness = 0.5.dp,
        color = emberrBorderColor
    )
}
