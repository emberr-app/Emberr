package com.emberr.presentation.settings.data.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

private val importPickerMimeTypes = arrayOf(
    "text/*",
    "application/json",
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream"
)

private val backupPickerMimeTypes = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream"
)

private val calendarPickerMimeTypes = arrayOf(
    "text/calendar",
    "text/x-vcalendar",
    "application/ics",
    "application/zip",
    "application/x-zip-compressed",
    "text/plain",
    "application/octet-stream"
)

@Composable
actual fun rememberImportFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        onFilesPicked(uris.map { uri -> uri.toString() })
    }
    return { launcher.launch(importPickerMimeTypes) }
}

@Composable
actual fun rememberBackupFilePicker(onFilePicked: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onFilePicked(it.toString()) }
    }
    return { launcher.launch(backupPickerMimeTypes) }
}

@Composable
actual fun rememberCalendarFilePicker(onFilePicked: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onFilePicked(it.toString()) }
    }
    return { launcher.launch(calendarPickerMimeTypes) }
}
