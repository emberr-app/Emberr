package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.editor.move.VisibleGutterButtonsWidth
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_columns_block_1
import emberr.shared.generated.resources.whatsnew_preview_columns_block_2
import emberr.shared.generated.resources.whatsnew_preview_columns_block_3
import emberr.shared.generated.resources.whatsnew_preview_columns_title
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val ColumnsPreviewListStart = 40.dp
private val ColumnsPreviewTextWidth = 440.dp
private val ColumnsPreviewBlockVerticalPadding = 6.dp
private val ColumnsPreviewLineHeight = 36.dp
private val GapBetweenColumns = 8.dp
private val SpaceBetweenColumnTexts = GapBetweenColumns + VisibleGutterButtonsWidth
private val ColumnTextsWidth = ColumnsPreviewTextWidth - SpaceBetweenColumnTexts
private val DividerLineThickness = 2.dp
private val SideDropStartsAfter = 220.dp
private const val EVEN_COLUMN_FRACTION = 0.5f
private const val RESIZED_COLUMN_FRACTION = 0.62f
private const val DIVIDER_FADE_MILLIS = 150
private const val RESIZE_MILLIS = 900

@Composable
internal fun ColumnsUpdatePreview() {
    val gutterWidth = VisibleGutterButtonsWidth
    val firstBlockText = stringResource(Res.string.whatsnew_preview_columns_block_1)
    val secondBlockText = stringResource(Res.string.whatsnew_preview_columns_block_2)
    val thirdBlockText = stringResource(Res.string.whatsnew_preview_columns_block_3)
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val firstColumnFraction = remember { Animatable(EVEN_COLUMN_FRACTION) }
    var isPointerShown by remember { mutableStateOf(false) }
    var isSecondBlockHovered by remember { mutableStateOf(false) }
    var isSecondBlockDragged by remember { mutableStateOf(false) }
    var areBlocksInColumns by remember { mutableStateOf(false) }
    var isDividerShown by remember { mutableStateOf(false) }

    fun dividerCenterX(fraction: Float): Dp = gutterWidth + ColumnTextsWidth * fraction + SpaceBetweenColumnTexts / 2

    LaunchedEffect(Unit) {
        while (true) {
            isPointerShown = false
            isSecondBlockHovered = false
            isSecondBlockDragged = false
            areBlocksInColumns = false
            isDividerShown = false
            firstColumnFraction.snapTo(EVEN_COLUMN_FRACTION)
            pointer.snapTo(gutterWidth + 240.dp, ColumnsPreviewLineHeight * 4)
            contentAlpha.animateTo(1f, tween(350))
            delay(500.milliseconds)

            isPointerShown = true
            pointer.moveTo(gutterWidth + 120.dp, ColumnsPreviewLineHeight * 1.5f, 700)
            isSecondBlockHovered = true
            delay(400.milliseconds)
            pointer.moveTo(UpdatePreviewHandleCenterX, ColumnsPreviewLineHeight * 1.5f, 550)
            delay(300.milliseconds)
            isSecondBlockDragged = true
            isSecondBlockHovered = false
            delay(200.milliseconds)
            pointer.moveTo(gutterWidth + 340.dp, ColumnsPreviewLineHeight * 0.5f, 1100)
            delay(450.milliseconds)
            isSecondBlockDragged = false
            areBlocksInColumns = true
            delay(900.milliseconds)

            pointer.moveTo(dividerCenterX(EVEN_COLUMN_FRACTION), ColumnsPreviewLineHeight * 0.5f, 600)
            isDividerShown = true
            delay(450.milliseconds)
            coroutineScope {
                launch { firstColumnFraction.animateTo(RESIZED_COLUMN_FRACTION, tween(RESIZE_MILLIS, easing = FastOutSlowInEasing)) }
                launch { pointer.moveTo(dividerCenterX(RESIZED_COLUMN_FRACTION), ColumnsPreviewLineHeight * 0.5f, RESIZE_MILLIS) }
            }
            delay(400.milliseconds)
            pointer.moveTo(dividerCenterX(RESIZED_COLUMN_FRACTION) + 60.dp, ColumnsPreviewLineHeight * 3.5f, 600)
            isDividerShown = false
            isPointerShown = false
            delay(2000.milliseconds)

            contentAlpha.animateTo(0f, tween(350))
            delay(250.milliseconds)
        }
    }

    val pointerX = pointer.x.value.dp
    val pointerY = pointer.y.value.dp
    val isSideDropLineShown = isSecondBlockDragged &&
        pointerX > gutterWidth + SideDropStartsAfter &&
        pointerY < ColumnsPreviewLineHeight
    val dividerAlpha by animateFloatAsState(if (isDividerShown) 1f else 0f, tween(DIVIDER_FADE_MILLIS))
    val dividerColor = dragHandleIconColor()
    val secondBlockAlpha by animateFloatAsState(
        targetValue = if (isSecondBlockDragged) UPDATE_PREVIEW_MOVED_BLOCK_ALPHA else 1f,
        animationSpec = tween(150)
    )

    UpdatePreviewFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = UpdatePreviewNoteTopPadding)
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(Res.string.whatsnew_preview_columns_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = ColumnsPreviewListStart + gutterWidth, end = 24.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .padding(start = ColumnsPreviewListStart)
                    .width(gutterWidth + ColumnsPreviewTextWidth)
            ) {
                Column {
                    if (areBlocksInColumns) {
                        Row(
                            modifier = Modifier.drawWithContent {
                                drawContent()
                                val lineX = dividerCenterX(firstColumnFraction.value).toPx()
                                drawLine(
                                    color = dividerColor.copy(alpha = dividerColor.alpha * dividerAlpha),
                                    start = Offset(lineX, 0f),
                                    end = Offset(lineX, size.height),
                                    strokeWidth = DividerLineThickness.toPx()
                                )
                            }
                        ) {
                            ColumnsPreviewTextBlock(
                                text = firstBlockText,
                                isGutterShown = false,
                                modifier = Modifier.width(gutterWidth + ColumnTextsWidth * firstColumnFraction.value)
                            )
                            Spacer(modifier = Modifier.width(GapBetweenColumns))
                            ColumnsPreviewTextBlock(
                                text = secondBlockText,
                                isGutterShown = false,
                                modifier = Modifier.width(gutterWidth + ColumnTextsWidth * (1f - firstColumnFraction.value))
                            )
                        }
                    } else {
                        ColumnsPreviewTextBlock(text = firstBlockText, isGutterShown = false)
                        ColumnsPreviewTextBlock(
                            text = secondBlockText,
                            isGutterShown = isSecondBlockHovered,
                            modifier = Modifier.graphicsLayer { alpha = secondBlockAlpha }
                        )
                    }
                    ColumnsPreviewTextBlock(text = thirdBlockText, isGutterShown = false)
                }
                if (isSideDropLineShown) {
                    Box(
                        modifier = Modifier
                            .offset(x = gutterWidth + ColumnsPreviewTextWidth - UpdatePreviewDropLineThickness / 2)
                            .width(UpdatePreviewDropLineThickness)
                            .height(ColumnsPreviewLineHeight)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
                if (isSecondBlockDragged) {
                    ColumnsPreviewTextBlock(
                        text = secondBlockText,
                        isGutterShown = false,
                        modifier = Modifier
                            .offset(
                                x = pointerX - UpdatePreviewHandleCenterX,
                                y = pointerY - ColumnsPreviewLineHeight / 2
                            )
                            .graphicsLayer { alpha = UPDATE_PREVIEW_DRAGGED_COPY_ALPHA }
                    )
                }
                UpdatePreviewDesktopPointer(position = pointer, isShown = isPointerShown)
            }
        }
    }
}

@Composable
private fun ColumnsPreviewTextBlock(text: String, isGutterShown: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth()) {
        UpdatePreviewBlockGutterButtons(
            isShown = isGutterShown,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = ColumnsPreviewBlockVerticalPadding)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = VisibleGutterButtonsWidth, top = ColumnsPreviewBlockVerticalPadding, bottom = ColumnsPreviewBlockVerticalPadding)
        )
    }
}
