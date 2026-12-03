package com.emberr.presentation.sync

import java.net.NetworkInterface
import java.util.Collections
import java.util.UUID

actual fun getLocalNetworkAddresses(): List<String> {
    try {
        val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
        for (intf in interfaces) {
            val addrs = Collections.list(intf.inetAddresses)
            for (addr in addrs) {
                if (!addr.isLoopbackAddress) {
                    val sAddr = addr.hostAddress ?: continue
                    if (sAddr.contains('.')) {
                        return listOf(sAddr)
                    }
                }
            }
        }
    } catch (e: Exception) {
        return emptyList()
    }
    return emptyList()
}

actual fun generateSecureToken(): String {
    return UUID.randomUUID().toString()
}