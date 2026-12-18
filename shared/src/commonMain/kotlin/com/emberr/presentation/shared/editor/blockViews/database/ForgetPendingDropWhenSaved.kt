// Clears a drop that a database view shows before its save comes back, once the saved data matches it.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/** Calls [onForget] once [isSaved] finds [pendingDrop] in the saved data, or after a short wait when the save never shows up. */
@Composable
internal fun <Drop : Any> ForgetPendingDropWhenSaved(
    pendingDrop: Drop?,
    vararg savedData: Any?,
    isSaved: (Drop) -> Boolean,
    onForget: () -> Unit
) {
    // Checks again each time the drop or the saved data changes, and waits only while the save hasn't arrived.
    LaunchedEffect(pendingDrop, *savedData) {
        val drop = pendingDrop ?: return@LaunchedEffect
        if (!isSaved(drop)) delay(DropSaveWaitMillis)
        onForget()
    }
}
