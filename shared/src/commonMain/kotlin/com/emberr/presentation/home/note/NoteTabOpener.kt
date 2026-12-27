// Lets a note deep inside the editor open another note in its own desktop tab.
package com.emberr.presentation.home.note

import androidx.compose.runtime.staticCompositionLocalOf

/** Opens a note in its own tab; null where there are no tabs, such as on phones and in sticky notes. */
val LocalNoteTabOpener = staticCompositionLocalOf<((noteId: String) -> Unit)?> { null }
