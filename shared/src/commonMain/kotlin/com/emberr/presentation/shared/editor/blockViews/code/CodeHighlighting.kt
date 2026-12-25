// Colors the words of a code block by what they mean in its language.
package com.emberr.presentation.shared.editor.blockViews.code

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.emberr.domain.code.CodeTokenKind
import com.emberr.domain.code.codeTokensFor
import com.emberr.ui.theme.LocalAppIsDark

private val LightCodeColors = mapOf(
    CodeTokenKind.COMMENT to Color(0xFF6E7781),
    CodeTokenKind.STRING to Color(0xFF0A3069),
    CodeTokenKind.NUMBER to Color(0xFF0550AE),
    CodeTokenKind.KEYWORD to Color(0xFFCF222E),
    CodeTokenKind.FUNCTION to Color(0xFF8250DF),
    CodeTokenKind.TYPE to Color(0xFF953800),
    CodeTokenKind.TAG to Color(0xFF116329),
    CodeTokenKind.ATTRIBUTE to Color(0xFF0550AE),
    CodeTokenKind.PROPERTY to Color(0xFF0550AE)
)

private val DarkCodeColors = mapOf(
    CodeTokenKind.COMMENT to Color(0xFF8B949E),
    CodeTokenKind.STRING to Color(0xFFA5D6FF),
    CodeTokenKind.NUMBER to Color(0xFF79C0FF),
    CodeTokenKind.KEYWORD to Color(0xFFFF7B72),
    CodeTokenKind.FUNCTION to Color(0xFFD2A8FF),
    CodeTokenKind.TYPE to Color(0xFFFFA657),
    CodeTokenKind.TAG to Color(0xFF7EE787),
    CodeTokenKind.ATTRIBUTE to Color(0xFF79C0FF),
    CodeTokenKind.PROPERTY to Color(0xFF79C0FF)
)

/** Gives the color of each kind of code word. */
internal fun codeColorsFor(isDarkTheme: Boolean): Map<CodeTokenKind, Color> =
    if (isDarkTheme) DarkCodeColors else LightCodeColors

/** Remembers the coloring for a language until the language or theme changes. */
@Composable
internal fun rememberCodeHighlighting(language: String): VisualTransformation {
    val isDarkTheme = LocalAppIsDark.current
    return remember(language, isDarkTheme) {
        CodeHighlightTransformation(language, codeColorsFor(isDarkTheme))
    }
}

/** Code and its colored version. */
private class HighlightedCode(val code: String, val coloredText: AnnotatedString)

/** Colors code as it is shown, reusing the last result while the code stays the same. */
private class CodeHighlightTransformation(
    private val language: String,
    private val colors: Map<CodeTokenKind, Color>
) : VisualTransformation {
    private var lastHighlighted: HighlightedCode? = null

    /** Returns the colored code; the text itself doesn't change. */
    override fun filter(text: AnnotatedString): TransformedText {
        val remembered = lastHighlighted?.takeIf { it.code == text.text }
        val coloredText = remembered?.coloredText ?: colored(text).also { lastHighlighted = HighlightedCode(text.text, it) }
        return TransformedText(coloredText, OffsetMapping.Identity)
    }

    /** Adds a color to every recognized word. */
    private fun colored(text: AnnotatedString): AnnotatedString {
        val tokens = codeTokensFor(text.text, language)
        if (tokens.isEmpty()) return text
        return buildAnnotatedString {
            append(text)
            tokens.forEach { token -> addStyle(SpanStyle(color = colors.getValue(token.kind)), token.start, token.end) }
        }
    }
}
