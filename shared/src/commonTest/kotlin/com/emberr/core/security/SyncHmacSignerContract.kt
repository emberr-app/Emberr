package com.emberr.core.security

import kotlin.test.Test
import kotlin.test.assertEquals

abstract class SyncHmacSignerContract {

    abstract fun createSigner(): SyncHmacSigner

    private val secret = "pairing-secret"
    private val message = "a sync request".encodeToByteArray()

    @Test
    fun aSignatureMatchesTheOneTheOtherPlatformWouldProduce() {
        val signer = createSigner()

        assertEquals(
            CryptoGoldenFixtures.EXPECTED_SIGNATURE,
            signer.sign(
                message = CryptoGoldenFixtures.SIGNED_MESSAGE.encodeToByteArray(),
                secretKey = CryptoGoldenFixtures.SIGNING_SECRET
            )
        )
    }
}
