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

    @Test
    fun theKeyMatchesTheKnownAnswerSoExistingVaultsKeepOpening() {
        val manager = createKeyDerivationManager()

        val key = manager.deriveAesKey(passphrase.copyOf(), salt)

        assertEquals(
            "d65bf139c8c7c482acc43384f10450fb52a3b0693877bb374b9684dd6a17f5c0",
            key.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        )
    }
}
