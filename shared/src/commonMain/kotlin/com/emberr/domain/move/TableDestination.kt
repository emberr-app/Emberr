// A table a row or note can be moved into.
package com.emberr.domain.move

/** One table in a space: its id and its title, blank when untitled. */
data class TableDestination(
    val databaseId: String,
    val spaceId: String,
    val title: String
)
