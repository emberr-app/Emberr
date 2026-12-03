package com.emberr.domain.sync

import kotlinx.serialization.Serializable

@Serializable
data class SyncPairingData(
    val ipAddress: String,
    val port: Int,
    val authToken: String,
    val encryptionKey: String,
    val otherIpAddresses: List<String> = emptyList()
) {
    val allIpAddresses: List<String>
        get() = (listOf(ipAddress) + otherIpAddresses).distinct()
}
