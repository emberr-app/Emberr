// The sections the What's New screen shows for this release, each with its bullets and, for most, an animated preview.
package com.emberr.presentation.whatsnew

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_callout_box_heading
import emberr.shared.generated.resources.whatsnew_callout_box_holds
import emberr.shared.generated.resources.whatsnew_callout_box_icon_color
import emberr.shared.generated.resources.whatsnew_callout_box_where
import emberr.shared.generated.resources.whatsnew_database_views_drag
import emberr.shared.generated.resources.whatsnew_database_views_heading
import emberr.shared.generated.resources.whatsnew_database_views_types
import emberr.shared.generated.resources.whatsnew_database_views_where
import emberr.shared.generated.resources.whatsnew_events_convert
import emberr.shared.generated.resources.whatsnew_events_heading
import emberr.shared.generated.resources.whatsnew_events_split
import emberr.shared.generated.resources.whatsnew_events_where
import emberr.shared.generated.resources.whatsnew_move_notes_duplicate
import emberr.shared.generated.resources.whatsnew_move_notes_heading
import emberr.shared.generated.resources.whatsnew_move_notes_move_to
import emberr.shared.generated.resources.whatsnew_move_notes_where
import emberr.shared.generated.resources.whatsnew_others_bottom_bar_mobile
import emberr.shared.generated.resources.whatsnew_others_heading
import emberr.shared.generated.resources.whatsnew_others_inbox_desktop
import emberr.shared.generated.resources.whatsnew_others_inbox_mobile
import emberr.shared.generated.resources.whatsnew_others_launch_mobile
import emberr.shared.generated.resources.whatsnew_others_menus_desktop
import emberr.shared.generated.resources.whatsnew_others_no_flash
import emberr.shared.generated.resources.whatsnew_others_priorities
import emberr.shared.generated.resources.whatsnew_others_sidebar_folders
import emberr.shared.generated.resources.whatsnew_others_small_fixes
import emberr.shared.generated.resources.whatsnew_others_where
import emberr.shared.generated.resources.whatsnew_plugins_heading
import emberr.shared.generated.resources.whatsnew_plugins_in_progress_desktop
import emberr.shared.generated.resources.whatsnew_plugins_in_progress_mobile
import emberr.shared.generated.resources.whatsnew_plugins_what
import emberr.shared.generated.resources.whatsnew_plugins_where
import emberr.shared.generated.resources.whatsnew_plugins_width_desktop
import emberr.shared.generated.resources.whatsnew_subtasks_count
import emberr.shared.generated.resources.whatsnew_subtasks_heading
import emberr.shared.generated.resources.whatsnew_subtasks_tasks_tab
import emberr.shared.generated.resources.whatsnew_subtasks_where
import org.jetbrains.compose.resources.StringResource

/** One section of the What's New page: its heading, where to find it, its bullets and an optional preview. */
internal class UpdateNotesSection(
    val heading: StringResource,
    val whereToFind: StringResource? = null,
    val items: List<StringResource> = emptyList(),
    val isNew: Boolean = false,
    val preview: (@Composable () -> Unit)? = null
)

internal val CurrentUpdateNotes = listOf(
    UpdateNotesSection(
        heading = Res.string.whatsnew_database_views_heading,
        whereToFind = Res.string.whatsnew_database_views_where,
        isNew = true,
        preview = { DatabaseViewsUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_database_views_types,
            Res.string.whatsnew_database_views_drag
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_move_notes_heading,
        whereToFind = Res.string.whatsnew_move_notes_where,
        isNew = true,
        preview = { MoveNotesUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_move_notes_duplicate,
            Res.string.whatsnew_move_notes_move_to
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_callout_box_heading,
        whereToFind = Res.string.whatsnew_callout_box_where,
        isNew = true,
        preview = { CalloutBoxUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_callout_box_holds,
            Res.string.whatsnew_callout_box_icon_color
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_subtasks_heading,
        whereToFind = Res.string.whatsnew_subtasks_where,
        isNew = true,
        preview = { SubtasksUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_subtasks_tasks_tab,
            Res.string.whatsnew_subtasks_count
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_events_heading,
        whereToFind = Res.string.whatsnew_events_where,
        preview = { EventsAndTodosUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_events_split,
            Res.string.whatsnew_events_convert
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_plugins_heading,
        whereToFind = Res.string.whatsnew_plugins_where,
        isNew = true,
        preview = { PluginsUpdatePreview() },
        items = listOfNotNull(
            Res.string.whatsnew_plugins_what,
            if (isDesktopPlatform) Res.string.whatsnew_plugins_in_progress_desktop else Res.string.whatsnew_plugins_in_progress_mobile,
            if (isDesktopPlatform) Res.string.whatsnew_plugins_width_desktop else null
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_others_heading,
        whereToFind = Res.string.whatsnew_others_where,
        items = listOfNotNull(
            Res.string.whatsnew_others_priorities,
            if (isDesktopPlatform) Res.string.whatsnew_others_inbox_desktop else Res.string.whatsnew_others_inbox_mobile,
            if (!isDesktopPlatform) Res.string.whatsnew_others_launch_mobile else null,
            if (!isDesktopPlatform) Res.string.whatsnew_others_bottom_bar_mobile else null,
            if (isDesktopPlatform) Res.string.whatsnew_others_menus_desktop else null,
            Res.string.whatsnew_others_sidebar_folders,
            Res.string.whatsnew_others_no_flash,
            Res.string.whatsnew_others_small_fixes
        )
    )
)
