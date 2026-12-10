package com.emberr.presentation.settings.data.importer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun Modifier.importFileDropTarget(
    isEnabled: Boolean,
    onFilesDropped: (List<String>) -> Unit,
    onDragOverChange: (Boolean) -> Unit
): Modifier = this
