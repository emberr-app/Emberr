package com.emberr.domain.selfhost.webdav

import kotlin.test.Test
import kotlin.test.assertEquals

class WebDavSyncPathsTest {

    @Test
    fun theRemoteLayoutIsExactlyWhatEarlierReleasesWrote() {
        assertEquals("/emberr_sync", WebDavSyncPaths.ROOT)
        assertEquals("/emberr_sync/vault.txt", WebDavSyncPaths.VAULT_FILE)
        assertEquals("/emberr_sync/manifest.json", WebDavSyncPaths.MANIFEST_FILE)
        assertEquals("/emberr_sync/spaces.json", WebDavSyncPaths.SPACES_FILE)
        assertEquals("/emberr_sync/folders.json", WebDavSyncPaths.FOLDERS_FILE)
        assertEquals("/emberr_sync/categories.json", WebDavSyncPaths.CATEGORIES_FILE)
        assertEquals("/emberr_sync/api_configs.json", WebDavSyncPaths.API_CONFIGS_FILE)
    }

    @Test
    fun taskOccurrenceChangesFileKeepsItsOldNameSoExistingServersStillReadIt() {
        assertEquals("/emberr_sync/event_exceptions.json", WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE)
    }

    @Test
    fun eachKindOfRecordGetsItsOwnPrefixedEncryptedFile() {
        assertEquals("/emberr_sync/notes/note_note-1.enc", WebDavSyncPaths.notePath("note-1"))
        assertEquals(
            "/emberr_sync/daily/daily_space-1_2026-01-01.enc",
            WebDavSyncPaths.dailyPath("space-1", "2026-01-01")
        )
        assertEquals("/emberr_sync/media/img_media-1/", WebDavSyncPaths.mediaFolderPath("media-1"))
        assertEquals("/emberr_sync/chat_sessions/chat_chat-1.enc", WebDavSyncPaths.chatSessionPath("chat-1"))
        assertEquals("/emberr_sync/calendar_events/event_event-1.enc", WebDavSyncPaths.calendarEventPath("event-1"))
    }

    @Test
    fun aTrashedFileKeepsItsFolderNameInsideTheTrash() {
        assertEquals("/emberr_sync/media_trash/img_media-1/", WebDavSyncPaths.trashedMediaFolderPath("media-1"))
    }

    @Test
    fun piecesAreNumberedInsideTheirFileFolder() {
        assertEquals("/emberr_sync/media/img_media-1/piece_00000.enc", WebDavSyncPaths.mediaPiecePath("media-1", 0))
        assertEquals("/emberr_sync/media/img_media-1/piece_00042.enc", WebDavSyncPaths.mediaPiecePath("media-1", 42))
    }

    @Test
    fun aPieceNameReadsBackAsItsNumber() {
        val pieceFileName = WebDavSyncPaths.lastPathSegment(WebDavSyncPaths.mediaPiecePath("media-1", 42))

        assertEquals(42, WebDavSyncPaths.pieceIndexFromFileName(pieceFileName))
    }

    @Test
    fun namesThatAreNotPiecesAreIgnored() {
        assertEquals(null, WebDavSyncPaths.pieceIndexFromFileName("img_media-1"))
        assertEquals(null, WebDavSyncPaths.pieceIndexFromFileName("piece_abc.enc"))
        assertEquals(null, WebDavSyncPaths.pieceIndexFromFileName("piece_00001.enc.tmp"))
    }

    @Test
    fun aFileFolderNameReadsBackAsItsMediaFileName() {
        val folderName = WebDavSyncPaths.lastPathSegment(WebDavSyncPaths.mediaFolderPath("voice_1.wav"))

        assertEquals("voice_1.wav", WebDavSyncPaths.mediaIdFromFolderName(folderName))
    }

    @Test
    fun foldersThatAreNotMediaFoldersAreIgnored() {
        assertEquals(null, WebDavSyncPaths.mediaIdFromFolderName("media"))
        assertEquals(null, WebDavSyncPaths.mediaIdFromFolderName("img_"))
    }

    @Test
    fun theLastPartOfAServerAddressIsReadEvenWithAServerPrefixAndEncodedCharacters() {
        assertEquals(
            "img_my photo.jpg",
            WebDavSyncPaths.lastPathSegment("/remote.php/dav/files/ben/emberr_sync/media/img_my%20photo.jpg/")
        )
    }

    @Test
    fun theLabelTiedToEachFileKeepsTheFormatExistingFilesWereLockedWith() {
        assertEquals(
            "emberr-file:/emberr_sync/notes/note_note-1.enc",
            WebDavSyncPaths.encryptionLabel(WebDavSyncPaths.notePath("note-1")).decodeToString()
        )
    }
}
