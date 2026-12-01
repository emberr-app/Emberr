package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.noteHighlightColorFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.whatsnew_preview_merge_from_laptop
import emberr.shared.generated.resources.whatsnew_preview_merge_from_phone
import emberr.shared.generated.resources.whatsnew_preview_merge_merged
import emberr.shared.generated.resources.whatsnew_preview_merge_original
import emberr.shared.generated.resources.whatsnew_preview_merge_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val MergeTypingDelay = 110.milliseconds
private val LaptopScreenShape = RoundedCornerShape(14.dp)
private val LaptopBaseShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
private val PhoneShape = RoundedCornerShape(26.dp)
private val PhoneSpeakerShape = RoundedCornerShape(3.dp)
private const val ARRIVED_WORDS_FADE_MILLIS = 450
private const val SYNC_TURN_MILLIS = 800

private class DeviceSizes(
    val laptopScreenWidth: Dp,
    val laptopScreenHeight: Dp,
    val laptopBaseOverhang: Dp,
    val phoneWidth: Dp,
    val phoneHeight: Dp
)

private val DesktopDeviceSizes = DeviceSizes(
    laptopScreenWidth = 440.dp,
    laptopScreenHeight = 260.dp,
    laptopBaseOverhang = 30.dp,
    phoneWidth = 190.dp,
    phoneHeight = 330.dp
)

private val MobileDeviceSizes = DeviceSizes(
    laptopScreenWidth = 280.dp,
    laptopScreenHeight = 150.dp,
    laptopBaseOverhang = 18.dp,
    phoneWidth = 150.dp,
    phoneHeight = 210.dp
)

private class KeptTextEnds(val startLength: Int, val endLength: Int)

private fun keptTextEndsBetween(from: String, to: String): KeptTextEnds {
    val shorterLength = minOf(from.length, to.length)
    var startLength = 0
    while (startLength < shorterLength && from[startLength] == to[startLength]) startLength++
    var endLength = 0
    while (endLength < shorterLength - startLength && from[from.length - 1 - endLength] == to[to.length - 1 - endLength]) endLength++
    return KeptTextEnds(startLength, endLength)
}

private fun arrivedRangeIn(merged: String, ownVersion: String): IntRange {
    val keptEnds = keptTextEndsBetween(ownVersion, merged)
    return keptEnds.startLength until merged.length - keptEnds.endLength
}

@Composable
internal fun MergeEditsUpdatePreview() {
    val originalText = stringResource(Res.string.whatsnew_preview_merge_original)
    val laptopVersion = stringResource(Res.string.whatsnew_preview_merge_from_laptop)
    val phoneVersion = stringResource(Res.string.whatsnew_preview_merge_from_phone)
    val mergedText = stringResource(Res.string.whatsnew_preview_merge_merged)
    var laptopText by remember { mutableStateOf(originalText) }
    var phoneText by remember { mutableStateOf(originalText) }
    var laptopCaretIndex by remember { mutableStateOf<Int?>(null) }
    var phoneCaretIndex by remember { mutableStateOf<Int?>(null) }
    var syncTurnCount by remember { mutableIntStateOf(0) }
    var isMerged by remember { mutableStateOf(false) }
    var areArrivedWordsMarked by remember { mutableStateOf(false) }

    LaunchedEffect(originalText, laptopVersion, phoneVersion, mergedText) {
        suspend fun changeSlowly(from: String, to: String, showText: (String, Int) -> Unit) {
            val keptEnds = keptTextEndsBetween(from, to)
            val keptStart = from.take(keptEnds.startLength)
            val keptEnd = from.takeLast(keptEnds.endLength)
            var changedMiddle = from.substring(keptEnds.startLength, from.length - keptEnds.endLength)
            showText(from, keptStart.length + changedMiddle.length)
            delay(500.milliseconds)
            while (changedMiddle.isNotEmpty()) {
                changedMiddle = changedMiddle.dropLast(1)
                showText(keptStart + changedMiddle + keptEnd, keptStart.length + changedMiddle.length)
                delay(MergeTypingDelay)
            }
            to.substring(keptEnds.startLength, to.length - keptEnds.endLength).forEach { character ->
                changedMiddle += character
                showText(keptStart + changedMiddle + keptEnd, keptStart.length + changedMiddle.length)
                delay(MergeTypingDelay)
            }
        }

        while (true) {
            isMerged = false
            areArrivedWordsMarked = false
            laptopText = originalText
            phoneText = originalText
            delay(900.milliseconds)
            changeSlowly(originalText, laptopVersion) { text, caretIndex ->
                laptopText = text
                laptopCaretIndex = caretIndex
            }
            delay(500.milliseconds)
            laptopCaretIndex = null
            changeSlowly(originalText, phoneVersion) { text, caretIndex ->
                phoneText = text
                phoneCaretIndex = caretIndex
            }
            delay(500.milliseconds)
            phoneCaretIndex = null
            delay(300.milliseconds)
            syncTurnCount++
            delay(SYNC_TURN_MILLIS.milliseconds)
            laptopText = mergedText
            phoneText = mergedText
            isMerged = true
            areArrivedWordsMarked = true
            delay(2000.milliseconds)
            areArrivedWordsMarked = false
            delay(2200.milliseconds)
        }
    }

    val laptopArrivedRange = if (isMerged) arrivedRangeIn(mergedText, laptopVersion) else null
    val phoneArrivedRange = if (isMerged) arrivedRangeIn(mergedText, phoneVersion) else null
    val arrivedWordsAlpha by animateFloatAsState(
        targetValue = if (areArrivedWordsMarked) 1f else 0f,
        animationSpec = tween(ARRIVED_WORDS_FADE_MILLIS),
        label = "merge_preview_arrived_words"
    )
    val syncIconTurn by animateFloatAsState(
        targetValue = syncTurnCount * 360f,
        animationSpec = tween(SYNC_TURN_MILLIS),
        label = "merge_preview_sync_turn"
    )
    val sizes = if (isDesktopPlatform) DesktopDeviceSizes else MobileDeviceSizes
    val noteTextStyle = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium

    UpdatePreviewFrame {
        val laptop: @Composable () -> Unit = {
            LaptopFrame(sizes = sizes) {
                DeviceNote(
                    text = laptopText,
                    caretIndex = laptopCaretIndex,
                    arrivedRange = laptopArrivedRange,
                    arrivedWordsAlpha = arrivedWordsAlpha,
                    textStyle = noteTextStyle
                )
            }
        }
        val phone: @Composable () -> Unit = {
            PhoneFrame(sizes = sizes) {
                DeviceNote(
                    text = phoneText,
                    caretIndex = phoneCaretIndex,
                    arrivedRange = phoneArrivedRange,
                    arrivedWordsAlpha = arrivedWordsAlpha,
                    textStyle = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (isDesktopPlatform) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp)
            ) {
                laptop()
                SyncBadge(turnDegrees = syncIconTurn)
                phone()
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                laptop()
                SyncBadge(turnDegrees = syncIconTurn)
                phone()
            }
        }
    }
}

