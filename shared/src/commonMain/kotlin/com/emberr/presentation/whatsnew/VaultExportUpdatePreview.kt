package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.export.MARKDOWN_ATTACHMENTS_FOLDER
import com.emberr.domain.util.export.MARKDOWN_VAULT_FILE_NAME
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrChoiceRow
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrSwitchRow
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.components_spaces_all
import emberr.shared.generated.resources.daily
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.folder
import emberr.shared.generated.resources.folder_open
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.settings_export_backup
import emberr.shared.generated.resources.settings_export_backup_calendar
import emberr.shared.generated.resources.settings_export_backup_daily_notes
import emberr.shared.generated.resources.settings_export_backup_export
import emberr.shared.generated.resources.settings_export_backup_select_spaces
import emberr.shared.generated.resources.settings_export_backup_subtitle
import emberr.shared.generated.resources.settings_export_format
import emberr.shared.generated.resources.settings_export_format_backup
import emberr.shared.generated.resources.settings_export_format_backup_subtitle
import emberr.shared.generated.resources.settings_export_format_vault
import emberr.shared.generated.resources.settings_export_format_vault_subtitle
import emberr.shared.generated.resources.whatsnew_preview_space_personal
import emberr.shared.generated.resources.whatsnew_preview_space_work
import emberr.shared.generated.resources.whatsnew_preview_vault_canvas
import emberr.shared.generated.resources.whatsnew_preview_vault_note_meeting
import emberr.shared.generated.resources.whatsnew_preview_vault_note_recipes
import emberr.shared.generated.resources.whatsnew_preview_vault_note_trip
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val DesktopExportCardShape = RoundedCornerShape(22.dp)
private val MobileExportSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val FormatMenuShape = RoundedCornerShape(18.dp)
private val VaultTreeShape = RoundedCornerShape(18.dp)
private val ExportSheetSidePadding = 20.dp
private val DesktopExportCardWidth = 420.dp
private val DesktopFormatMenuWidth = 270.dp
private val DesktopVaultTreeWidth = 300.dp
private val MobileVaultTreeWidth = 290.dp
private val ChoiceRowHeightWithGap = 52.dp
private const val SHOWN_SPACE_COUNT = 2
private const val TREE_ROW_FADE_MILLIS = 260

private class VaultTreeRow(val name: String, val depth: Int, val icon: DrawableResource)

@Composable
internal fun VaultExportUpdatePreview() {
    var isVaultChosen by remember { mutableStateOf(false) }
    var isFormatMenuOpen by remember { mutableStateOf(false) }
    var isExportPressed by remember { mutableStateOf(false) }
    var isSheetShown by remember { mutableStateOf(true) }
    var shownTreeRowCount by remember { mutableIntStateOf(0) }
    val treeRows = rememberVaultTreeRows()

    LaunchedEffect(treeRows.size) {
        while (true) {
            isVaultChosen = false
            isFormatMenuOpen = false
            isSheetShown = true
            shownTreeRowCount = 0
            delay(1300.milliseconds)
            isFormatMenuOpen = true
            delay(1100.milliseconds)
            isVaultChosen = true
            delay(600.milliseconds)
            isFormatMenuOpen = false
            delay(1300.milliseconds)
            isExportPressed = true
            delay(200.milliseconds)
            isExportPressed = false
            delay(250.milliseconds)
            if (!isDesktopPlatform) {
                isSheetShown = false
                delay(450.milliseconds)
            }
            repeat(treeRows.size) {
                shownTreeRowCount++
                delay(200.milliseconds)
            }
            delay(2600.milliseconds)
            shownTreeRowCount = 0
            delay(500.milliseconds)
        }
    }

    UpdatePreviewFrame {
        if (isDesktopPlatform) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(40.dp)
            ) {
                ExportSheetCopy(
                    isVaultChosen = isVaultChosen,
                    isFormatMenuOpen = isFormatMenuOpen,
                    isExportPressed = isExportPressed,
                    shape = DesktopExportCardShape,
                    modifier = Modifier.width(DesktopExportCardWidth)
                )
                VaultTreeCopy(rows = treeRows, shownRowCount = shownTreeRowCount, modifier = Modifier.width(DesktopVaultTreeWidth))
            }
        } else {
            AnimatedVisibility(
                visible = isSheetShown,
                enter = slideInVertically { fullHeight -> fullHeight } + fadeIn(),
                exit = slideOutVertically { fullHeight -> fullHeight } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ExportSheetCopy(
                        isVaultChosen = isVaultChosen,
                        isFormatMenuOpen = false,
                        isExportPressed = isExportPressed,
                        shape = MobileExportSheetShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FormatSheetScrim(isShown = isFormatMenuOpen, modifier = Modifier.matchParentSize())
                }
            }
            AnimatedVisibility(
                visible = isFormatMenuOpen,
                enter = slideInVertically { fullHeight -> fullHeight },
                exit = slideOutVertically { fullHeight -> fullHeight },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                MobileFormatSheetCopy(isVaultChosen = isVaultChosen)
            }
            VaultTreeCopy(
                rows = treeRows,
                shownRowCount = shownTreeRowCount,
                modifier = Modifier.align(Alignment.Center).width(MobileVaultTreeWidth)
            )
        }
    }
}

