// Decides which notes can be favorited: notes of daily pages live in the account space, which no Favorites list shows.
package com.emberr.domain.favorites

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteMetadataEntity

/** True for notes a space's Favorites list can show, false for notes that belong to daily pages. */
fun NoteMetadataEntity.canBeFavorited(): Boolean = spaceId != ACCOUNT_SPACE_ID