@Composable
private fun LaptopFrame(sizes: DeviceSizes, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = sizes.laptopScreenWidth, height = sizes.laptopScreenHeight)
                .clip(LaptopScreenShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(LaptopScreenShape)
        ) {
            content()
        }
        Box(
            modifier = Modifier
                .size(width = sizes.laptopScreenWidth + sizes.laptopBaseOverhang * 2, height = 10.dp)
                .clip(LaptopBaseShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(LaptopBaseShape)
        )
    }
}

@Composable
private fun PhoneFrame(sizes: DeviceSizes, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = sizes.phoneWidth, height = sizes.phoneHeight)
            .clip(PhoneShape)
            .background(MaterialTheme.colorScheme.surface)
            .emberrBorder(PhoneShape)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(width = 36.dp, height = 5.dp)
                .clip(PhoneSpeakerShape)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        )
        Box(modifier = Modifier.padding(top = 14.dp)) {
            content()
        }
    }
}

@Composable
private fun SyncBadge(turnDegrees: Float) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .emberrBorder(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(Res.drawable.refresh_cw),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).rotate(turnDegrees)
        )
    }
}

@Composable
private fun DeviceNote(
    text: String,
    caretIndex: Int?,
    arrivedRange: IntRange?,
    arrivedWordsAlpha: Float,
    textStyle: TextStyle
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 16.dp)) {
        Text(
            text = stringResource(Res.string.whatsnew_preview_merge_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextWithCaret(
            text = textWithArrivedWords(text, arrivedRange, arrivedWordsAlpha),
            caretIndex = caretIndex,
            textStyle = textStyle
        )
    }
}

@Composable
private fun textWithArrivedWords(text: String, arrivedRange: IntRange?, arrivedWordsAlpha: Float): AnnotatedString {
    val arrivedColor = noteHighlightColorFor(null, LocalAppIsDark.current)
    return buildAnnotatedString {
        append(text)
        if (arrivedRange != null && !arrivedRange.isEmpty() && arrivedRange.last < text.length && arrivedWordsAlpha > 0f) {
            addStyle(
                SpanStyle(background = arrivedColor.copy(alpha = arrivedColor.alpha * arrivedWordsAlpha)),
                arrivedRange.first,
                arrivedRange.last + 1
            )
        }
    }
}

@Composable
private fun TextWithCaret(text: AnnotatedString, caretIndex: Int?, textStyle: TextStyle) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isCaretShown by remember { mutableStateOf(true) }
    val caretColor = MaterialTheme.colorScheme.onSurface

    val isCaretActive = caretIndex != null

    LaunchedEffect(isCaretActive) {
        isCaretShown = true
        if (!isCaretActive) return@LaunchedEffect
        while (true) {
            delay(UpdatePreviewCaretBlinkDelay)
            isCaretShown = !isCaretShown
        }
    }

    Text(
        text = text,
        style = textStyle,
        color = MaterialTheme.colorScheme.onSurface,
        onTextLayout = { result -> layoutResult = result },
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val shownLayout = layoutResult
                if (caretIndex != null && isCaretShown && shownLayout != null && caretIndex <= shownLayout.layoutInput.text.length) {
                    val caretRect = shownLayout.getCursorRect(caretIndex)
                    drawLine(
                        color = caretColor,
                        start = Offset(caretRect.left, caretRect.top),
                        end = Offset(caretRect.left, caretRect.bottom),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
    )
}