@Composable
private fun rememberVaultTreeRows(): List<VaultTreeRow> {
    val personalSpace = stringResource(Res.string.whatsnew_preview_space_personal)
    val workSpace = stringResource(Res.string.whatsnew_preview_space_work)
    val tripNote = stringResource(Res.string.whatsnew_preview_vault_note_trip)
    val recipesNote = stringResource(Res.string.whatsnew_preview_vault_note_recipes)
    val canvasNote = stringResource(Res.string.whatsnew_preview_vault_canvas)
    val meetingNote = stringResource(Res.string.whatsnew_preview_vault_note_meeting)
    return remember(personalSpace, workSpace, tripNote, recipesNote, canvasNote, meetingNote) {
        listOf(
            VaultTreeRow(MARKDOWN_VAULT_FILE_NAME, 0, Res.drawable.folder_open),
            VaultTreeRow("$personalSpace/", 1, Res.drawable.folder),
            VaultTreeRow("$tripNote.md", 2, Res.drawable.file_text),
            VaultTreeRow("$recipesNote.md", 2, Res.drawable.file_text),
            VaultTreeRow("$canvasNote.canvas", 2, Res.drawable.group),
            VaultTreeRow("$workSpace/", 1, Res.drawable.folder),
            VaultTreeRow("$meetingNote.md", 2, Res.drawable.file_text),
            VaultTreeRow("$MARKDOWN_ATTACHMENTS_FOLDER/", 1, Res.drawable.folder),
            VaultTreeRow("IMG_2041.jpg", 2, Res.drawable.image)
        )
    }
}

@Composable
private fun exportSheetColor(): Color = when {
    isDesktopPlatform -> MaterialTheme.colorScheme.surface
    LocalAppIsDark.current -> MaterialTheme.colorScheme.surface
    else -> MaterialTheme.colorScheme.background
}

@Composable
private fun ExportSheetCopy(
    isVaultChosen: Boolean,
    isFormatMenuOpen: Boolean,
    isExportPressed: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val exportButtonScale by animateFloatAsState(
        targetValue = if (isExportPressed) 0.97f else 1f,
        animationSpec = tween(150),
        label = "vault_preview_export_press"
    )
    val backupLabel = stringResource(Res.string.settings_export_format_backup)
    val vaultLabel = stringResource(Res.string.settings_export_format_vault)

    Column(
        modifier = modifier
            .clip(shape)
            .background(exportSheetColor())
            .emberrBorder(shape, color = emberrSoftBorderColor)
    ) {
        SheetHeaderCopy(
            title = stringResource(Res.string.settings_export_backup),
            subtitle = stringResource(Res.string.settings_export_backup_subtitle)
        )
        Box {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                EmberrChoiceRow(
                    label = stringResource(Res.string.settings_export_format),
                    value = if (isVaultChosen) vaultLabel else backupLabel,
                    icon = Res.drawable.file_text
                ) {}
                EmberrChoiceRow(
                    label = stringResource(Res.string.settings_export_backup_select_spaces),
                    value = pluralStringResource(Res.plurals.components_spaces_all, SHOWN_SPACE_COUNT, SHOWN_SPACE_COUNT),
                    icon = Res.drawable.folder
                ) {}
                AnimatedVisibility(visible = !isVaultChosen, enter = expandVertically(), exit = shrinkVertically()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EmberrSwitchRow(
                            label = stringResource(Res.string.settings_export_backup_daily_notes),
                            icon = Res.drawable.daily,
                            isOn = true,
                            onClick = {}
                        )
                        EmberrSwitchRow(
                            label = stringResource(Res.string.settings_export_backup_calendar),
                            icon = Res.drawable.calendar,
                            isOn = true,
                            onClick = {}
                        )
                    }
                }
                EmberrButtonPrimary(
                    text = stringResource(Res.string.settings_export_backup_export),
                    onClick = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, start = ExportSheetSidePadding, end = ExportSheetSidePadding)
                        .graphicsLayer {
                            scaleX = exportButtonScale
                            scaleY = exportButtonScale
                        }
                )
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_close),
                    onClick = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = ExportSheetSidePadding, end = ExportSheetSidePadding)
                )
            }
            DesktopFormatMenuCopy(
                isShown = isFormatMenuOpen,
                isVaultChosen = isVaultChosen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = ChoiceRowHeightWithGap + 4.dp, end = ExportSheetSidePadding)
            )
        }
    }
}

