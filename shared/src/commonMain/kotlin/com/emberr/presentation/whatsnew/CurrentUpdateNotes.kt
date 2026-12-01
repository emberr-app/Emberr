package com.emberr.presentation.whatsnew

import androidx.compose.runtime.Composable
import com.emberr.domain.update.LATEST_RELEASE_PAGE_URL
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.isLinuxDesktop
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_calendar_delete_several_desktop
import emberr.shared.generated.resources.whatsnew_calendar_delete_several_mobile
import emberr.shared.generated.resources.whatsnew_calendar_heading
import emberr.shared.generated.resources.whatsnew_calendar_location_desktop
import emberr.shared.generated.resources.whatsnew_calendar_location_mobile
import emberr.shared.generated.resources.whatsnew_calendar_past_done
import emberr.shared.generated.resources.whatsnew_calendar_repeats
import emberr.shared.generated.resources.whatsnew_calendar_where
import emberr.shared.generated.resources.whatsnew_canvas_arrows_desktop
import emberr.shared.generated.resources.whatsnew_canvas_arrows_mobile
import emberr.shared.generated.resources.whatsnew_canvas_cards_grow_desktop
import emberr.shared.generated.resources.whatsnew_canvas_edge_scroll_desktop
import emberr.shared.generated.resources.whatsnew_canvas_heading
import emberr.shared.generated.resources.whatsnew_canvas_lasso
import emberr.shared.generated.resources.whatsnew_canvas_several_photos_desktop
import emberr.shared.generated.resources.whatsnew_canvas_share_photos_mobile
import emberr.shared.generated.resources.whatsnew_canvas_undo_mobile
import emberr.shared.generated.resources.whatsnew_canvas_where
import emberr.shared.generated.resources.whatsnew_canvas_zoom
import emberr.shared.generated.resources.whatsnew_code_colors
import emberr.shared.generated.resources.whatsnew_code_copy
import emberr.shared.generated.resources.whatsnew_code_heading
import emberr.shared.generated.resources.whatsnew_code_options
import emberr.shared.generated.resources.whatsnew_code_where
import emberr.shared.generated.resources.whatsnew_colors_description_desktop
import emberr.shared.generated.resources.whatsnew_colors_description_mobile
import emberr.shared.generated.resources.whatsnew_colors_heading
import emberr.shared.generated.resources.whatsnew_colors_where
import emberr.shared.generated.resources.whatsnew_icons_covers
import emberr.shared.generated.resources.whatsnew_icons_heading
import emberr.shared.generated.resources.whatsnew_icons_icons
import emberr.shared.generated.resources.whatsnew_icons_where
import emberr.shared.generated.resources.whatsnew_ics_description
import emberr.shared.generated.resources.whatsnew_ics_heading
import emberr.shared.generated.resources.whatsnew_ics_where
import emberr.shared.generated.resources.whatsnew_images_canvas_desktop
import emberr.shared.generated.resources.whatsnew_images_copy_full_screen_desktop
import emberr.shared.generated.resources.whatsnew_images_description_mobile
import emberr.shared.generated.resources.whatsnew_images_heading
import emberr.shared.generated.resources.whatsnew_images_paste_desktop
import emberr.shared.generated.resources.whatsnew_images_where
import emberr.shared.generated.resources.whatsnew_merge_description
import emberr.shared.generated.resources.whatsnew_merge_heading
import emberr.shared.generated.resources.whatsnew_merge_where
import emberr.shared.generated.resources.whatsnew_others_automatic_links
import emberr.shared.generated.resources.whatsnew_others_credentials_url
import emberr.shared.generated.resources.whatsnew_others_deleted_note
import emberr.shared.generated.resources.whatsnew_others_full_screen_image
import emberr.shared.generated.resources.whatsnew_others_heading
import emberr.shared.generated.resources.whatsnew_others_headings
import emberr.shared.generated.resources.whatsnew_others_linux_window
import emberr.shared.generated.resources.whatsnew_others_reorder_tags
import emberr.shared.generated.resources.whatsnew_others_selfhost_moved
import emberr.shared.generated.resources.whatsnew_others_small_fixes
import emberr.shared.generated.resources.whatsnew_others_trash_closes_pane
import emberr.shared.generated.resources.whatsnew_others_updates_site
import emberr.shared.generated.resources.whatsnew_others_wheel_scrolling
import emberr.shared.generated.resources.whatsnew_others_where
import emberr.shared.generated.resources.whatsnew_paste_copy_out
import emberr.shared.generated.resources.whatsnew_paste_formatting
import emberr.shared.generated.resources.whatsnew_paste_heading
import emberr.shared.generated.resources.whatsnew_paste_keep_formatting_mobile
import emberr.shared.generated.resources.whatsnew_paste_plain_desktop
import emberr.shared.generated.resources.whatsnew_paste_where
import emberr.shared.generated.resources.whatsnew_share_daily_note
import emberr.shared.generated.resources.whatsnew_share_heading
import emberr.shared.generated.resources.whatsnew_share_space
import emberr.shared.generated.resources.whatsnew_share_text
import emberr.shared.generated.resources.whatsnew_share_where
import emberr.shared.generated.resources.whatsnew_shortcuts_description
import emberr.shared.generated.resources.whatsnew_shortcuts_heading
import emberr.shared.generated.resources.whatsnew_shortcuts_where
import emberr.shared.generated.resources.whatsnew_templates_description
import emberr.shared.generated.resources.whatsnew_templates_heading
import emberr.shared.generated.resources.whatsnew_templates_where
import emberr.shared.generated.resources.whatsnew_update_devices_description
import emberr.shared.generated.resources.whatsnew_update_devices_heading
import emberr.shared.generated.resources.whatsnew_update_devices_where
import emberr.shared.generated.resources.whatsnew_vault_export
import emberr.shared.generated.resources.whatsnew_vault_heading
import emberr.shared.generated.resources.whatsnew_vault_where
import org.jetbrains.compose.resources.StringResource

