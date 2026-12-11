package com.emberr.presentation.whatsnew

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_canvas_tools_fade_mobile
import emberr.shared.generated.resources.whatsnew_canvas_tools_heading
import emberr.shared.generated.resources.whatsnew_canvas_tools_hide_mobile
import emberr.shared.generated.resources.whatsnew_canvas_tools_list_mobile
import emberr.shared.generated.resources.whatsnew_canvas_tools_move
import emberr.shared.generated.resources.whatsnew_canvas_tools_select
import emberr.shared.generated.resources.whatsnew_canvas_tools_shapes_desktop
import emberr.shared.generated.resources.whatsnew_canvas_tools_where
import emberr.shared.generated.resources.whatsnew_columns_drag
import emberr.shared.generated.resources.whatsnew_columns_heading
import emberr.shared.generated.resources.whatsnew_columns_phone
import emberr.shared.generated.resources.whatsnew_columns_resize
import emberr.shared.generated.resources.whatsnew_columns_side_by_side
import emberr.shared.generated.resources.whatsnew_columns_where
import emberr.shared.generated.resources.whatsnew_custom_colors_everywhere
import emberr.shared.generated.resources.whatsnew_custom_colors_export
import emberr.shared.generated.resources.whatsnew_custom_colors_heading
import emberr.shared.generated.resources.whatsnew_custom_colors_pick
import emberr.shared.generated.resources.whatsnew_custom_colors_where
import emberr.shared.generated.resources.whatsnew_menus_haptics
import emberr.shared.generated.resources.whatsnew_menus_heading
import emberr.shared.generated.resources.whatsnew_menus_open
import emberr.shared.generated.resources.whatsnew_menus_slide
import emberr.shared.generated.resources.whatsnew_menus_where
import emberr.shared.generated.resources.whatsnew_move_drag_desktop
import emberr.shared.generated.resources.whatsnew_move_heading
import emberr.shared.generated.resources.whatsnew_move_hold_mobile
import emberr.shared.generated.resources.whatsnew_move_indent
import emberr.shared.generated.resources.whatsnew_move_keys_desktop
import emberr.shared.generated.resources.whatsnew_move_plus_desktop
import emberr.shared.generated.resources.whatsnew_move_several
import emberr.shared.generated.resources.whatsnew_move_sync
import emberr.shared.generated.resources.whatsnew_move_where_desktop
import emberr.shared.generated.resources.whatsnew_move_where_mobile
import emberr.shared.generated.resources.whatsnew_others_columns_mobile
import emberr.shared.generated.resources.whatsnew_others_faster_notes
import emberr.shared.generated.resources.whatsnew_others_folder_move_syncs
import emberr.shared.generated.resources.whatsnew_others_font_everywhere
import emberr.shared.generated.resources.whatsnew_others_heading
import emberr.shared.generated.resources.whatsnew_others_lan_sync
import emberr.shared.generated.resources.whatsnew_others_links_stay_text
import emberr.shared.generated.resources.whatsnew_others_search_shrinks
import emberr.shared.generated.resources.whatsnew_others_small_fixes
import emberr.shared.generated.resources.whatsnew_others_tasks_space
import emberr.shared.generated.resources.whatsnew_others_vibration_mobile
import emberr.shared.generated.resources.whatsnew_others_where
import emberr.shared.generated.resources.whatsnew_pin_follows
import emberr.shared.generated.resources.whatsnew_pin_heading
import emberr.shared.generated.resources.whatsnew_pin_keep
import emberr.shared.generated.resources.whatsnew_pin_stays
import emberr.shared.generated.resources.whatsnew_pin_where
import emberr.shared.generated.resources.whatsnew_settings_heading
import emberr.shared.generated.resources.whatsnew_settings_search
import emberr.shared.generated.resources.whatsnew_settings_sections
import emberr.shared.generated.resources.whatsnew_settings_sidebar_desktop
import emberr.shared.generated.resources.whatsnew_settings_sync_with
import emberr.shared.generated.resources.whatsnew_settings_where
import org.jetbrains.compose.resources.StringResource

internal class UpdateNotesSection(
    val heading: StringResource,
    val whereToFind: StringResource? = null,
    val items: List<StringResource> = emptyList(),
    val isNew: Boolean = false,
    val preview: (@Composable () -> Unit)? = null
)

