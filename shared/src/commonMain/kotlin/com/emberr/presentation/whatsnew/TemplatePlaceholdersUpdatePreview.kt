package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.template.TemplatePlaceholder
import com.emberr.domain.template.templatePlaceholderValuesNow
import com.emberr.domain.template.withTemplatePlaceholdersFilled
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrBorderWidth
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.presentation.shared.editor.slash.filteredSlashMenuSections
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.presentation.shared.editor.toolbar.MenuDragHandle
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_current_weekday
import emberr.shared.generated.resources.editor_template_placeholder_hint
import emberr.shared.generated.resources.whatsnew_preview_template_plan
import emberr.shared.generated.resources.whatsnew_preview_template_started
import emberr.shared.generated.resources.whatsnew_preview_template_title
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.stringResource

private val TemplateTypingDelay = 150.milliseconds
private val DesktopSlashPopupShape = RoundedCornerShape(18.dp)
private val DesktopSlashPopupWidth = 290.dp
private val DesktopSlashPopupMaxHeight = 190.dp
private val MobileSlashListMaxHeight = 130.dp
private val SlashPopupGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private val NoteCreatedFade = tween<Float>(450)
private const val SLASH_QUERY_LENGTH = 4

@Composable
internal fun TemplatePlaceholdersUpdatePreview() {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val slashMenuLabels = rememberSlashMenuLabels()
    val weekdayLabel = slashMenuLabels[Res.string.editor_current_weekday]
    val slashQuery = remember(weekdayLabel) { weekdayLabel.take(SLASH_QUERY_LENGTH).lowercase() }
    val templateTitle = stringResource(Res.string.whatsnew_preview_template_title)
    val templateStartedLine = stringResource(Res.string.whatsnew_preview_template_started)
    val templatePlanLine = stringResource(Res.string.whatsnew_preview_template_plan)
    val textBeforeWeekday = templatePlanLine.substringBefore(TemplatePlaceholder.WEEKDAY.text)
    val textAfterWeekday = templatePlanLine.substringAfter(TemplatePlaceholder.WEEKDAY.text, missingDelimiterValue = "")
    val filledValues = remember(usesTwentyFourHourClock) { templatePlaceholderValuesNow(usesTwentyFourHourClock) }

    var typedPlanLine by remember { mutableStateOf("") }
    var isNoteCreated by remember { mutableStateOf(false) }
    var pickedMenuIndex by remember { mutableIntStateOf(-1) }
    var pressedKey by remember { mutableStateOf("Enter") }
    var isKeyShown by remember { mutableStateOf(false) }

    val slashIndex = typedPlanLine.lastIndexOf('/')
    val isMenuOpen = slashIndex != -1
    val shownQuery = if (isMenuOpen) typedPlanLine.substring(slashIndex + 1) else ""

    val menuSections = remember(shownQuery, usesTwentyFourHourClock, slashMenuLabels) {
        filteredSlashMenuSections(
            labels = slashMenuLabels,
            query = shownQuery,
            onChangeBlockType = {},
            onToggleFormat = {},
            onAdjustIndentation = {},
            onSetAlignment = {},
            onInsertMediaBlock = {},
            onInsertText = { insertedText -> typedPlanLine += insertedText },
            usesTwentyFourHourClock = usesTwentyFourHourClock,
            insertsTemplatePlaceholders = true
        )
    }
    val weekdayMenuIndex = menuSections.flatMap { it.items }.indexOfFirst { it.label == weekdayLabel }
    val latestMenuSections by rememberUpdatedState(menuSections)
    val latestWeekdayMenuIndex by rememberUpdatedState(weekdayMenuIndex)
    val shownMenuIndex = when {
        pickedMenuIndex != -1 -> pickedMenuIndex
        isDesktopPlatform -> 0
        else -> -1
    }

    LaunchedEffect(Unit) {
        suspend fun typeSlowly(addedText: String) {
            addedText.forEach { character ->
                typedPlanLine += character
                delay(TemplateTypingDelay)
            }
        }

        suspend fun pressKey(key: String) {
            pressedKey = key
            isKeyShown = true
            delay(220.milliseconds)
            isKeyShown = false
            delay(260.milliseconds)
        }

        while (true) {
            isNoteCreated = false
            typedPlanLine = ""
            pickedMenuIndex = -1
            delay(900.milliseconds)
            typeSlowly(textBeforeWeekday)
            delay(300.milliseconds)
            typeSlowly("/")
            delay(500.milliseconds)
            typeSlowly(slashQuery)
            delay(600.milliseconds)
            val weekdayIndex = latestWeekdayMenuIndex.coerceAtLeast(0)
            if (isDesktopPlatform) {
                for (index in 1..weekdayIndex) {
                    pickedMenuIndex = index
                    pressKey("↓")
                }
                delay(300.milliseconds)
                pressKey("Enter")
            } else {
                pickedMenuIndex = weekdayIndex
                delay(450.milliseconds)
            }
            val weekdayMenuItem = latestMenuSections.flatMap { it.items }.firstOrNull { it.label == weekdayLabel }
            typedPlanLine = typedPlanLine.substringBeforeLast('/')
            pickedMenuIndex = -1
            if (weekdayMenuItem != null) weekdayMenuItem.action() else typedPlanLine += TemplatePlaceholder.WEEKDAY.text
            typeSlowly(textAfterWeekday)
            delay(1400.milliseconds)
            isNoteCreated = true
            delay(3200.milliseconds)
        }
    }

    UpdatePreviewFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = UpdatePreviewNoteTopPadding)
        ) {
            UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(if (isDesktopPlatform) 18.dp else 12.dp))
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                Crossfade(targetState = isNoteCreated, animationSpec = NoteCreatedFade) { noteCreated ->
                    Text(
                        text = if (noteCreated) templateTitle.withTemplatePlaceholdersFilled(filledValues) else templateTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                AnimatedVisibility(
                    visible = !isNoteCreated,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Text(
                        text = stringResource(Res.string.editor_template_placeholder_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Crossfade(targetState = isNoteCreated, animationSpec = NoteCreatedFade) { noteCreated ->
                    Text(
                        text = if (noteCreated) templateStartedLine.withTemplatePlaceholdersFilled(filledValues) else templateStartedLine,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Crossfade(targetState = isNoteCreated, animationSpec = NoteCreatedFade) { noteCreated ->
                    if (noteCreated) {
                        Text(
                            text = typedPlanLine.withTemplatePlaceholdersFilled(filledValues),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    } else {
                        TypedLineWithSlashMenu(
                            typedText = typedPlanLine,
                            isMenuOpen = isMenuOpen,
                            menuSections = menuSections,
                            selectedMenuIndex = shownMenuIndex
                        )
                    }
                }
            }
        }
        if (isDesktopPlatform) {
            UpdatePreviewKeyCaps(
                keys = listOf(pressedKey),
                isShown = isKeyShown,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        } else {
            AnimatedVisibility(
                visible = !isNoteCreated,
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(300)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isMenuOpen) {
                        MobileSlashMenuCopy(
                            menuSections = menuSections,
                            selectedMenuIndex = shownMenuIndex,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                        )
                    } else {
                        UpdatePreviewKeyboardToolbar(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp))
                    }
                    UpdatePreviewKeyboard()
                }
            }
        }
    }
}

@Composable
private fun TypedLineWithSlashMenu(
    typedText: String,
    isMenuOpen: Boolean,
    menuSections: List<SlashMenuSectionData>,
    selectedMenuIndex: Int
) {
    val slashIndex = typedText.lastIndexOf('/')
    val textBeforeSlash = if (slashIndex == -1) typedText else typedText.substring(0, slashIndex)
    val textFromSlash = if (slashIndex == -1) "" else typedText.substring(slashIndex)
    var slashStartPx by remember { mutableIntStateOf(0) }
    var typedLineHeightPx by remember { mutableIntStateOf(0) }

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.onSizeChanged { size -> typedLineHeightPx = size.height }
        ) {
            Text(
                text = textBeforeSlash,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.onSizeChanged { size -> slashStartPx = size.width }
            )
            Text(
                text = textFromSlash,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            UpdatePreviewCaret(height = 22.dp)
        }
        if (isDesktopPlatform) {
            DesktopSlashPopupCopy(
                isMenuOpen = isMenuOpen,
                menuSections = menuSections,
                selectedMenuIndex = selectedMenuIndex,
                modifier = Modifier.layout { measurable, constraints ->
                    val popup = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity))
                    layout(0, 0) { popup.place(slashStartPx, typedLineHeightPx + 4.dp.roundToPx()) }
                }
            )
        }
    }
}

