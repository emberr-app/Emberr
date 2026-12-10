package com.emberr.presentation.settings.data.importer

import androidx.compose.runtime.Composable

@Composable
expect fun rememberImportFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit

@Composable
expect fun rememberBackupFilePicker(onFilePicked: (String) -> Unit): () -> Unit

@Composable
expect fun rememberCalendarFilePicker(onFilePicked: (String) -> Unit): () -> Unit
