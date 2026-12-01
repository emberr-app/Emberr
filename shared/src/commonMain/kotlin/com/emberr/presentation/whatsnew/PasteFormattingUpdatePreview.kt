package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.model.defaultHighlightColorName
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.noteHighlightColorFor
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_copy
import emberr.shared.generated.resources.editor_paste
import emberr.shared.generated.resources.editor_select_all
import emberr.shared.generated.resources.whatsnew_preview_paste_bold_sentence
import emberr.shared.generated.resources.whatsnew_preview_paste_bullet_snacks
import emberr.shared.generated.resources.whatsnew_preview_paste_bullet_tickets
import emberr.shared.generated.resources.whatsnew_preview_paste_heading
import emberr.shared.generated.resources.whatsnew_preview_paste_italic_sentence
import emberr.shared.generated.resources.whatsnew_preview_paste_note_title
import emberr.shared.generated.resources.whatsnew_preview_paste_table_alex
import emberr.shared.generated.resources.whatsnew_preview_paste_table_item
import emberr.shared.generated.resources.whatsnew_preview_paste_table_sam
import emberr.shared.generated.resources.whatsnew_preview_paste_table_snacks
import emberr.shared.generated.resources.whatsnew_preview_paste_table_tickets
import emberr.shared.generated.resources.whatsnew_preview_paste_table_who
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val SourceCardShape = RoundedCornerShape(16.dp)
private val AddressPillShape = RoundedCornerShape(50)
private val TextMenuShape = RoundedCornerShape(50)
private val PastedTableLineWidth = 0.8.dp
private val SourceTableLineColorAlpha = 0.35f
private val SelectionAlpha = 0.16f
private const val PREVIEW_ADDRESS = "example.com/trip"

private val TripTableCells = listOf(
    listOf(Res.string.whatsnew_preview_paste_table_item, Res.string.whatsnew_preview_paste_table_who),
    listOf(Res.string.whatsnew_preview_paste_table_tickets, Res.string.whatsnew_preview_paste_table_sam),
    listOf(Res.string.whatsnew_preview_paste_table_snacks, Res.string.whatsnew_preview_paste_table_alex)
)

private enum class PasteFormattingStep { SHOWING_SOURCE, SELECTING_SOURCE, PASTING, PASTED }

private class TripContentLook(
    val fontFamily: FontFamily,
    val headingSize: TextUnit,
    val bodySize: TextUnit,
    val tableCellHeight: Dp,
    val tableLineColor: Color
)

@Composable
internal fun PasteFormattingUpdatePreview() {
    var step by remember { mutableStateOf(PasteFormattingStep.SHOWING_SOURCE) }
    var shownKeys by remember { mutableStateOf(listOf("Ctrl", "C")) }
    var areKeysShown by remember { mutableStateOf(false) }
    var isMenuItemPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            step = PasteFormattingStep.SHOWING_SOURCE
            delay(1200.milliseconds)
            step = PasteFormattingStep.SELECTING_SOURCE
            delay(800.milliseconds)
            shownKeys = listOf("Ctrl", "C")
            areKeysShown = true
            isMenuItemPressed = true
            delay(450.milliseconds)
            areKeysShown = false
            isMenuItemPressed = false
            delay(650.milliseconds)
            step = PasteFormattingStep.PASTING
            delay(1000.milliseconds)
            shownKeys = listOf("Ctrl", "V")
            areKeysShown = true
            isMenuItemPressed = true
            delay(400.milliseconds)
            step = PasteFormattingStep.PASTED
            areKeysShown = false
            isMenuItemPressed = false
            delay(3800.milliseconds)
        }
    }

    UpdatePreviewFrame {
        if (isDesktopPlatform) {
            DesktopPasteFormattingScene(step)
            UpdatePreviewKeyCaps(
                keys = shownKeys,
                isShown = areKeysShown,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        } else {
            MobilePasteFormattingScene(step, isMenuItemPressed)
        }
    }
}

@Composable
private fun DesktopPasteFormattingScene(step: PasteFormattingStep) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(36.dp)
    ) {
        SourcePageCard(
            isSelected = step == PasteFormattingStep.SELECTING_SOURCE || step == PasteFormattingStep.PASTING,
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        PastingNote(
            isPasted = step == PasteFormattingStep.PASTED,
            modifier = Modifier.weight(1.1f).fillMaxHeight().padding(top = 8.dp)
        )
    }
}

