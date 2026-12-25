// Describes how Emberr can become the app this computer opens .md files with.
package com.emberr.domain.textfile

/** Reads and changes which app the system opens .md files with. */
interface DefaultMarkdownApp {

    /** True when only the user can change it, on a page of the system's own settings. */
    val isPickedInSystemSettings: Boolean

    /** Tells whether .md files open in Emberr. */
    suspend fun isEmberr(): Boolean

    /** Makes Emberr the default or opens the system's settings page for it, and returns false when that fails. */
    suspend fun chooseEmberr(): Boolean
}

/** Finds the way to change the default app here, or returns null when this copy of Emberr can't be the default. */
expect fun defaultMarkdownAppOrNull(): DefaultMarkdownApp?
