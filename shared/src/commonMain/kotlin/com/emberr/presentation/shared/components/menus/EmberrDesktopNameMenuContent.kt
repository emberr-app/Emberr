// A desktop menu's name form with no buttons: a title and a name field that saves while you type, or once when the menu closes.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.controls.EmberrTextField
import kotlinx.coroutines.delay

private val NameMenuTitleGap = 10.dp
private val NameProblemTopPadding = 6.dp
private val NameProblemStartPadding = 4.dp

/** Width of a desktop menu that holds a name form. */
val EmberrDesktopNameMenuWidth = 280.dp

/** A name form with no buttons that saves after typing pauses and when the menu closes, skipping blank names and names with a problem. */
@Composable
fun EmberrDesktopNameMenuContent(
    title: String,
    initialName: String,
    placeholder: String,
    onNameSave: (String) -> Unit,
    onDone: () -> Unit,
    onClose: ((finalName: String) -> Unit)? = null,
    savesWhileTyping: Boolean = true,
    problemWith: (name: String) -> String? = { null }
) {
    var name by remember { mutableStateOf(initialName) }
    var savedName by remember { mutableStateOf(initialName.trim()) }
    val latestOnNameSave by rememberUpdatedState(onNameSave)
    val latestOnClose by rememberUpdatedState(onClose)
    val latestProblemWith by rememberUpdatedState(problemWith)
    val problem = problemWith(name.trim())

    /** Whether the name can be saved: not blank and with no problem. */
    fun canSave(trimmedName: String): Boolean = trimmedName.isNotEmpty() && latestProblemWith(trimmedName) == null

    val focusRequester = remember { FocusRequester() }

    // Puts the cursor in the name field as soon as the menu opens.
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Saves the name once typing pauses, so a word is one save instead of one per letter.
    LaunchedEffect(name) {
        if (!savesWhileTyping) return@LaunchedEffect
        delay(EmberrDesktopMenuSaveDelay)
        val trimmedName = name.trim()
        if (canSave(trimmedName) && trimmedName != savedName) {
            latestOnNameSave(trimmedName)
            savedName = trimmedName
        }
    }

    // Saves a change typed after the last pause when the menu closes.
    DisposableEffect(Unit) {
        onDispose {
            val finalName = name.trim()
            if (!canSave(finalName)) return@onDispose
            val closeHandler = latestOnClose
            if (closeHandler != null) {
                if (finalName != initialName.trim()) closeHandler(finalName)
            } else if (finalName != savedName) {
                latestOnNameSave(finalName)
            }
        }
    }

    Column(modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = NameMenuTitleGap)
        )
        EmberrTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            onSubmit = { if (problem == null) onDone() }
        )
        if (problem != null) {
            Text(
                text = problem,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = NameProblemStartPadding, top = NameProblemTopPadding)
            )
        }
    }
}
