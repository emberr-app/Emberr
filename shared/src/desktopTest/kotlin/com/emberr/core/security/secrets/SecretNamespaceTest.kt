package com.emberr.core.security.secrets

import kotlin.test.Test
import kotlin.test.assertEquals

class SecretNamespaceTest {

    @Test
    fun releaseBuildKeepsTheOriginalKeyringNames() {
        assertEquals("EmberrAiKeyVault", SecretNamespace.AiProviders.keyringServiceNameFor(isDebugBuild = false))
        assertEquals("EmberrSelfHostSyncVault", SecretNamespace.SelfHostSync.keyringServiceNameFor(isDebugBuild = false))
        assertEquals("EmberrAppVault", SecretNamespace.AppSettings.keyringServiceNameFor(isDebugBuild = false))
        assertEquals("EmberrCloudVault", SecretNamespace.EmberrCloud.keyringServiceNameFor(isDebugBuild = false))
    }
}