@Composable
private fun SheetHeaderCopy(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ExportSheetSidePadding,
                    end = ExportSheetSidePadding,
                    top = 28.dp,
                    bottom = if (isDesktopPlatform) 16.dp else 20.dp
                )
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (!isDesktopPlatform) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = ExportSheetSidePadding).padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
        }
    }
}

@Composable
private fun DesktopFormatMenuCopy(isShown: Boolean, isVaultChosen: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(140)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(DesktopFormatMenuWidth)
                .customEmberrShadow(FormatMenuShape)
                .clip(FormatMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(FormatMenuShape, color = emberrSoftBorderColor)
                .padding(vertical = 6.dp)
        ) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.settings_export_format_backup),
                subtitle = stringResource(Res.string.settings_export_format_backup_subtitle),
                isSelected = !isVaultChosen,
                onClick = {}
            )
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.settings_export_format_vault),
                subtitle = stringResource(Res.string.settings_export_format_vault_subtitle),
                isSelected = isVaultChosen,
                onClick = {}
            )
        }
    }
}

@Composable
private fun FormatSheetScrim(isShown: Boolean, modifier: Modifier = Modifier) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isShown) 0.32f else 0f,
        animationSpec = tween(250),
        label = "vault_preview_scrim"
    )
    Box(modifier = modifier.background(Color.Black.copy(alpha = scrimAlpha)))
}

@Composable
private fun MobileFormatSheetCopy(isVaultChosen: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MobileExportSheetShape)
            .background(exportSheetColor())
            .padding(bottom = 24.dp)
    ) {
        SheetHeaderCopy(title = stringResource(Res.string.settings_export_format))
        EmberrBottomSheetOption(
            label = stringResource(Res.string.settings_export_format_backup),
            subtitle = stringResource(Res.string.settings_export_format_backup_subtitle),
            isSelected = !isVaultChosen,
            onClick = {}
        )
        EmberrBottomSheetOption(
            label = stringResource(Res.string.settings_export_format_vault),
            subtitle = stringResource(Res.string.settings_export_format_vault_subtitle),
            isSelected = isVaultChosen,
            onClick = {}
        )
        EmberrButtonPrimary(
            text = stringResource(Res.string.common_close),
            onClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, start = ExportSheetSidePadding, end = ExportSheetSidePadding)
        )
    }
}

@Composable
private fun VaultTreeCopy(rows: List<VaultTreeRow>, shownRowCount: Int, modifier: Modifier = Modifier) {
    val cardAlpha by animateFloatAsState(
        targetValue = if (shownRowCount > 0) 1f else 0f,
        animationSpec = tween(TREE_ROW_FADE_MILLIS),
        label = "vault_preview_tree_card"
    )

    Column(
        modifier = modifier
            .alpha(cardAlpha)
            .clip(VaultTreeShape)
            .background(MaterialTheme.colorScheme.surface)
            .emberrBorder(VaultTreeShape, color = emberrSoftBorderColor)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        rows.forEachIndexed { index, row ->
            VaultTreeRowView(row = row, isShown = index < shownRowCount)
        }
    }
}

@Composable
private fun VaultTreeRowView(row: VaultTreeRow, isShown: Boolean) {
    val rowAlpha by animateFloatAsState(
        targetValue = if (isShown) 1f else 0f,
        animationSpec = tween(TREE_ROW_FADE_MILLIS),
        label = "vault_preview_tree_row"
    )
    val isRoot = row.depth == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(rowAlpha)
            .padding(start = 18.dp * row.depth),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(row.icon),
            contentDescription = null,
            tint = if (isRoot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = row.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isRoot) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
