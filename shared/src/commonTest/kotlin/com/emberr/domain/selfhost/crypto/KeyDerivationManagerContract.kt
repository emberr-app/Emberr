package com.emberr.domain.selfhost.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

abstract class KeyDerivationManagerContract {

    abstract fun createKeyDerivationManager(): KeyDerivationManager

    private val passphrase = "AbCdEfGhJkLmNpQr".toCharArray()
    private val salt = ByteArray(16) { it.toByte() }

    @Test
    fun theSamePassphraseAndSaltAlwaysProduceTheSameKeySoPairedDevicesAgree() {
        val manager = createKeyDerivationManager()

        val firstKey = manager.deriveAesKey(passphrase.copyOf(), salt)
        val secondKey = manager.deriveAesKey(passphrase.copyOf(), salt)

        assertContentEquals(firstKey, secondKey)
    }

    @Test
    fun aDifferentSaltProducesADifferentKey() {
        val manager = createKeyDerivationManager()

        val keyFromOneSalt = manager.deriveAesKey(passphrase.copyOf(), salt)
        val keyFromAnotherSalt = manager.deriveAesKey(passphrase.copyOf(), ByteArray(16) { (it + 1).toByte() })

        assertFalse(keyFromOneSalt.contentEquals(keyFromAnotherSalt))
    }

    @Test
    fun aGeneratedPassphraseIsAcceptedByDerivationWithoutAnyEditing() {
        val manager = createKeyDerivationManager()

        val generated = manager.generatePassphrase()

        assertEquals(32, manager.deriveAesKey(generated.toCharArray(), salt).size)
    }
}
