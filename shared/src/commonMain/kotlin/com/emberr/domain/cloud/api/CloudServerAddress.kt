// Checks the Emberr Cloud server address typed in debug builds and picks the one the app uses.
package com.emberr.domain.cloud.api

import io.ktor.http.parseUrl

private const val RELEASE_CLOUD_SERVER_ADDRESS = "https://api.emberr.app"

/** Returns the saved address in debug builds and the real server in every other build. */
fun cloudServerAddressToUse(isDebugBuild: Boolean, savedAddress: String): String =
    if (isDebugBuild) savedAddress else RELEASE_CLOUD_SERVER_ADDRESS

/** Returns the typed address without spaces and closing slashes, or null when it is not a web address. */
fun normalizedCloudServerAddress(enteredAddress: String): String? {
    val address = enteredAddress.trim().trimEnd('/')
    val startsWithWebScheme = address.startsWith("http://", ignoreCase = true) ||
        address.startsWith("https://", ignoreCase = true)
    if (!startsWithWebScheme || parseUrl(address) == null) return null
    return address
}
