// The file picker for the note and canvas files a person uploads from the new note menu.
package com.emberr.presentation.home.upload

import androidx.compose.runtime.Composable

/** Returns a function that opens the system file picker for .md, .txt and .canvas files; onFilesPicked gets their locations, or an empty list when it was closed. */
@Composable
expect fun rememberNoteFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit
