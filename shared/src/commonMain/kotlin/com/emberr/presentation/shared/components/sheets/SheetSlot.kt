package com.emberr.presentation.shared.components.sheets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Stable
class SheetSlot<T : Any> {
    var shownSheet by mutableStateOf<T?>(null)
        private set
    var isOpen by mutableStateOf(false)
        private set

    fun open(sheet: T) {
        shownSheet = sheet
        isOpen = true
    }

    fun close() {
        isOpen = false
    }
}

@Composable
fun <T : Any> rememberSheetSlot(): SheetSlot<T> = remember { SheetSlot() }
