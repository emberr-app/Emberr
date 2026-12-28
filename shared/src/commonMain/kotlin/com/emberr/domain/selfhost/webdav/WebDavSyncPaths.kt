// The file and folder paths Emberr uses on the user's WebDAV server.
package com.emberr.domain.selfhost.webdav

import io.ktor.http.decodeURLPart

/** The paths of Emberr's files and folders on the WebDAV server; they are already on users' servers, so never rename one. */
object WebDavSyncPaths {
    const val ROOT = "/emberr_sync"
    const val VAULT_FILE = "$ROOT/vault.txt"
    const val MANIFEST_FILE = "$ROOT/manifest.json"
    const val NOTES_DIR = "$ROOT/notes"
    const val DAILY_DIR = "$ROOT/daily"
    const val MEDIA_DIR = "$ROOT/media"
    const val MEDIA_TRASH_DIR = "$ROOT/media_trash"
    const val CHAT_SESSIONS_DIR = "$ROOT/chat_sessions"
    const val CALENDAR_EVENTS_DIR = "$ROOT/calendar_events"
    const val SPACES_FILE = "$ROOT/spaces.json"
    const val FOLDERS_FILE = "$ROOT/folders.json"
    const val CATEGORIES_FILE = "$ROOT/categories.json"
    const val PROPERTY_TAGS_FILE = "$ROOT/property_tags.json"
    const val CUSTOM_PROPERTIES_FILE = "$ROOT/custom_properties.json"
    // Holds task occurrence changes (one day of a repeating to-do), not calendar events. The file
    // keeps its pre-1.3.3 name because users' WebDAV servers already have it, and renaming it
    // would need a server-side move that could lose changes if a sync stopped halfway.
    const val TASK_OCCURRENCE_CHANGES_FILE = "$ROOT/event_exceptions.json"
    const val API_CONFIGS_FILE = "$ROOT/api_configs.json"
    const val BOOKMARK_CATEGORY_ORDER_FILE = "$ROOT/bookmark_category_order.json"
    const val FAVORITE_NOTE_ORDER_FILE = "$ROOT/favorite_note_order.json"
    const val CREDENTIAL_KEYS_FILE = "$ROOT/credential_keys.json"
    const val INBOX_ITEM_STATES_FILE = "$ROOT/inbox_item_states.json"
    const val BIRTHDAY_REMINDER_SETTINGS_FILE = "$ROOT/birthday_reminder_settings.json"
    const val PLUGIN_SETTINGS_FILE = "$ROOT/plugin_settings.json"
    const val NEW_ITEM_DEFAULTS_FILE = "$ROOT/new_item_defaults.json"

    fun notePath(noteId: String) = "$NOTES_DIR/note_$noteId.enc"
    fun dailyPath(spaceId: String, dateString: String) = "$DAILY_DIR/daily_${spaceId}_$dateString.enc"
    fun mediaFolderPath(mediaId: String) = "$MEDIA_DIR/$MEDIA_FOLDER_PREFIX$mediaId/"
    fun trashedMediaFolderPath(mediaId: String) = "$MEDIA_TRASH_DIR/$MEDIA_FOLDER_PREFIX$mediaId/"
    fun mediaPiecePath(mediaId: String, pieceIndex: Int) =
        "${mediaFolderPath(mediaId)}$MEDIA_PIECE_PREFIX${pieceIndex.toString().padStart(5, '0')}$MEDIA_PIECE_SUFFIX"
    fun chatSessionPath(sessionId: String) = "$CHAT_SESSIONS_DIR/chat_$sessionId.enc"
    fun calendarEventPath(eventId: String) = "$CALENDAR_EVENTS_DIR/event_$eventId.enc"
    fun encryptionLabel(remotePath: String) = "emberr-file:$remotePath".encodeToByteArray()

    fun lastPathSegment(href: String): String = href.trimEnd('/').substringAfterLast('/').decodeURLPart()

    fun mediaIdFromFolderName(folderName: String): String? =
        folderName.removePrefix(MEDIA_FOLDER_PREFIX).takeIf { folderName.startsWith(MEDIA_FOLDER_PREFIX) && it.isNotEmpty() }

    fun pieceIndexFromFileName(fileName: String): Int? =
        fileName.takeIf { it.startsWith(MEDIA_PIECE_PREFIX) && it.endsWith(MEDIA_PIECE_SUFFIX) }
            ?.removePrefix(MEDIA_PIECE_PREFIX)
            ?.removeSuffix(MEDIA_PIECE_SUFFIX)
            ?.toIntOrNull()

    private const val MEDIA_FOLDER_PREFIX = "img_"
    private const val MEDIA_PIECE_PREFIX = "piece_"
    private const val MEDIA_PIECE_SUFFIX = ".enc"
}