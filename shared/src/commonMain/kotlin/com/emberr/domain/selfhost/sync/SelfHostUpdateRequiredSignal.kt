// Remembers that the self-hosted server holds data only a newer Emberr can read.
package com.emberr.domain.selfhost.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tells the screens that Emberr must be updated before it can sync again. */
object SelfHostUpdateRequiredSignal {
    private val _isUpdateRequired = MutableStateFlow(false)
    val isUpdateRequired = _isUpdateRequired.asStateFlow()

    private val _shouldShowDialog = MutableStateFlow(false)
    val shouldShowDialog = _shouldShowDialog.asStateFlow()

    fun markUpdateRequired() {
        if (_isUpdateRequired.compareAndSet(expect = false, update = true)) {
            _shouldShowDialog.value = true
        }
    }

    fun dismissDialog() {
        _shouldShowDialog.value = false
    }

    /** Forgets the warning, for when another set of data opens. */
    fun forget() {
        _isUpdateRequired.value = false
        _shouldShowDialog.value = false
    }
}
