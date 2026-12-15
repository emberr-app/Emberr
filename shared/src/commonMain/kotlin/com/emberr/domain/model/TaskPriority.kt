// The priority levels a to-do can have.
package com.emberr.domain.model

/** How important a to-do is, from none to high; saved by name in the to-do's block. */
enum class TaskPriority {
    NONE, LOW, MEDIUM, HIGH;

    companion object {
        /** The level saved under this name, or NONE for a name this version doesn't know, such as one from a newer app. */
        fun named(name: String?): TaskPriority = entries.firstOrNull { it.name == name } ?: NONE
    }
}
