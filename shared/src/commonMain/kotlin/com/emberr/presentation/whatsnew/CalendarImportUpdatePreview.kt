package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.SettingsActionRow
import com.emberr.presentation.settings.SettingsDivider
import com.emberr.presentation.settings.SettingsGroup
import com.emberr.presentation.settings.importer.ImportChooseBox
import com.emberr.presentation.settings.importer.ImportChoosePrompt
import com.emberr.presentation.settings.importer.ImportOutcomeMessage
import com.emberr.presentation.settings.importer.ImportPickedSummary
import com.emberr.presentation.settings.importer.ImportReadingMessage
import com.emberr.presentation.settings.importer.ImportSheetContentPadding
import com.emberr.presentation.settings.importer.ImportStartButtons
import com.emberr.presentation.settings.importer.ImportWorkingMessage
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.SelectedOptionBackground
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.import_calendar
import emberr.shared.generated.resources.import_calendar_added_events
import emberr.shared.generated.resources.import_calendar_category_line
import emberr.shared.generated.resources.import_calendar_choose_different_file
import emberr.shared.generated.resources.import_calendar_choose_file
import emberr.shared.generated.resources.import_calendar_choose_file_hint
import emberr.shared.generated.resources.import_calendar_download
import emberr.shared.generated.resources.import_calendar_event_count
import emberr.shared.generated.resources.import_calendar_finished
import emberr.shared.generated.resources.import_calendar_importing
import emberr.shared.generated.resources.import_calendar_link_placeholder
import emberr.shared.generated.resources.import_calendar_reading
import emberr.shared.generated.resources.import_calendar_subtitle
import emberr.shared.generated.resources.import_from
import emberr.shared.generated.resources.import_text_and_markdown
import emberr.shared.generated.resources.import_text_and_markdown_subtitle
import emberr.shared.generated.resources.whatsnew_preview_calendar_import_category
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val DesktopSheetShape = RoundedCornerShape(22.dp)
private val PhoneSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val DesktopSettingsWidth = 380.dp
private val DesktopSheetWidth = 440.dp
private const val PICKED_CALENDAR_FILE_NAME = "family.ics"
private const val PICKED_CALENDAR_EVENT_COUNT = 48

private enum class CalendarImportStep { CHOOSING, READING, READY, IMPORTING, FINISHED }

