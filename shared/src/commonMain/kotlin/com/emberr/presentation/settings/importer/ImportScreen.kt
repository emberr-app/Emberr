package com.emberr.presentation.settings.importer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.settings.SettingsActionRow
import com.emberr.presentation.settings.SettingsDivider
import com.emberr.presentation.settings.SettingsGroup
import com.emberr.presentation.settings.desktopSettingsSidePadding
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.topHeaderBarPadding
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.emberr_ghost
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.import_calendar
import emberr.shared.generated.resources.import_calendar_subtitle
import emberr.shared.generated.resources.import_from
import emberr.shared.generated.resources.import_text_and_markdown
import emberr.shared.generated.resources.import_text_and_markdown_subtitle
import emberr.shared.generated.resources.settings_import
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ImportScreen(
    onNavigateBack: () -> Unit,
    showTopBar: Boolean = true,
    viewModel: ImportViewModel = koinViewModel(),
    emberrImportViewModel: EmberrImportViewModel = koinViewModel(),
    calendarImportViewModel: CalendarImportViewModel = koinViewModel()
) {
    val spaces by viewModel.spaces.collectAsState()
    val selectedSpaceId by viewModel.selectedSpaceId.collectAsState()
    val pickedFilesState by viewModel.pickedFilesState.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()
    var showMarkdownImportSheet by rememberSaveable { mutableStateOf(false) }
    val pickedBackupState by emberrImportViewModel.pickedBackupState.collectAsState()
    val emberrImportProgress by emberrImportViewModel.importProgress.collectAsState()
    var showEmberrImportSheet by rememberSaveable { mutableStateOf(false) }
    val pickedCalendarState by calendarImportViewModel.pickedCalendarState.collectAsState()
    val calendarImportProgress by calendarImportViewModel.importProgress.collectAsState()
    var showCalendarImportSheet by rememberSaveable { mutableStateOf(false) }

    val hazeState = remember { HazeState() }
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sidePadding = desktopSettingsSidePadding(maxWidth)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(
                start = sidePadding,
                top = topBarHeightDp + 8.dp,
                end = sidePadding,
                bottom = 48.dp
            )
        ) {
            item(key = "import_sources") {
                SettingsGroup(title = stringResource(Res.string.import_from)) {
                    SettingsActionRow(
                        icon = painterResource(Res.drawable.file_text),
                        title = stringResource(Res.string.import_text_and_markdown),
                        subtitle = stringResource(Res.string.import_text_and_markdown_subtitle),
                        onClick = {
                            viewModel.prepareMarkdownImport()
                            showMarkdownImportSheet = true
                        }
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = painterResource(Res.drawable.calendar),
                        title = stringResource(Res.string.import_calendar),
                        subtitle = stringResource(Res.string.import_calendar_subtitle),
                        onClick = { showCalendarImportSheet = true }
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = painterResource(Res.drawable.emberr_ghost),
                        title = "Emberr",
                        onClick = { showEmberrImportSheet = true }
                    )
                }
            }
        }

        if (showTopBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(10f)
                    .onGloballyPositioned { coordinates -> topBarHeightPx = coordinates.size.height.toFloat() }
            ) {
                EmberrTopHeaderBar(
                    title = stringResource(Res.string.settings_import),
                    hazeState = hazeState,
                    contentPadding = topHeaderBarPadding(bottom = 16.dp),
                    backTooltip = stringResource(Res.string.common_back),
                    onBackClick = onNavigateBack
                )
            }
        }
    }

    if (showMarkdownImportSheet) {
        MarkdownImportSheet(
            spaces = spaces,
            selectedSpaceId = selectedSpaceId,
            pickedFilesState = pickedFilesState,
            importProgress = importProgress,
            onFilesPicked = viewModel::readPickedFiles,
            onFolderPicked = viewModel::readPickedFolder,
            onSpaceSelected = viewModel::selectSpace,
            onImportClick = viewModel::startImport,
            onStopClick = viewModel::stopImport,
            onDismiss = {
                showMarkdownImportSheet = false
                viewModel.closeMarkdownImport()
            }
        )
    }

    if (showCalendarImportSheet) {
        CalendarImportSheet(
            pickedCalendarState = pickedCalendarState,
            importProgress = calendarImportProgress,
            onFilePicked = calendarImportViewModel::readCalendarFile,
            onLinkEntered = calendarImportViewModel::readCalendarLink,
            onImportClick = calendarImportViewModel::startImport,
            onBringBackDeletedClick = calendarImportViewModel::bringBackDeletedEvents,
            onDismiss = {
                showCalendarImportSheet = false
                calendarImportViewModel.closeCalendarImport()
            }
        )
    }

    if (showEmberrImportSheet) {
        EmberrImportSheet(
            pickedBackupState = pickedBackupState,
            importProgress = emberrImportProgress,
            onFilePicked = emberrImportViewModel::readBackupFile,
            onImportClick = emberrImportViewModel::startImport,
            onStopClick = emberrImportViewModel::stopImport,
            onDismiss = {
                showEmberrImportSheet = false
                emberrImportViewModel.closeEmberrImport()
            }
        )
    }
}
