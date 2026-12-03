package com.emberr.domain.sync.discovery

import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.domain.sync.discoveryServiceTypeFor
import com.emberr.presentation.sync.getLocalNetworkAddresses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetAddress
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo
import kotlin.time.Duration.Companion.seconds

private val ADDRESS_CHECK_INTERVAL = 30.seconds

class DesktopDiscoveryManager : SyncDiscoveryManager {
    private val announceLock = Any()
    private val addressWatchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var jmdns: JmDNS? = null
    @Volatile
    private var announcedAddress: String? = null
    private var addressWatch: Job? = null
    override val discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())

    override fun startBroadcasting(port: Int, deviceName: String) {
        synchronized(announceLock) { announce(port, deviceName, getLocalNetworkAddresses().firstOrNull()) }

        addressWatch?.cancel()
        addressWatch = addressWatchScope.launch {
            while (isActive) {
                delay(ADDRESS_CHECK_INTERVAL)
                val currentAddress = getLocalNetworkAddresses().firstOrNull()
                if (currentAddress == null || currentAddress == announcedAddress) continue

                synchronized(announceLock) {
                    if (isActive) {
                        stopAnnouncing()
                        announce(port, deviceName, currentAddress)
                    }
                }
            }
        }
    }

    private fun announce(port: Int, deviceName: String, bestAddress: String?) {
        try {
            val inetAddress = bestAddress?.let(InetAddress::getByName) ?: InetAddress.getLocalHost()
            jmdns = JmDNS.create(inetAddress)

            val serviceInfo = ServiceInfo.create(
                discoveryServiceTypeFor(DesktopAppStorage.isDebugBuild) + "local.",
                deviceName,
                port,
                "Emberr Desktop Sync Server"
            )

            jmdns?.registerService(serviceInfo)
            announcedAddress = bestAddress
            println("Broadcasting Emberr Sync on ${inetAddress.hostAddress}:$port")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopAnnouncing() {
        jmdns?.unregisterAllServices()
        jmdns?.close()
        jmdns = null
        announcedAddress = null
    }

    override fun stopBroadcasting() {
        addressWatch?.cancel()
        addressWatch = null
        synchronized(announceLock) { stopAnnouncing() }
    }

    override fun startScanning() { /* Not needed for Desktop */ }
    override fun stopScanning() { /* Not needed for Desktop */ }
}