@Composable
internal fun CalendarImportUpdatePreview() {
    var isCalendarRowPressed by remember { mutableStateOf(false) }
    var isSheetShown by remember { mutableStateOf(false) }
    var importStep by remember { mutableStateOf(CalendarImportStep.CHOOSING) }

    LaunchedEffect(Unit) {
        while (true) {
            importStep = CalendarImportStep.CHOOSING
            delay(1000.milliseconds)
            isCalendarRowPressed = true
            delay(250.milliseconds)
            isSheetShown = true
            isCalendarRowPressed = false
            delay(1500.milliseconds)
            importStep = CalendarImportStep.READING
            delay(900.milliseconds)
            importStep = CalendarImportStep.READY
            delay(1900.milliseconds)
            importStep = CalendarImportStep.IMPORTING
            delay(1000.milliseconds)
            importStep = CalendarImportStep.FINISHED
            delay(2400.milliseconds)
            isSheetShown = false
            delay(700.milliseconds)
        }
    }

    UpdatePreviewFrame {
        Box(modifier = Modifier.fillMaxSize().focusProperties { canFocus = false }) {
            if (isDesktopPlatform) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(DesktopSettingsWidth)) {
                        ImportSourcesGroup(isCalendarRowPressed = isCalendarRowPressed)
                    }
                    Box(modifier = Modifier.width(DesktopSheetWidth)) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSheetShown,
                            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.97f),
                            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.97f)
                        ) {
                            CalendarImportSheetCopy(
                                importStep = importStep,
                                modifier = Modifier
                                    .customEmberrShadow(DesktopSheetShape)
                                    .clip(DesktopSheetShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .emberrBorder(DesktopSheetShape, color = emberrSoftBorderColor)
                            )
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
                    ImportSourcesGroup(isCalendarRowPressed = isCalendarRowPressed)
                }
                AnimatedVisibility(
                    visible = isSheetShown,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(220)),
                    modifier = Modifier.matchParentSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
                }
                AnimatedVisibility(
                    visible = isSheetShown,
                    enter = slideInVertically(tween(260)) { fullHeight -> fullHeight },
                    exit = slideOutVertically(tween(220)) { fullHeight -> fullHeight },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    CalendarImportSheetCopy(
                        importStep = importStep,
                        modifier = Modifier
                            .clip(PhoneSheetShape)
                            .background(phoneSheetColor())
                            .emberrBorder(PhoneSheetShape, color = emberrSoftBorderColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportSourcesGroup(isCalendarRowPressed: Boolean) {
    SettingsGroup(title = stringResource(Res.string.import_from), topPadding = 0.dp) {
        SettingsActionRow(
            icon = painterResource(Res.drawable.file_text),
            title = stringResource(Res.string.import_text_and_markdown),
            subtitle = stringResource(Res.string.import_text_and_markdown_subtitle),
            onClick = {}
        )
        SettingsDivider()
        Box(modifier = Modifier.background(if (isCalendarRowPressed) SelectedOptionBackground else Color.Transparent)) {
            SettingsActionRow(
                icon = painterResource(Res.drawable.calendar),
                title = stringResource(Res.string.import_calendar),
                subtitle = stringResource(Res.string.import_calendar_subtitle),
                onClick = {}
            )
        }
    }
}

@Composable
private fun CalendarImportSheetCopy(importStep: CalendarImportStep, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(
                start = ImportSheetContentPadding,
                end = ImportSheetContentPadding,
                top = 28.dp,
                bottom = if (isDesktopPlatform) 16.dp else 20.dp
            )
        ) {
            Text(
                text = stringResource(Res.string.import_calendar),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(Res.string.import_calendar_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        AnimatedContent(
            targetState = importStep.isBeforeImport(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) }
        ) { isBeforeImport ->
            if (isBeforeImport) {
                CalendarChoicesCopy(importStep = importStep)
            } else if (importStep == CalendarImportStep.IMPORTING) {
                ImportWorkingMessage(stringResource(Res.string.import_calendar_importing))
            } else {
                ImportOutcomeMessage(
                    title = stringResource(Res.string.import_calendar_finished),
                    detailLines = listOf(
                        pluralStringResource(Res.plurals.import_calendar_added_events, PICKED_CALENDAR_EVENT_COUNT, PICKED_CALENDAR_EVENT_COUNT)
                    ),
                    errorLine = null,
                    onDoneClick = {}
                )
            }
        }
    }
}

private fun CalendarImportStep.isBeforeImport(): Boolean =
    this == CalendarImportStep.CHOOSING || this == CalendarImportStep.READING || this == CalendarImportStep.READY

@Composable
private fun CalendarChoicesCopy(importStep: CalendarImportStep) {
    Column {
        ImportChooseBox(
            isClickable = false,
            onClick = {},
            onFilesDropped = {},
            modifier = Modifier.padding(horizontal = ImportSheetContentPadding)
        ) {
            when (importStep) {
                CalendarImportStep.READING -> ImportReadingMessage(stringResource(Res.string.import_calendar_reading))
                CalendarImportStep.READY -> ImportPickedSummary(
                    pickedLabel = PICKED_CALENDAR_FILE_NAME,
                    countsLine = pluralStringResource(Res.plurals.import_calendar_event_count, PICKED_CALENDAR_EVENT_COUNT, PICKED_CALENDAR_EVENT_COUNT),
                    extraLines = listOf(
                        stringResource(
                            Res.string.import_calendar_category_line,
                            stringResource(Res.string.whatsnew_preview_calendar_import_category)
                        )
                    ),
                    changeHint = stringResource(Res.string.import_calendar_choose_different_file)
                )
                else -> ImportChoosePrompt(
                    title = stringResource(Res.string.import_calendar_choose_file),
                    hint = stringResource(Res.string.import_calendar_choose_file_hint)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = ImportSheetContentPadding, end = ImportSheetContentPadding, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmberrTextField(
                value = "",
                onValueChange = {},
                placeholder = stringResource(Res.string.import_calendar_link_placeholder),
                modifier = Modifier.weight(1f)
            )
            EmberrButtonSecondary(
                text = stringResource(Res.string.import_calendar_download),
                onClick = {},
                enabled = false
            )
        }
        ImportStartButtons(
            isImportEnabled = importStep == CalendarImportStep.READY,
            onImportClick = {},
            onCloseClick = {}
        )
    }
}

@Composable
private fun phoneSheetColor(): Color =
    if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background
