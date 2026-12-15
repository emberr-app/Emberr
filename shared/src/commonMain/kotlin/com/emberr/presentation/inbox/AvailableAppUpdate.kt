package com.emberr.presentation.inbox

import androidx.compose.runtime.Composable

class AvailableAppUpdate(val version: String, val open: () -> Unit)

@Composable
expect fun rememberAvailableAppUpdate(): AvailableAppUpdate?
