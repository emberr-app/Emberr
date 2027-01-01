// Checks which server address the app sends cloud requests to.
package com.emberr.domain.cloud.api

import kotlin.test.Test
import kotlin.test.assertEquals

/** Covers the choice between the saved address and the real server. */
class CloudServerAddressTest {

    /** A release build goes to the real server even when another address is saved. */
    @Test
    fun onlyDebugBuildsUseTheSavedAddress() {
        val savedAddress = "http://192.168.1.20:8090"

        assertEquals("https://api.emberr.app", cloudServerAddressToUse(isDebugBuild = false, savedAddress = savedAddress))
        assertEquals(savedAddress, cloudServerAddressToUse(isDebugBuild = true, savedAddress = savedAddress))
    }
}
