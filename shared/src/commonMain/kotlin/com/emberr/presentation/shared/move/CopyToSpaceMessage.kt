// The short message shown after copying notes to another space.
package com.emberr.presentation.shared.move

import com.emberr.presentation.shared.components.text.loadShownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_copied_to_space
import emberr.shared.generated.resources.message_could_not_copy_to_space
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Returns "Copied 2 notes to Work", or "Couldn't copy to Work" when no note was copied. */
suspend fun copiedToSpaceMessage(copyCount: Int, storedSpaceName: String): String {
    val spaceName = loadShownSpaceName(storedSpaceName)
    if (copyCount == 0) return getString(Res.string.message_could_not_copy_to_space, spaceName)
    return getPluralString(Res.plurals.message_copied_to_space, copyCount, copyCount, spaceName)
}