@Composable
private fun DesktopSlashPopupCopy(
    isMenuOpen: Boolean,
    menuSections: List<SlashMenuSectionData>,
    selectedMenuIndex: Int,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isMenuOpen,
        enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.96f, transformOrigin = SlashPopupGrowsFromTopStart),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f, transformOrigin = SlashPopupGrowsFromTopStart),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .width(DesktopSlashPopupWidth)
                .customEmberrShadow(DesktopSlashPopupShape)
                .clip(DesktopSlashPopupShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(emberrBorderWidth, emberrSoftBorderColor, DesktopSlashPopupShape)
                .padding(horizontal = 6.dp)
        ) {
            SlashMenuList(sections = menuSections, selectedIndex = selectedMenuIndex, maxHeight = DesktopSlashPopupMaxHeight)
        }
    }
}

@Composable
private fun MobileSlashMenuCopy(
    menuSections: List<SlashMenuSectionData>,
    selectedMenuIndex: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .emberrBorder(UpdatePreviewToolbarShape)
            .customEmberrShadow(UpdatePreviewToolbarShape)
            .clip(UpdatePreviewToolbarShape)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        MenuDragHandle(onClose = {}, modifier = Modifier.align(Alignment.TopCenter).zIndex(1f))
        SlashMenuList(sections = menuSections, selectedIndex = selectedMenuIndex, maxHeight = MobileSlashListMaxHeight)
    }
}
