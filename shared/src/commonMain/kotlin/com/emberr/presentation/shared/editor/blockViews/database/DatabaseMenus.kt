// The database block's menus: a desktop dropdown or phone sheet, with their shared rows, labels, dividers and buttons.
@file:OptIn(ExperimentalFoundationApi::class)

package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.isInsideMobileMenu
import com.emberr.presentation.shared.components.sheets.SheetBringIntoViewSpec
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.file_text
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_close
import org.jetbrains.compose.resources.stringResource

internal val DesktopDatabaseMenuMinWidth = 240.dp
internal val DesktopDatabaseMenuMaxWidth = 300.dp
private val SheetOptionVerticalPadding = 10.dp
private val SheetActionRowShape = RoundedCornerShape(12.dp)
private val SheetActionRowSpacing = 2.dp
private val SheetActionRowIconGap = 12.dp

internal val DatabaseMenuRowInset: Dp
    get() = if (isDesktopPlatform) 8.dp else 20.dp

internal val DatabaseMenuTextInset: Dp = 20.dp
private val DatabaseMenuLabelBottomPadding: Dp = 4.dp
internal val DatabaseMenuLastLabelBottomPadding: Dp = 14.dp

internal fun DatabaseBlock.iconOf(column: DatabaseColumnTarget): DrawableResource = when (column) {
    DatabaseColumnTarget.NotesTitle -> Res.drawable.file_text
    is DatabaseColumnTarget.Property -> column.propertyType.iconResource()
    is DatabaseColumnTarget.CustomProperty -> (valueTypeOf(column) ?: PropertyValueType.TEXT).iconResource()
}

