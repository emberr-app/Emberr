// The keys that app settings are saved under.
package com.emberr.data.local.prefs

/** Names every saved setting, so Android and desktop use the same keys. */
object SyncConstants {
    const val KEY_ACTIVE_SPACE_ID = "active_space_id"
    // Sorting
    const val KEY_SORT_TYPE = "sort_type"
    const val KEY_SORT_ORDER = "sort_order"
    // Desktop State
    /** Holds the open screen saved by versions that kept one for all spaces. */
    const val KEY_LAST_OPENED_STATE = "last_opened_desktop_state"
    const val KEY_OPEN_DESKTOP_TABS_PREFIX = "open_desktop_tabs_"
    // Home section collapse state
    const val KEY_HOME_SECTION_EXPANDED_PREFIX = "home_section_expanded_"
    const val HOME_SECTION_FAVORITES = "favorites"
    const val HOME_SECTION_NOTES = "notes"
    const val HOME_SECTION_RECENTS = "recents"
    const val DEFAULT_HOME_SECTION_EXPANDED = true
    // Calendar
    const val KEY_CALENDAR_VIEW_MODE = "calendar_view_mode"
    const val DEFAULT_CALENDAR_VIEW_MODE = "DAY"
    // Appearance
    const val KEY_THEME_PREFERENCE = "theme_preference"
    const val DEFAULT_THEME_PREFERENCE = "SYSTEM"
    const val KEY_COLOR_THEME_PREFERENCE = "color_theme_preference"
    const val DEFAULT_COLOR_THEME_PREFERENCE = "EMBERR"
    const val KEY_THEMED_TEXT_AND_ICONS = "themed_text_and_icons"
    const val DEFAULT_THEMED_TEXT_AND_ICONS = true
    const val KEY_COLOR_THEME_STRENGTH = "color_theme_strength"
    const val DEFAULT_COLOR_THEME_STRENGTH = 100
    const val KEY_PAPER_TEXTURE_ENABLED = "paper_texture_enabled"
    const val DEFAULT_PAPER_TEXTURE_ENABLED = false
    const val KEY_PAPER_TEXTURE_STRENGTH = "paper_texture_strength"
    const val DEFAULT_PAPER_TEXTURE_STRENGTH = 50
    const val KEY_PAPER_TEXTURE_AREAS = "paper_texture_areas"
    const val DEFAULT_PAPER_TEXTURE_AREAS = "WHOLE_APP"
    const val KEY_FONT_SIZE_PREFERENCE = "font_size_preference"
    const val DEFAULT_FONT_SIZE_PREFERENCE = "DEFAULT"
    const val KEY_INTERFACE_SCALE_PERCENT = "interface_scale_percent"
    const val DEFAULT_INTERFACE_SCALE_PERCENT = 100
    const val KEY_FONT_STYLE_PREFERENCE = "font_style_preference"
    const val DEFAULT_FONT_STYLE_PREFERENCE = "POPPINS"
    const val KEY_TIME_FORMAT_PREFERENCE = "time_format_preference"
    const val DEFAULT_TIME_FORMAT_PREFERENCE = "SYSTEM"
    const val KEY_APP_LANGUAGE_TAG = "app_language_tag"
    const val KEY_FIRST_DAY_OF_WEEK_PREFERENCE = "first_day_of_week_preference"
    const val DEFAULT_FIRST_DAY_OF_WEEK_PREFERENCE = "SYSTEM"
    const val KEY_LOCATION_SUGGESTIONS_ENABLED = "location_suggestions_enabled"
    const val DEFAULT_LOCATION_SUGGESTIONS_ENABLED = true
    const val KEY_TOP_BAR_FADE_STYLE = "top_bar_fade_style"
    const val DEFAULT_TOP_BAR_FADE_STYLE = "BLUR"
    const val KEY_TOP_BAR_FADE_PROGRESSIVE = "top_bar_fade_progressive"
    const val DEFAULT_TOP_BAR_FADE_PROGRESSIVE = true
    const val KEY_SUBNOTE_OPEN_MODE = "subnote_open_mode"
    const val DEFAULT_SUBNOTE_OPEN_MODE = "SIDE_PANEL"
    const val KEY_TEXT_FILE_WIDTH = "text_file_width"
    const val KEY_DESKTOP_NOTE_WIDTH = "desktop_note_width"
    const val FULL_DESKTOP_NOTE_WIDTH = 1400f
    const val DEFAULT_DESKTOP_NOTE_WIDTH = 1000f
    const val KEY_OWN_NOTE_WIDTH_PREFIX = "own_note_width_"
    // AI generation
    const val KEY_AI_GENERATION_MODE = "ai_generation_mode"
    const val DEFAULT_AI_GENERATION_MODE = "LOCAL"
    const val KEY_SELECTED_EXTERNAL_AI_PROVIDER = "selected_external_ai_provider"
    const val DEFAULT_SELECTED_EXTERNAL_AI_PROVIDER = "OPENAI"
    const val KEY_KNOWLEDGE_MODE = "ai_knowledge_mode"
    const val DEFAULT_KNOWLEDGE_MODE = "DEFAULT"
    const val KEY_MAX_OUTPUT_TOKENS = "ai_max_output_tokens"
    const val DEFAULT_MAX_OUTPUT_TOKENS = 1024
    const val KEY_LOCAL_CONTEXT_LENGTH = "ai_local_context_length"
    const val DEFAULT_LOCAL_CONTEXT_LENGTH = 4096
    const val KEY_INSTALLED_LOCAL_MODELS_JSON = "ai_installed_local_models_json"
    const val DEFAULT_INSTALLED_LOCAL_MODELS_JSON = "[]"
    const val KEY_SELECTED_LOCAL_MODEL_FILE_NAME = "ai_selected_local_model_file_name"
    const val KEY_AI_FEATURES_DISABLED = "ai_features_disabled"
    const val DEFAULT_AI_FEATURES_DISABLED = true
    const val KEY_SHOW_SCROLLBAR = "show_scrollbar"
    const val DEFAULT_SHOW_SCROLLBAR = false
    const val KEY_DAILY_NOTES_ENABLED = "daily_notes_enabled"
    const val DEFAULT_DAILY_NOTES_ENABLED = true
    const val KEY_START_ON_HOME = "start_on_home"
    const val DEFAULT_START_ON_HOME = false
    const val KEY_MIC_BUTTON_VISIBLE = "mic_button_visible"
    const val DEFAULT_MIC_BUTTON_VISIBLE = true
    const val KEY_DAILY_QUOTE_VISIBLE = "daily_quote_visible"
    const val DEFAULT_DAILY_QUOTE_VISIBLE = true
    const val KEY_AUTOMATIC_LINKS_ENABLED = "turn_text_into_links"
    const val DEFAULT_AUTOMATIC_LINKS_ENABLED = true
    const val KEY_HIDDEN_OVERVIEW_SECTIONS = "hidden_overview_sections"
    const val KEY_HIDDEN_CALENDAR_CATEGORIES = "hidden_calendar_categories"
    const val KEY_BIRTHDAY_REMINDERS_ENABLED = "birthday_reminders_enabled"
    const val DEFAULT_BIRTHDAY_REMINDERS_ENABLED = true
    const val KEY_BIRTHDAY_REMINDER_MINUTE_OF_DAY = "birthday_reminder_minute_of_day"
    const val DEFAULT_BIRTHDAY_REMINDER_MINUTE_OF_DAY = 9 * 60
    const val KEY_SCHEDULED_BIRTHDAY_REMINDER_IDS = "scheduled_birthday_reminder_ids"
    const val KEY_KEYBOARD_TOOLBAR_ITEMS = "keyboard_toolbar_items"
    const val DEFAULT_KEYBOARD_TOOLBAR_ITEMS = "DEFAULT"
    const val KEY_CUSTOM_WINDOW_FRAME = "custom_window_frame"
    const val DEFAULT_CUSTOM_WINDOW_FRAME = true
    const val KEY_AUTO_HIDE_TITLE_BAR = "auto_hide_title_bar"
    const val DEFAULT_AUTO_HIDE_TITLE_BAR = true
    const val KEY_PANEL_BORDER = "panel_border"
    const val DEFAULT_PANEL_BORDER = true
    const val KEY_PANEL_BORDER_WIDTH = "panel_border_width"
    const val DEFAULT_PANEL_BORDER_WIDTH = 8f
    const val KEY_AUTOMATIC_UPDATE_CHECK = "automatic_update_check"
    const val DEFAULT_AUTOMATIC_UPDATE_CHECK = true
    const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    const val DEFAULT_APP_LOCK_ENABLED = false
    const val KEY_APP_LOCK_DELAY = "app_lock_delay"
    const val DEFAULT_APP_LOCK_DELAY = "ONE_MINUTE"
    const val KEY_SCREEN_SECURITY_ENABLED = "screen_security_enabled"
    const val DEFAULT_SCREEN_SECURITY_ENABLED = false
    const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    const val DEFAULT_ONBOARDING_COMPLETED = false
    const val KEY_LAST_UPDATE_PEEK_VERSION = "last_update_peek_version"
    const val KEY_SAMPLE_NOTES_SEEDED = "sample_notes_seeded"
    const val DEFAULT_SAMPLE_NOTES_SEEDED = false
    const val KEY_SEEDED_TEMPLATE_NOTE_IDS = "seeded_template_note_ids"
    const val KEY_MEDIA_REFERENCE_LIST_BUILT = "media_reference_list_built"
    const val DEFAULT_MEDIA_REFERENCE_LIST_BUILT = false
    // Sync Keys
    const val KEY_SYNC_PUSHED_TIMESTAMP = "last_sync_timestamp"
    const val KEY_SYNC_FETCHED_TIMESTAMP = "last_sync_fetched_timestamp"
    const val KEY_LAN_SYNC_DESKTOP_ID = "lan_sync_desktop_id"
    const val KEY_LAST_SYNCED_DESKTOP_ID = "last_synced_desktop_id"
    const val KEY_LAN_LAST_SYNC_TIMESTAMP = "lan_last_sync_timestamp"
    const val KEY_SELF_HOST_SYNC_TIMESTAMP = "self_host_last_sync_timestamp"
    const val KEY_SELF_HOST_SUPPORTS_ETAGS = "self_host_supports_etags"
    const val KEY_SELF_HOST_MANIFEST_ETAG = "self_host_manifest_etag"
    const val KEY_SELF_HOST_SYNC_NETWORK = "self_host_sync_network"
    const val KEY_CLOUD_SERVER_ADDRESS = "cloud_server_address"
    const val KEY_CLOUD_UNLOCKED = "cloud_unlocked"
    const val KEY_CLOUD_SHOWN_EMAIL = "cloud_shown_email"
    const val KEY_CLOUD_CREDENTIAL_KEY_IDS = "cloud_credential_key_ids"
    const val KEY_SYNC_AUTH_TOKEN = "sync_auth_token"
    const val KEY_SYNC_IP_ADDRESS = "sync_ip_address"
    const val KEY_SYNC_PORT = "sync_port"
    const val KEY_SYNC_ENCRYPTION_KEY = "sync_encryption_key"
    const val KEY_SYNC_PAIRING_CONFIRMED = "sync_pairing_confirmed"
    // Defaults
    const val DEFAULT_PORT = 8080
    const val DEFAULT_DESKTOP_CLOUD_SERVER_ADDRESS = "http://localhost:8080"
    const val DEFAULT_ANDROID_CLOUD_SERVER_ADDRESS = "http://10.0.2.2:8080"
    const val DEFAULT_SORT_TYPE = "LAST_EDITED"
    const val DEFAULT_SORT_ORDER = "DESCENDING"
    // API Routes
    const val ROUTE_FETCH = "/sync/fetch"
    const val ROUTE_PUSH = "/sync/push"
    const val ROUTE_UNPAIR = "/sync/unpair"
    const val ROUTE_HELLO = "/sync/hello"
    // HMAC Auth
    const val HEADER_SYNC_TIMESTAMP = "X-Sync-Timestamp"
    const val HEADER_SYNC_SIGNATURE = "X-Sync-Signature"
    const val HEADER_SYNC_REPLY_SIGNATURE = "X-Sync-Reply-Signature"
    const val HEADER_SYNC_DESKTOP_TIME = "X-Sync-Desktop-Time"
    const val HEADER_SYNC_MEDIA_REQUEST = "X-Sync-Media-Request"
    const val HEADER_SYNC_SCHEMA_VERSION = "X-Sync-Schema-Version"
    const val MAX_REQUEST_AGE_MS = 30_000L
    // Bookmarks
    const val KEY_BOOKMARK_CATEGORY_ORDER_JSON = "bookmark_category_order_json"
    const val DEFAULT_BOOKMARK_CATEGORY_ORDER_JSON = ""
    // Favorites
    const val KEY_FAVORITE_NOTE_ORDER_JSON = "favorite_note_order_json"
    const val DEFAULT_FAVORITE_NOTE_ORDER_JSON = ""
    // Folder tree
    const val KEY_EXPANDED_FOLDER_IDS_JSON = "expanded_folder_ids_json"
    const val DEFAULT_EXPANDED_FOLDER_IDS_JSON = ""
    // Canvas
    const val KEY_CANVAS_VIEW_POSITION_PREFIX = "canvas_view_position_"
    const val KEY_CANVAS_DOT_GRID_VISIBLE_PREFIX = "canvas_dot_grid_visible_"
    const val KEY_CANVAS_TOOL_SETTINGS_PREFIX = "canvas_tool_settings_"
    const val KEY_PASSWORD_GENERATOR_OPTIONS = "password_generator_options"
    const val KEY_TASKS_GROUPING = "tasks_grouping"
    const val KEY_TABLE_LAYOUT_PREFIX = "table_layout_"
    const val KEY_COVER_IMAGE_POSITION_PREFIX = "cover_image_position_"

    fun coverImagePositionKey(noteId: String, coverImagePath: String): String =
        KEY_COVER_IMAGE_POSITION_PREFIX + noteId + "_" + coverImagePath

    const val KEY_COVER_IMAGE_HORIZONTAL_POSITION_PREFIX = "cover_image_horizontal_position_"

    /** Returns the settings key that holds how far left or right a note's cover image is moved. */
    fun coverImageHorizontalPositionKey(noteId: String, coverImagePath: String): String =
        KEY_COVER_IMAGE_HORIZONTAL_POSITION_PREFIX + noteId + "_" + coverImagePath
}