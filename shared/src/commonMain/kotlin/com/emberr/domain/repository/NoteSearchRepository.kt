package com.emberr.domain.repository

import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteSearchResult
import kotlinx.coroutines.flow.Flow

interface NoteSearchRepository {
    suspend fun parentTitlesOfSubNotes(notes: List<NoteMetadataEntity>): Map<String, String>
    fun searchDailyNotes(query: String): Flow<List<NoteMetadataEntity>>
    suspend fun searchNoteTitlesAndSnippets(query: String): List<NoteSearchResult>
    suspend fun searchNotes(query: String): List<NoteSearchResult>
}