@Composable
private fun MobilePasteFormattingScene(step: PasteFormattingStep, isMenuItemPressed: Boolean) {
    val isInSourceApp = step == PasteFormattingStep.SHOWING_SOURCE || step == PasteFormattingStep.SELECTING_SOURCE

    Crossfade(targetState = isInSourceApp, animationSpec = tween(350), label = "paste_preview_app") { showsSourceApp ->
        if (showsSourceApp) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                SourcePageCard(
                    isSelected = step == PasteFormattingStep.SELECTING_SOURCE,
                    modifier = Modifier.fillMaxSize()
                )
                PasteUpdatePreviewTextMenu(
                    labels = listOf(Res.string.editor_copy, Res.string.editor_select_all),
                    pressedLabel = if (isMenuItemPressed) Res.string.editor_copy else null,
                    isShown = step == PasteFormattingStep.SELECTING_SOURCE,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(top = UpdatePreviewNoteTopPadding)) {
                UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(modifier = Modifier.height(14.dp))
                Box {
                    PastingNote(
                        isPasted = step == PasteFormattingStep.PASTED,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    )
                    PasteUpdatePreviewTextMenu(
                        labels = listOf(Res.string.editor_paste, Res.string.editor_select_all),
                        pressedLabel = if (isMenuItemPressed) Res.string.editor_paste else null,
                        isShown = step == PasteFormattingStep.PASTING,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SourcePageCard(isSelected: Boolean, modifier: Modifier = Modifier) {
    val selectionColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = SelectionAlpha) else Color.Transparent,
        animationSpec = tween(250),
        label = "paste_preview_selection"
    )
    val sourceLook = TripContentLook(
        fontFamily = FontFamily.Serif,
        headingSize = if (isDesktopPlatform) 24.sp else 20.sp,
        bodySize = 15.sp,
        tableCellHeight = if (isDesktopPlatform) 32.dp else 30.dp,
        tableLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SourceTableLineColorAlpha)
    )

    Column(
        modifier = modifier
            .clip(SourceCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .emberrBorder(SourceCardShape)
    ) {
        SourcePageAddressBar()
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            TripPlanContent(
                look = sourceLook,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(selectionColor)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun SourcePageAddressBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = PREVIEW_ADDRESS,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .clip(AddressPillShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PastingNote(isPasted: Boolean, modifier: Modifier = Modifier) {
    val emberrLook = TripContentLook(
        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily ?: FontFamily.Default,
        headingSize = if (isDesktopPlatform) 24.sp else 20.sp,
        bodySize = MaterialTheme.typography.bodyLarge.fontSize,
        tableCellHeight = if (isDesktopPlatform) 34.dp else 32.dp,
        tableLineColor = tableGridLineColor
    )

    Column(modifier = modifier.padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(Res.string.whatsnew_preview_paste_note_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        AnimatedVisibility(
            visible = !isPasted,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150))
        ) {
            UpdatePreviewCaret(height = 22.dp)
        }
        AnimatedVisibility(
            visible = isPasted,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(200))
        ) {
            TripPlanContent(look = emberrLook)
        }
    }
}

@Composable
private fun TripPlanContent(look: TripContentLook, modifier: Modifier = Modifier) {
    val isDarkTheme = LocalAppIsDark.current
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(Res.string.whatsnew_preview_paste_heading),
            fontFamily = look.fontFamily,
            fontSize = look.headingSize,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        val boldSentence = stringResource(Res.string.whatsnew_preview_paste_bold_sentence)
        val italicSentence = stringResource(Res.string.whatsnew_preview_paste_italic_sentence)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(boldSentence) }
                append(" ")
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italicSentence) }
            },
            fontFamily = look.fontFamily,
            fontSize = look.bodySize,
            color = textColor
        )
        TripBulletLine(
            text = stringResource(Res.string.whatsnew_preview_paste_bullet_tickets),
            look = look,
            highlightColor = Color.Transparent
        )
        TripBulletLine(
            text = stringResource(Res.string.whatsnew_preview_paste_bullet_snacks),
            look = look,
            highlightColor = noteHighlightColorFor(defaultHighlightColorName, isDarkTheme)
        )
        Spacer(modifier = Modifier.height(2.dp))
        TripTable(look = look)
    }
}

@Composable
private fun TripBulletLine(text: String, look: TripContentLook, highlightColor: Color) {
    val textColor = MaterialTheme.colorScheme.onSurface

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.padding(end = 4.dp).size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(textColor))
        }
        Text(
            text = text,
            fontFamily = look.fontFamily,
            fontSize = look.bodySize,
            color = textColor,
            modifier = Modifier.background(highlightColor)
        )
    }
}

@Composable
private fun TripTable(look: TripContentLook) {
    val lineColor = look.tableLineColor

    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .drawWithContent {
                drawContent()
                val lineWidth = PastedTableLineWidth.toPx()
                drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), lineWidth)
                drawLine(lineColor, Offset(0f, 0f), Offset(0f, size.height), lineWidth)
                drawLine(lineColor, Offset(size.width, 0f), Offset(size.width, size.height), lineWidth)
            }
    ) {
        TripTableCells.forEach { rowCells ->
            Row(modifier = Modifier.height(look.tableCellHeight)) {
                rowCells.forEach { cell ->
                    Box(
                        modifier = Modifier
                            .width(if (isDesktopPlatform) 120.dp else 110.dp)
                            .fillMaxHeight()
                            .drawBehind {
                                val lineWidth = PastedTableLineWidth.toPx()
                                drawLine(lineColor, Offset(size.width, 0f), Offset(size.width, size.height), lineWidth)
                                drawLine(lineColor, Offset(0f, size.height), Offset(size.width, size.height), lineWidth)
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = stringResource(cell),
                            fontFamily = look.fontFamily,
                            fontSize = look.bodySize,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PasteUpdatePreviewTextMenu(
    labels: List<StringResource>,
    pressedLabel: StringResource?,
    isShown: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .customEmberrShadow(TextMenuShape)
                .clip(TextMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(TextMenuShape)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEach { label ->
                val isPressed = label == pressedLabel
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(TextMenuShape)
                        .background(if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f) else Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
internal fun PasteUpdatePreviewToast(message: String, isShown: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}
