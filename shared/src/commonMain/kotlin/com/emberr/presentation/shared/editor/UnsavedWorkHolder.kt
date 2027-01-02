// What an open screen offers so the app can save its work before the data is closed.
package com.emberr.presentation.shared.editor

/** An open screen that may hold changes that are not in the database yet. */
interface UnsavedWorkHolder {

    /** Saves everything typed or drawn so far and says whether all of it is stored. */
    suspend fun saveUnsavedWork(): Boolean
}
