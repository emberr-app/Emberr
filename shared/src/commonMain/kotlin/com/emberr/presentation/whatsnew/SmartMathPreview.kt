// The What's New preview where sums are typed in a note and their answers are kept with a tap or the Tab key.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.emberr.domain.math.currentDecimalSeparator
import com.emberr.domain.math.mathAnswerBefore
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.math.rememberMathHint
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewKey
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTextLine
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.pauseUpdatePreview
import com.emberr.presentation.whatsnew.shared.typeUpdatePreviewText
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_budget_flights
import emberr.shared.generated.resources.whatsnew_preview_budget_hotel
import emberr.shared.generated.resources.whatsnew_preview_budget_title
import emberr.shared.generated.resources.whatsnew_preview_budget_total
import org.jetbrains.compose.resources.stringResource

private const val TYPED_LINE_TARGET = "typed_line"
private const val ANSWER_X_SHARE = 0.92f
private const val TAB_KEY_LABEL = "Tab"
private const val CLICKED_SUM_INDEX = 1
private val PointerRestX = 280.dp
private val PointerRestY = 420.dp

/** Loops the budget note: each sum is typed, its faint answer shows up, and a tap on it keeps it; desktop also shows the Tab key doing that. */
@Composable
internal fun SmartMathPreview() {
    val sums = listOf(
        stringResource(Res.string.whatsnew_preview_budget_flights) + " 3 × 95",
        stringResource(Res.string.whatsnew_preview_budget_hotel) + " 4 × 80",
        stringResource(Res.string.whatsnew_preview_budget_total) + " 285 + 320"
    )
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    val finishedLines = remember { mutableStateListOf<String>() }
    var typedText by remember { mutableStateOf("") }
    var isPointerShown by remember { mutableStateOf(false) }
    var isTabKeyShown by remember { mutableStateOf(false) }
    var isTabKeyPressed by remember { mutableStateOf(false) }

    /** Moves the pointer onto the faint answer and keeps it with a tap. */
    suspend fun keepAnswerWithTap(sum: String) {
        isPointerShown = true
        pointer.moveTo(targets.pointIn(TYPED_LINE_TARGET, ANSWER_X_SHARE))
        pauseUpdatePreview(UpdatePreviewShortPause)
        typedText = withAnswerKept(sum)
        pauseUpdatePreview(UpdatePreviewShortPause)
        isPointerShown = false
    }

    /** Shows the Tab key, presses it and keeps the faint answer. */
    suspend fun keepAnswerWithTabKey(sum: String) {
        isTabKeyShown = true
        pauseUpdatePreview(UpdatePreviewStepPause)
        isTabKeyPressed = true
        typedText = withAnswerKept(sum)
        pauseUpdatePreview(UpdatePreviewShortPause)
        isTabKeyPressed = false
        pauseUpdatePreview(UpdatePreviewShortPause)
        isTabKeyShown = false
    }

    // Replays the preview steps while the page is on screen.
    LaunchedEffect(sums) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                finishedLines.clear()
                typedText = ""
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                sums.forEachIndexed { index, sum ->
                    pauseUpdatePreview(UpdatePreviewStepPause)
                    typeUpdatePreviewText(sum) { textSoFar -> typedText = textSoFar }
                    pauseUpdatePreview(UpdatePreviewStepPause)
                    if (isDesktopPlatform && index != CLICKED_SUM_INDEX) keepAnswerWithTabKey(sum) else keepAnswerWithTap(sum)
                    if (index < sums.lastIndex) {
                        pauseUpdatePreview(UpdatePreviewShortPause)
                        finishedLines += typedText
                        typedText = ""
                    }
                }
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            UpdatePreviewNote(title = stringResource(Res.string.whatsnew_preview_budget_title)) {
                finishedLines.forEach { line -> UpdatePreviewTextLine(text = AnnotatedString(line)) }
                UpdatePreviewTextLine(
                    text = textWithAnswer(typedText),
                    cursorOffset = typedText.length,
                    textModifier = targets.targetModifier(TYPED_LINE_TARGET)
                )
            }
            UpdatePreviewKey(label = TAB_KEY_LABEL, isShown = isTabKeyShown, isPressed = isTabKeyPressed)
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The line once its answer was kept, worked out by the app's own math. */
private fun withAnswerKept(line: String): String =
    mathAnswerBefore(line, line.length, currentDecimalSeparator())?.acceptedIn(line) ?: line

/** The typed line with the faint answer the editor shows after it. */
@Composable
private fun textWithAnswer(line: String): AnnotatedString {
    val plainLine = AnnotatedString(line)
    val hint = rememberMathHint(text = line, cursor = line.length, canShow = true, blockTransformation = VisualTransformation.None)
    return hint?.transformation?.filter(plainLine)?.text ?: plainLine
}