internal class UpdateNotesSection(
    val heading: StringResource,
    val whereToFind: StringResource? = null,
    val description: StringResource? = null,
    val items: List<StringResource> = emptyList(),
    val isNew: Boolean = false,
    val preview: (@Composable () -> Unit)? = null,
    val linkUrl: String? = null
)

internal val CurrentUpdateNotes = listOfNotNull(
    UpdateNotesSection(
        heading = Res.string.whatsnew_update_devices_heading,
        whereToFind = Res.string.whatsnew_update_devices_where,
        preview = { UpdateAllDevicesUpdatePreview() },
        description = Res.string.whatsnew_update_devices_description,
        linkUrl = LATEST_RELEASE_PAGE_URL
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_merge_heading,
        whereToFind = Res.string.whatsnew_merge_where,
        isNew = true,
        preview = { MergeEditsUpdatePreview() },
        description = Res.string.whatsnew_merge_description
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_colors_heading,
        whereToFind = Res.string.whatsnew_colors_where,
        isNew = true,
        preview = { ColorsUpdatePreview() },
        description = if (isDesktopPlatform) {
            Res.string.whatsnew_colors_description_desktop
        } else {
            Res.string.whatsnew_colors_description_mobile
        }
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_paste_heading,
        whereToFind = Res.string.whatsnew_paste_where,
        isNew = true,
        preview = { PasteFormattingUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_paste_formatting,
            if (isDesktopPlatform) {
                Res.string.whatsnew_paste_plain_desktop
            } else {
                Res.string.whatsnew_paste_keep_formatting_mobile
            },
            Res.string.whatsnew_paste_copy_out
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_images_heading,
        whereToFind = Res.string.whatsnew_images_where,
        isNew = true,
        preview = { PasteImagesUpdatePreview() },
        description = if (isDesktopPlatform) null else Res.string.whatsnew_images_description_mobile,
        items = if (isDesktopPlatform) {
            listOf(
                Res.string.whatsnew_images_paste_desktop,
                Res.string.whatsnew_images_canvas_desktop,
                Res.string.whatsnew_images_copy_full_screen_desktop
            )
        } else {
            emptyList()
        }
    ),
    if (isDesktopPlatform) {
        UpdateNotesSection(
            heading = Res.string.whatsnew_shortcuts_heading,
            whereToFind = Res.string.whatsnew_shortcuts_where,
            isNew = true,
            preview = { FormattingShortcutsUpdatePreview() },
            description = Res.string.whatsnew_shortcuts_description
        )
    } else {
        null
    },
    UpdateNotesSection(
        heading = Res.string.whatsnew_code_heading,
        whereToFind = Res.string.whatsnew_code_where,
        preview = { CodeBlocksUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_code_colors,
            Res.string.whatsnew_code_copy,
            Res.string.whatsnew_code_options
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_icons_heading,
        whereToFind = Res.string.whatsnew_icons_where,
        isNew = true,
        preview = { NoteIconsUpdatePreview() },
        items = listOf(
            Res.string.whatsnew_icons_icons,
            Res.string.whatsnew_icons_covers
        )
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_templates_heading,
        whereToFind = Res.string.whatsnew_templates_where,
        isNew = true,
        preview = { TemplatePlaceholdersUpdatePreview() },
        description = Res.string.whatsnew_templates_description
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_canvas_heading,
        whereToFind = Res.string.whatsnew_canvas_where,
        preview = { CanvasUpdatePreview() },
        items = if (isDesktopPlatform) {
            listOf(
                Res.string.whatsnew_canvas_lasso,
                Res.string.whatsnew_canvas_zoom,
                Res.string.whatsnew_canvas_arrows_desktop,
                Res.string.whatsnew_canvas_cards_grow_desktop,
                Res.string.whatsnew_canvas_edge_scroll_desktop,
                Res.string.whatsnew_canvas_several_photos_desktop
            )
        } else {
            listOf(
                Res.string.whatsnew_canvas_lasso,
                Res.string.whatsnew_canvas_undo_mobile,
                Res.string.whatsnew_canvas_zoom,
                Res.string.whatsnew_canvas_arrows_mobile,
                Res.string.whatsnew_canvas_share_photos_mobile
            )
        }
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_calendar_heading,
        whereToFind = Res.string.whatsnew_calendar_where,
        preview = { CalendarUpdatePreview() },
        items = if (isDesktopPlatform) {
            listOf(
                Res.string.whatsnew_calendar_location_desktop,
                Res.string.whatsnew_calendar_repeats,
                Res.string.whatsnew_calendar_delete_several_desktop,
                Res.string.whatsnew_calendar_past_done
            )
        } else {
            listOf(
                Res.string.whatsnew_calendar_location_mobile,
                Res.string.whatsnew_calendar_repeats,
                Res.string.whatsnew_calendar_delete_several_mobile,
                Res.string.whatsnew_calendar_past_done
            )
        }
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_ics_heading,
        whereToFind = Res.string.whatsnew_ics_where,
        isNew = true,
        preview = { CalendarImportUpdatePreview() },
        description = Res.string.whatsnew_ics_description
    ),
    UpdateNotesSection(
        heading = Res.string.whatsnew_vault_heading,
        whereToFind = Res.string.whatsnew_vault_where,
        isNew = true,
        preview = { VaultExportUpdatePreview() },
        description = Res.string.whatsnew_vault_export
    ),
    if (isDesktopPlatform) {
        null
    } else {
        UpdateNotesSection(
            heading = Res.string.whatsnew_share_heading,
            whereToFind = Res.string.whatsnew_share_where,
            preview = { ShareSheetUpdatePreview() },
            items = listOf(
                Res.string.whatsnew_share_daily_note,
                Res.string.whatsnew_share_space,
                Res.string.whatsnew_share_text
            )
        )
    },
    UpdateNotesSection(
        heading = Res.string.whatsnew_others_heading,
        whereToFind = Res.string.whatsnew_others_where,
        items = listOfNotNull(
            Res.string.whatsnew_others_headings,
            Res.string.whatsnew_others_reorder_tags,
            Res.string.whatsnew_others_automatic_links,
            Res.string.whatsnew_others_credentials_url,
            Res.string.whatsnew_others_full_screen_image,
            Res.string.whatsnew_others_selfhost_moved,
            Res.string.whatsnew_others_deleted_note,
            if (isDesktopPlatform) Res.string.whatsnew_others_updates_site else null,
            if (isDesktopPlatform) Res.string.whatsnew_others_wheel_scrolling else null,
            if (isDesktopPlatform) Res.string.whatsnew_others_trash_closes_pane else null,
            if (isLinuxDesktop) Res.string.whatsnew_others_linux_window else null,
            Res.string.whatsnew_others_small_fixes
        )
    )
)
