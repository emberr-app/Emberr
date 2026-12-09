package com.emberr.domain.blockposition

import kotlinx.serialization.Serializable

@Serializable
data class SavedBlockPosition(
    val blockId: String,
    val position: String,
    val movedAt: Long,
)
