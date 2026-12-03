package com.emberr.domain.sync

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncPairingDataTest {

    private val scannerJson = Json { ignoreUnknownKeys = true }

    @Test
    fun qrCodeFromAnOlderDesktopStillGivesItsOneAddress() {
        val olderQrCode = """{"ipAddress":"192.168.1.7","port":8089,"authToken":"token","encryptionKey":"key"}"""

        val pairingData = scannerJson.decodeFromString<SyncPairingData>(olderQrCode)

        assertEquals(listOf("192.168.1.7"), pairingData.allIpAddresses)
    }

    @Test
    fun qrCodeWithSeveralAddressesTriesTheMainAddressFirst() {
        val newerQrCode = Json.encodeToString(
            SyncPairingData(
                ipAddress = "192.168.1.7",
                port = 8089,
                authToken = "token",
                encryptionKey = "key",
                otherIpAddresses = listOf("172.20.0.1", "192.168.1.7", "10.8.0.2")
            )
        )

        val pairingData = scannerJson.decodeFromString<SyncPairingData>(newerQrCode)

        assertEquals(listOf("192.168.1.7", "172.20.0.1", "10.8.0.2"), pairingData.allIpAddresses)
    }
}
