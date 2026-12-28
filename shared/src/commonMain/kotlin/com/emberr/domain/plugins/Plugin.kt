// The optional features the user can turn on in Settings > Plugins.
package com.emberr.domain.plugins

import com.emberr.domain.util.system.isDesktopPlatform

/** An optional built-in feature, off until the user turns it on; savedId is stored and synced, so it never changes. */
enum class Plugin(val savedId: String, val isDesktopOnly: Boolean = false) {
    IN_PROGRESS_TODOS("in_progress_todos"),
    WIDTH_PER_NOTE("width_per_note", isDesktopOnly = true),
    TABS("tabs", isDesktopOnly = true);

    companion object {
        /** The plugin saved under this id, or null for an id from a newer app. */
        fun named(savedId: String): Plugin? = entries.firstOrNull { plugin -> plugin.savedId == savedId }

        /** The plugins this device can use, leaving out desktop-only ones on phones. */
        fun shownOnThisDevice(): List<Plugin> = entries.filter { plugin -> isDesktopPlatform || !plugin.isDesktopOnly }
    }
}
