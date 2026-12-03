package com.emberr.presentation.sync

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.UUID

private const val MOST_ADDRESSES_IN_PAIRING_CODE = 4
private const val ANY_ADDRESS_OUTSIDE_THE_HOME_NETWORK = "192.0.2.1"
private const val UNUSED_PORT = 9

private val virtualAdapterNameStarts = listOf(
    "docker", "br-", "vnet", "virbr", "veth", "vmnet", "vboxnet", "bridge",
    "tun", "tap", "wg", "utun", "ppp", "ipsec", "tailscale", "zt"
)

private val virtualAdapterDescriptionWords = listOf(
    "virtual", "vpn", "tunnel", "wintun", "wireguard", "tap-windows", "hyper-v", "vmware",
    "virtualbox", "tailscale", "zerotier", "nordlynx", "mullvad", "wsl"
)

private data class AdapterAddress(val address: String, val looksVirtual: Boolean)

actual fun getLocalNetworkAddresses(): List<String> {
    val defaultAddress = addressTheComputerUsesByDefault()
    return try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { adapter ->
                val looksVirtual = adapter.looksVirtual()
                adapter.inetAddresses.toList()
                    .filter { it is Inet4Address && it.isSiteLocalAddress }
                    .map { AdapterAddress(it.hostAddress, looksVirtual) }
            }
            .sortedWith(
                compareBy<AdapterAddress>(
                    { it.looksVirtual },
                    { it.address != defaultAddress },
                    { homeNetworkRank(it.address) }
                )
            )
            .map { it.address }
            .distinct()
            .take(MOST_ADDRESSES_IN_PAIRING_CODE)
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }
}

private fun addressTheComputerUsesByDefault(): String? = try {
    DatagramSocket().use { socket ->
        socket.connect(InetAddress.getByName(ANY_ADDRESS_OUTSIDE_THE_HOME_NETWORK), UNUSED_PORT)
        socket.localAddress.hostAddress
    }
} catch (e: Exception) {
    null
}

private fun NetworkInterface.looksVirtual(): Boolean {
    val adapterName = name.lowercase()
    val adapterDescription = displayName.orEmpty().lowercase()
    return isVirtual ||
            runCatching { isPointToPoint }.getOrDefault(false) ||
            virtualAdapterNameStarts.any { adapterName.startsWith(it) } ||
            virtualAdapterDescriptionWords.any { adapterDescription.contains(it) }
}

private fun homeNetworkRank(address: String): Int = when {
    address.startsWith("192.168.") -> 0
    address.startsWith("10.") -> 1
    address.startsWith("172.") -> 2
    else -> 3
}

actual fun generateSecureToken(): String {
    return UUID.randomUUID().toString()
}
