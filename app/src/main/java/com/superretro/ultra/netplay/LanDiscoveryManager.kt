package com.superretro.ultra.netplay

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LanRoomInfo(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val gameTitle: String,
    val consoleId: String,
    val romHash: String,
    val hostPlayer: String
)

class LanDiscoveryManager(context: Context) {

    private val nsdManager: NsdManager? =
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val _discoveredRooms = MutableStateFlow<List<LanRoomInfo>>(emptyList())
    val discoveredRooms: StateFlow<List<LanRoomInfo>> = _discoveredRooms.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun registerHostRoom(
        roomName: String,
        port: Int,
        gameTitle: String,
        consoleId: String,
        romHash: String,
        hostPlayer: String
    ) {
        unregisterHostRoom()
        val mgr = nsdManager ?: return

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = roomName.take(32)
            serviceType = SERVICE_TYPE
            setPort(port)
            setAttribute("game", gameTitle.take(40))
            setAttribute("console", consoleId)
            setAttribute("hash", romHash)
            setAttribute("host", hostPlayer.take(24))
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        try {
            mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
        }
    }

    fun unregisterHostRoom() {
        val listener = registrationListener ?: return
        registrationListener = null
        try {
            nsdManager?.unregisterService(listener)
        } catch (_: Exception) {
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        val mgr = nsdManager ?: return
        _discoveredRooms.value = emptyList()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isScanning.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_superretro")) return
                @Suppress("DEPRECATION")
                mgr.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val ip = resolved.host?.hostAddress ?: return
                        val attrs = resolved.attributes
                        val room = LanRoomInfo(
                            serviceName = resolved.serviceName,
                            hostAddress = ip,
                            port = resolved.port,
                            gameTitle = attrs["game"]?.let { String(it) } ?: resolved.serviceName,
                            consoleId = attrs["console"]?.let { String(it) } ?: "sr16",
                            romHash = attrs["hash"]?.let { String(it) } ?: "",
                            hostPlayer = attrs["host"]?.let { String(it) } ?: "Host"
                        )
                        val current = _discoveredRooms.value.filterNot {
                            it.hostAddress == room.hostAddress && it.port == room.port
                        }
                        _discoveredRooms.value = current + room
                    }
                })
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredRooms.value = _discoveredRooms.value.filterNot {
                    it.serviceName == service.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isScanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
        }

        discoveryListener = listener
        try {
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
            _isScanning.value = false
        }
    }

    fun stopDiscovery() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        _isScanning.value = false
        try {
            nsdManager?.stopServiceDiscovery(listener)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val SERVICE_TYPE = "_superretro._udp."
    }
}
