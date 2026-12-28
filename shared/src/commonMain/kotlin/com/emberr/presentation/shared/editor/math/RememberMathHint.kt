// Works out which math answer a text field shows at its cursor.
package com.emberr.presentation.shared.editor.math

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.VisualTransformation
import com.emberr.domain.math.MathAnswer
import com.emberr.domain.math.currentDecimalSeparator
import com.emberr.domain.math.mathAnswerBefore

/** How faint the answer is until it is accepted. */
private const val MathHintAlpha = 0.4f

/** The answer to the math at the cursor, with the text styling that shows it. */
internal class MathHint(val answer: MathAnswer, val transformation: MathHintTransformation)

/** Recalculates the answer when the text or cursor changes; null when there is no math or it can't show. */
@Composable
internal fun rememberMathHint(
    text: String,
    cursor: Int,
    canShow: Boolean,
    blockTransformation: VisualTransformation
): MathHint? {
    val hintColor = MaterialTheme.colorScheme.primary.copy(alpha = MathHintAlpha)
    val answer = remember(text, cursor, canShow) {
        if (canShow) mathAnswerBefore(text, cursor, currentDecimalSeparator()) else null
    }
    return remember(answer, text, blockTransformation, hintColor) {
        if (answer == null) {
            null
        } else {
            MathHint(answer, MathHintTransformation(blockTransformation, text, answer.replacedEnd, answer.hintText, hintColor))
        }
    }
}
