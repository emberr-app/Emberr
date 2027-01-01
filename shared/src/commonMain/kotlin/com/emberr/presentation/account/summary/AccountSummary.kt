// What the rest of the app shows about the Emberr account.
package com.emberr.presentation.account.summary

/** The signed-in account in short; the email is null while nobody is signed in. */
data class AccountSummary(
    val isAccountAvailable: Boolean = false,
    val email: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null
)
