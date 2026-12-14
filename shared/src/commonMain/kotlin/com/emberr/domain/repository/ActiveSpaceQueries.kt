package com.emberr.domain.repository

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> ActiveSpaceStore.inActiveSpace(scopedQuery: (String) -> Flow<T>): Flow<T> =
    activeSpaceId.flatMapLatest { spaceId -> scopedQuery(spaceId) }

@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> ActiveSpaceStore.inActiveSpaceAndAccount(scopedQuery: (List<String>) -> Flow<T>): Flow<T> =
    activeSpaceId.flatMapLatest { spaceId -> scopedQuery(listOf(spaceId, ACCOUNT_SPACE_ID)) }

internal fun ActiveSpaceStore.activeSpaceAndAccountIds(): List<String> = listOf(currentActiveSpaceId(), ACCOUNT_SPACE_ID)