internal val CurrentUpdateNotes = listOfNotNull(
    UpdateNotesSection(
        heading = Res.string.whatsnew_move_heading,
        whereToFind = if (isDesktopPlatform) Res.string.whatsnew_move_where_desktop else Res.string.whatsnew_move_where_mobile,
        isNew = true,
        preview = { MoveBlocksUpdatePreview() },
        items = if (isDesktopPlatform) {
            listOf(
                Res.string.whatsnew_move_drag_desktop,
                Res.string.whatsnew_move_several,
                Res.string.whatsnew_move_indent,
                Res.string.whatsnew_move_keys_desktop,
                Res.string.whatsnew_move_plus_desktop,
                Res.string.whatsnew_move_sync
            )
        } else {
            listOf(
                Res.string.whatsnew_move_hold_mobile,
                Res.string.whatsnew_move_several,
                Res.string.whatsnew_move_indent,
                Res.string.whatsnew_move_sync
            )
        }
    ),
    if (isDesktopPlatform) {
        UpdateNotesSection(
            heading = Res.string.whatsnew_columns_heading,
            whereToFind = Res.string.whatsnew_columns_where,
            isNew = true,
            preview = { ColumnsUpdatePreview() },
            items = listOf(
                Res.string.whatsnew_columns_side_by_side,
                Res.string.whatsnew_columns_drag,
                Res.string.whatsnew_columns_resize,
                Res.string.whatsnew_columns_phone
            )
        )
    } else {
        null
    },
    UpdateNotesSection(
        heading = Res.string.whatsnew_custom_colors_heading,
        whereToFind = Res.string.whatsnew_custom_colors_where,
        isNew = true,
        preview = { CustomColorsUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_custom_colors_pick,
            Res.string.whatsnew_custom_colors_everywhere,
            Res.string.whatsnew_custom_colors_export
        )
    ),
    if (!isDesktopPlatform) {
        UpdateNotesSection(
            heading = Res.string.whatsnew_menus_heading,
            whereToFind = Res.string.whatsnew_menus_where,
            preview = { QuickMenusUpdatePreview() },
            items = listOf(
                Res.string.whatsnew_menus_open,
                Res.string.whatsnew_menus_slide,
                Res.string.whatsnew_menus_haptics
            )
        )
    } else {
        null
    },
    if (!isDesktopPlatform) {
        UpdateNotesSection(
            heading = Res.string.whatsnew_pin_heading,
            whereToFind = Res.string.whatsnew_pin_where,
            isNew = true,
            preview = { PinNotificationUpdatePreview() },
            items = listOf(
                Res.string.whatsnew_pin_keep,
                Res.string.whatsnew_pin_stays,
                Res.string.whatsnew_pin_follows
            )
        )
    } else {
        null
    },
    UpdateNotesSection(
        heading = Res.string.whatsnew_settings_heading,
        whereToFind = Res.string.whatsnew_settings_where,
        preview = { SettingsUpdatePreview() },
        items = listOfNotNull(
            Res.string.whatsnew_settings_sections,
            Res.string.whatsnew_settings_search,
            Res.string.whatsnew_settings_sync_with,
            if (isDesktopPlatform) Res.string.whatsnew_settings_sidebar_desktop else null
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_canvas_tools_heading,
        whereToFind = Res.string.whatsnew_canvas_tools_where,
        preview = { CanvasToolsUpdatePreview() },
        items = if (isDesktopPlatform) {
            listOf(
                Res.string.whatsnew_canvas_tools_move,
                Res.string.whatsnew_canvas_tools_shapes_desktop,
                Res.string.whatsnew_canvas_tools_select
            )
        } else {
            listOf(
                Res.string.whatsnew_canvas_tools_list_mobile,
                Res.string.whatsnew_canvas_tools_fade_mobile,
                Res.string.whatsnew_canvas_tools_hide_mobile,
                Res.string.whatsnew_canvas_tools_move,
                Res.string.whatsnew_canvas_tools_select
            )
        }
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_others_heading,
        whereToFind = Res.string.whatsnew_others_where,
        items = listOfNotNull(
            Res.string.whatsnew_others_lan_sync,
            Res.string.whatsnew_others_faster_notes,
            Res.string.whatsnew_others_links_stay_text,
            Res.string.whatsnew_others_font_everywhere,
            Res.string.whatsnew_others_folder_move_syncs,
            Res.string.whatsnew_others_tasks_space,
            Res.string.whatsnew_others_search_shrinks,
            if (!isDesktopPlatform) Res.string.whatsnew_others_columns_mobile else null,
            if (!isDesktopPlatform) Res.string.whatsnew_others_vibration_mobile else null,
            Res.string.whatsnew_others_small_fixes
        )
    )
)