/** A database block menu: a dropdown on desktop and a titled bottom sheet on phones. */
@Composable
internal fun DatabaseMenu(
    expanded: Boolean,
    title: String,
    onDismiss: () -> Unit,
    desktopWidth: Dp? = null,
    showsCloseButton: Boolean = true,
    hasSearchBar: Boolean = false,
    mobileHeaderAction: EmberrBottomSheetAction? = null,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = if (desktopWidth == null) {
                Modifier.widthIn(min = DesktopDatabaseMenuMinWidth, max = DesktopDatabaseMenuMaxWidth)
            } else {
                Modifier.width(desktopWidth)
            }
        ) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides SheetBringIntoViewSpec) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    content { action ->
                        action()
                        onDismiss()
                    }
                }
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = expanded,
            onDismiss = onDismiss,
            title = title,
            headerAction = mobileHeaderAction,
            contentHorizontalPadding = 0.dp,
            scrollsContent = !hasSearchBar
        ) { closeAnd ->
            if (hasSearchBar) {
                content(closeAnd)
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    content(closeAnd)
                    if (showsCloseButton) {
                        DatabaseMenuContent {
                            EmberrButtonPrimary(
                                text = stringResource(Res.string.common_close),
                                onClick = { closeAnd { } },
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Opens an actions menu with [openMenu]: on desktop once the keyboard has closed, on phones straight away. */
internal fun openActionsMenu(runAfterKeyboardCloses: (() -> Unit) -> Unit, openMenu: () -> Unit) {
    if (isDesktopPlatform) {
        runAfterKeyboardCloses(openMenu)
    } else {
        openMenu()
    }
}

@Composable
internal fun DatabaseActionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    if (isDesktopPlatform) {
        DatabaseMenu(expanded = expanded, title = title, onDismiss = onDismiss, content = content)
        return
    }
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        content { action ->
            onDismiss()
            action()
        }
    }
}

@Composable
internal fun DatabaseMenuLayer(
    title: String,
    anchor: @Composable (openLayer: () -> Unit) -> Unit,
    desktopWidth: Dp? = null,
    showsCloseButton: Boolean = true,
    anchorIsMenuRow: Boolean = true,
    hasSearchBar: Boolean = false,
    mobileHeaderAction: EmberrBottomSheetAction? = null,
    content: @Composable ColumnScope.(closeLayerAnd: (() -> Unit) -> Unit) -> Unit
) {
    EmberrDesktopSubmenu(
        opensOnHover = anchorIsMenuRow,
        menuWidthEstimate = desktopWidth ?: DesktopDatabaseMenuMaxWidth,
        anchor = { openLayer, _ -> anchor(openLayer) }
    ) { isOpen, closeLayer ->
        DatabaseMenu(
            expanded = isOpen,
            title = title,
            onDismiss = closeLayer,
            desktopWidth = desktopWidth,
            showsCloseButton = showsCloseButton,
            hasSearchBar = hasSearchBar,
            mobileHeaderAction = mobileHeaderAction,
            content = content
        )
    }
}

@Composable
internal fun DatabaseMenuOption(
    label: String,
    onClick: () -> Unit,
    isSelected: Boolean? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    labelColor: Color? = null
) {
    val isPartOfAnOptionList = isSelected != null
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = label,
            onClick = onClick,
            isSelected = isSelected == true,
            icon = icon,
            trailing = trailing,
            labelColor = labelColor
        )
    } else if (isInsideMobileMenu()) {
        EmberrMobileMenuOption(
            label = label,
            onClick = onClick,
            isSelected = isSelected == true,
            icon = icon,
            trailing = trailing,
            labelColor = labelColor
        )
    } else if (!isPartOfAnOptionList) {
        DatabaseSheetActionRow(label = label, onClick = onClick, icon = icon, trailing = trailing, labelColor = labelColor)
    } else {
        EmberrBottomSheetOption(
            label = label,
            onClick = onClick,
            isSelected = isSelected,
            icon = icon,
            trailing = trailing,
            outerHorizontalPadding = DatabaseMenuRowInset,
            labelColor = labelColor
        )
    }
}

@Composable
private fun DatabaseSheetActionRow(
    label: String,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
    labelColor: Color?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DatabaseMenuRowInset, vertical = SheetActionRowSpacing)
            .heightIn(min = 48.dp)
            .clip(SheetActionRowShape)
            .clickable(onClick = onClick)
            .padding(vertical = SheetOptionVerticalPadding),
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
        if (trailing != null) {
            Spacer(modifier = Modifier.width(SheetActionRowIconGap))
            trailing()
        }
    }
}

@Composable
internal fun DatabaseOptionIcon(icon: DrawableResource, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(if (isInsideMobileMenu()) 20.dp else 18.dp)
    )
}

/** A small faded title above a group of menu rows: the shared desktop menu heading, or the phone's own with [phoneBottomPadding] below it. */
@Composable
internal fun DatabaseMenuSectionLabel(text: String, phoneBottomPadding: Dp = DatabaseMenuLabelBottomPadding) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuSectionHeading(text)
        return
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = DatabaseMenuTextInset, end = DatabaseMenuTextInset, top = 8.dp, bottom = phoneBottomPadding)
    )
}

/** A line between groups of menu rows: the shared desktop menu divider, or the phone's own. */
@Composable
internal fun DatabaseMenuSectionDivider() {
    if (isDesktopPlatform) {
        EmberrDesktopMenuDivider()
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = DatabaseMenuTextInset, vertical = 8.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

@Composable
internal fun DatabaseMenuMessage(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        modifier = Modifier.padding(horizontal = DatabaseMenuTextInset, vertical = 8.dp)
    )
}

internal fun Modifier.doesNotWidenMenu(): Modifier = this.then(DoesNotWidenMenu)

private object DoesNotWidenMenu : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = 0
}

@Composable
internal fun DatabaseMenuContent(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseMenuRowInset), content = content)
}

@Composable
internal fun DatabaseMenuButtons(
    cancelText: String,
    onCancel: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit
) {
    DatabaseMenuContent {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = cancelText, onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = confirmText, onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}
