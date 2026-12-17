// The optional features the user can turn on in Settings > Plugins.
package com.emberr.domain.plugins

/** An optional built-in feature, off until the user turns it on; savedId is stored and synced, so it never changes. */
enum class Plugin(val savedId: String) {
    IN_PROGRESS_TODOS("in_progress_todos");

    companion object {
        /** The plugin saved under this id, or null for an id from a newer app. */
        fun named(savedId: String): Plugin? = entries.firstOrNull { plugin -> plugin.savedId == savedId }
    }
}
