package com.emberr.domain.media

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaReferenceIndexIconTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()

    private val settings: SettingsManager = stubOf { methodName ->
        when (methodName) {
            "isMediaReferenceListBuilt" -> true
            else -> error("These tests do not expect SettingsManager.$methodName to be called")
        }
    }
    private val noteRepositoryThatIsNeverRead: NoteRepository = stubOf { methodName ->
        error("These tests do not expect NoteRepository.$methodName to be called")
    }

    private val index = MediaReferenceIndex(
        noteRepository = noteRepositoryThatIsNeverRead,
        noteDao = appDatabase.noteDao(),
        canvasDao = appDatabase.canvasDao(),
        mediaReferenceDao = appDatabase.mediaReferenceDao(),
        settingsManager = settings
    )

    @AfterTest
    fun closeDatabase() {
        appDatabase.close()
    }

    private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name)
            }
        } as T

    private suspend fun insertNote(noteId: String, icon: String) {
        appDatabase.noteDao().insertOrUpdateMetadata(
            NoteMetadataEntity(
                noteId = noteId,
                title = "Note",
                folderId = null,
                isDaily = false,
                dateString = null,
                createdAt = 1L,
                updatedAt = 1L,
                filePath = "",
                icon = icon
            )
        )
    }

    @Test
    fun anUploadedIconImageCountsAsUsedSoCleanupAndSyncKeepIt() = runTest {
        insertNote("note-with-photo-icon", "image:media_icon.png")
        insertNote("note-with-pack-icon", "reicon:outline:Leaf")
        insertNote("note-with-emoji-icon", "🌿")

        assertEquals(setOf("media_icon.png"), index.loadReferencedFileNames())
    }

    @Test
    fun anUploadedIconImageBelongsToItsNoteForCloudUploads() = runTest {
        insertNote("note-with-photo-icon", "image:media_icon.png")

        assertEquals(mapOf("note-with-photo-icon" to setOf("media_icon.png")), index.loadReferencedFileNamesByNoteId())
    }
}
