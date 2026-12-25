// The search bar that floats over a file's text, with a match counter and arrows.
package com.emberr.presentation.markdownfile.find

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.controls.EmberrSearchTextFieldAction
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.app_shell_close_search
import emberr.shared.generated.resources.app_shell_search
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.daily_next_match
import emberr.shared.generated.resources.daily_previous_match
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val barWidth = 360.dp
private val barHeight = 44.dp
private val searchIconSize = 18.dp
private val barStartPadding = 14.dp
private val barEndPadding = 8.dp
private val gapAfterSearchIcon = 10.dp
private val counterSidePadding = 6.dp
private const val PLACEHOLDER_ALPHA = 0.45f

/** Shows the search field with how many matches there are and buttons to go through them and to close it. */
@Composable
fun TextSearchBar(search: TextSearch, result: TextSearchResult, hazeState: HazeState, onClose: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .width(barWidth)
            .height(barHeight)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .keepsClicksFromTextBelow()
            .padding(start = barStartPadding, end = barEndPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(searchIconSize)
        )
        Spacer(Modifier.width(gapAfterSearchIcon))
        TextSearchField(search, result, onClose, Modifier.weight(1f))
        TextSearchActions(search, result, onClose)
    }
}

/** Shows the match counter and the buttons, which leave the keyboard with the search field when clicked. */
@Composable
private fun TextSearchActions(search: TextSearch, result: TextSearchResult, onClose: () -> Unit) {
    Row(Modifier.focusProperties { canFocus = false }, verticalAlignment = Alignment.CenterVertically) {
        if (search.query.text.isNotBlank()) {
            Text(
                text = "${result.currentIndex + 1}/${result.matches.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = counterSidePadding)
            )
            EmberrSearchTextFieldAction(
                icon = painterResource(Res.drawable.arrow_up),
                contentDescription = stringResource(Res.string.daily_previous_match),
                onClick = { search.goTo(result.previousMatch) }
            )
            EmberrSearchTextFieldAction(
                icon = painterResource(Res.drawable.arrow_down),
                contentDescription = stringResource(Res.string.daily_next_match),
                onClick = { search.goTo(result.nextMatch) }
            )
        }
        EmberrSearchTextFieldAction(
            icon = painterResource(Res.drawable.x),
            contentDescription = stringResource(Res.string.app_shell_close_search),
            onClick = onClose
        )
    }
}

/** Shows the field for the searched words and gives it the keyboard each time the search is opened. */
@Composable
private fun TextSearchField(search: TextSearch, result: TextSearchResult, onClose: () -> Unit, modifier: Modifier) {
    val focusRequester = remember { FocusRequester() }
    // Puts the cursor in the field when the bar appears and each time Ctrl+F is pressed.
    LaunchedEffect(search.focusRequestCount) { focusRequester.requestFocus() }
    BasicTextField(
        value = search.query,
        onValueChange = search::changeQuery,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        modifier = modifier
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { event -> handleSearchFieldKey(event, search, result, onClose) },
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (search.query.text.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.app_shell_search),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = PLACEHOLDER_ALPHA)
                    )
                }
                innerTextField()
            }
        }
    )
}

/** Keeps clicks beside the field and the buttons from reaching the text under the bar. */
private fun Modifier.keepsClicksFromTextBelow(): Modifier = pointerInput(Unit) {}

/** Runs Enter (next match), Shift+Enter (previous match) and Escape (close), and returns whether the key was one of them. */
private fun handleSearchFieldKey(event: KeyEvent, search: TextSearch, result: TextSearchResult, onClose: () -> Unit): Boolean {
    val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
    if (!isEnter && event.key != Key.Escape) return false
    if (event.type != KeyEventType.KeyDown) return true
    if (!isEnter) {
        onClose()
    } else {
        search.goTo(if (event.isShiftPressed) result.previousMatch else result.nextMatch)
    }
    return true
}
