package com.superretro.ultra.netplay

import android.content.Context
import android.net.wifi.WifiManager
import com.superretro.ultra.domain.model.GameRom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class NetplayRole(val label: String) {
    NONE("Sin sesión"),
    HOST("Anfitrión (P1)"),
    CLIENT("Invitado (P2)")
}

data class NetplayTelemetry(
    val active: Boolean = false,
    val connected: Boolean = false,
    val role: NetplayRole = NetplayRole.NONE,
    val roomName: String = "",
    val localIpPort: String = "",
    val peerAddress: String = "",
    val remotePlayerName: String = "",
    val onlineRoomCode: String = "",
    val connectionType: String = "LAN",
    val pingMs: Int = 0,
    val rollbackCount: Int = 0,
    val activeRomId: String = "",
    val statusNote: String = "Listo para jugar en Wi-Fi / LAN"
)

private data class FrameSnapshot(
    val frame: Int,
    val stateBytes: ByteArray,
    val localButtons: Int,
    val localLx: Int,
    val localLy: Int,
    val localRx: Int,
    val localRy: Int,
    val predictedRemoteButtons: Int
)

class RollbackNetplayEngine(
    private val context: Context,
    private val discoveryManager: LanDiscoveryManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _telemetry = MutableStateFlow(NetplayTelemetry())
    val telemetry: StateFlow<NetplayTelemetry> = _telemetry.asStateFlow()

    private var transport: NetplayTransport? = null
    private var ioJob: Job? = null
    private var pingJob: Job? = null
    private var peerEndpoint: InetSocketAddress? = null

    private var localPortIndex = 0
    private var remotePortIndex = 1
    private var currentFrame = 0
    private val rollbackCounter = AtomicInteger(0)

    private val confirmedRemoteInputs = ConcurrentHashMap<Int, NetplayPacket.InputFrame>()
    private val frameHistory = HashMap<Int, FrameSnapshot>()
    @Volatile private var pendingRollbackFrame: Int = -1
    @Volatile private var lastKnownRemoteButtons: Int = 0
    @Volatile private var pendingStateSync: ByteArray? = null

    private val syncChunkBuffer = ConcurrentHashMap<Int, ByteArray>()
    private var expectedSyncChunks = 0
    private var syncTargetFrame = 0

    fun isSessionActive(): Boolean = _telemetry.value.active

    fun startHostSession(rom: GameRom, playerName: String, udpPort: Int = 55435) {
        stopSession()
        val udp = try {
            UdpNetplayTransport(udpPort)
        } catch (_: Exception) {
            UdpNetplayTransport(0)
        }
        transport = udp
        localPortIndex = 0
        remotePortIndex = 1
        currentFrame = 0
        rollbackCounter.set(0)
        confirmedRemoteInputs.clear()
        frameHistory.clear()
        pendingRollbackFrame = -1
        lastKnownRemoteButtons = 0

        val ip = getLocalLanIp() ?: "127.0.0.1"
        val roomName = "${rom.cleanTitle} (${playerName.take(10)})"

        discoveryManager.registerHostRoom(
            roomName = roomName,
            port = udp.localPort,
            gameTitle = rom.cleanTitle,
            consoleId = rom.console.id,
            romHash = rom.crc32,
            hostPlayer = playerName
        )

        _telemetry.value = NetplayTelemetry(
            active = true,
            connected = false,
            role = NetplayRole.HOST,
            roomName = roomName,
            localIpPort = "$ip:${udp.localPort}",
            activeRomId = rom.id,
            statusNote = "Sala LAN abierta en $ip:${udp.localPort}. Esperando Jugador 2..."
        )

        startLoops(playerName, rom)
    }

    fun joinRoom(host: String, port: Int, rom: GameRom, playerName: String) {
        stopSession()
        val udp = UdpNetplayTransport(0)
        transport = udp
        localPortIndex = 1
        remotePortIndex = 0
        currentFrame = 0
        rollbackCounter.set(0)
        confirmedRemoteInputs.clear()
        frameHistory.clear()
        pendingRollbackFrame = -1
        lastKnownRemoteButtons = 0

        val target = UdpNetplayTransport.parseAddress(host, port)
        peerEndpoint = target

        _telemetry.value = NetplayTelemetry(
            active = true,
            connected = false,
            role = NetplayRole.CLIENT,
            roomName = "Conectando a $host:$port",
            peerAddress = "$host:$port",
            activeRomId = rom.id,
            statusNote = "Enviando solicitud HELLO a $host:$port..."
        )

        startLoops(playerName, rom)
        scope.launch {
            repeat(5) {
                if (!_telemetry.value.active || _telemetry.value.connected) return@launch
                udp.send(
                    NetplayPacket.Hello(
                        roomId = "lan",
                        playerName = playerName,
                        romHash = rom.crc32,
                        consoleId = rom.console.id
                    ),
                    target
                )
                delay(400)
            }
        }
    }

    fun startOnlineHost(
        relayUrl: String,
        roomCode: String,
        rom: GameRom,
        playerName: String
    ): Result<Unit> = runCatching {
        stopSession()
        val normalizedCode = OnlineRoomCode.normalize(roomCode)
        val relay = RelayNetplayTransport(relayUrl, normalizedCode, "host")
        prepareSession(relay, isHost = true)
        peerEndpoint = ONLINE_RELAY_ENDPOINT

        _telemetry.value = NetplayTelemetry(
            active = true,
            connected = false,
            role = NetplayRole.HOST,
            roomName = "Sala online $normalizedCode",
            peerAddress = "Relay cifrado",
            onlineRoomCode = normalizedCode,
            connectionType = "ONLINE",
            activeRomId = rom.id,
            statusNote = "Sala online $normalizedCode creada. Comparte el código con Jugador 2."
        )
        startLoops(playerName, rom)
    }

    fun joinOnlineRoom(
        relayUrl: String,
        roomCode: String,
        rom: GameRom,
        playerName: String
    ): Result<Unit> = runCatching {
        stopSession()
        val normalizedCode = OnlineRoomCode.normalize(roomCode)
        val relay = RelayNetplayTransport(relayUrl, normalizedCode, "client")
        prepareSession(relay, isHost = false)
        peerEndpoint = ONLINE_RELAY_ENDPOINT

        _telemetry.value = NetplayTelemetry(
            active = true,
            connected = false,
            role = NetplayRole.CLIENT,
            roomName = "Sala online $normalizedCode",
            peerAddress = "Relay cifrado",
            onlineRoomCode = normalizedCode,
            connectionType = "ONLINE",
            activeRomId = rom.id,
            statusNote = "Conectando a la sala online $normalizedCode..."
        )
        startLoops(playerName, rom)
        scope.launch {
            repeat(12) {
                if (!_telemetry.value.active || _telemetry.value.connected) return@launch
                relay.send(
                    NetplayPacket.Hello(
                        roomId = normalizedCode,
                        playerName = playerName,
                        romHash = rom.crc32,
                        consoleId = rom.console.id
                    ),
                    ONLINE_RELAY_ENDPOINT
                )
                delay(500)
            }
        }
    }

    private fun prepareSession(newTransport: NetplayTransport, isHost: Boolean) {
        transport = newTransport
        localPortIndex = if (isHost) 0 else 1
        remotePortIndex = if (isHost) 1 else 0
        currentFrame = 0
        rollbackCounter.set(0)
        confirmedRemoteInputs.clear()
        frameHistory.clear()
        pendingRollbackFrame = -1
        lastKnownRemoteButtons = 0
        pendingStateSync = null
        syncChunkBuffer.clear()
    }

    fun stopSession() {
        discoveryManager.unregisterHostRoom()
        ioJob?.cancel()
        pingJob?.cancel()
        ioJob = null
        pingJob = null
        transport?.close()
        transport = null
        peerEndpoint = null
        confirmedRemoteInputs.clear()
        frameHistory.clear()
        pendingStateSync = null
        _telemetry.value = NetplayTelemetry()
    }

    fun stepSynchronizedFrame(
        localButtons: Int,
        lx: Int,
        ly: Int,
        rx: Int,
        ry: Int,
        applyPortInput: (port: Int, buttons: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit,
        stepNativeFrame: () -> Boolean,
        serializeNative: () -> ByteArray?,
        unserializeNative: (ByteArray) -> Boolean
    ) {
        val pendingSync = pendingStateSync
        if (pendingSync != null) {
            if (unserializeNative(pendingSync)) {
                currentFrame = syncTargetFrame
                frameHistory.clear()
            }
            pendingStateSync = null
        }

        val rbFrame = pendingRollbackFrame
        if (rbFrame >= 0 && rbFrame < currentFrame) {
            val snap = frameHistory[rbFrame]
            if (snap != null && unserializeNative(snap.stateBytes)) {
                rollbackCounter.incrementAndGet()
                for (f in rbFrame until currentFrame) {
                    val rec = frameHistory[f] ?: continue
                    val remote = confirmedRemoteInputs[f]
                    val remBtns = remote?.buttons ?: rec.predictedRemoteButtons
                    applyPortInput(localPortIndex, rec.localButtons, rec.localLx, rec.localLy, rec.localRx, rec.localRy)
                    applyPortInput(
                        remotePortIndex,
                        remBtns,
                        remote?.lx?.toInt() ?: 0,
                        remote?.ly?.toInt() ?: 0,
                        remote?.rx?.toInt() ?: 0,
                        remote?.ry?.toInt() ?: 0
                    )
                    stepNativeFrame()
                }
                _telemetry.value = _telemetry.value.copy(rollbackCount = rollbackCounter.get())
            }
            pendingRollbackFrame = -1
        }

        // Send local input packet if peer is connected
        val peer = peerEndpoint
        val udp = transport
        if (peer != null && udp != null) {
            val pkt = NetplayPacket.InputFrame(
                frameNumber = currentFrame,
                port = localPortIndex,
                buttons = localButtons,
                lx = lx.toShort(),
                ly = ly.toShort(),
                rx = rx.toShort(),
                ry = ry.toShort()
            )
            scope.launch {
                try {
                    udp.send(pkt, peer)
                } catch (_: Exception) {
                }
            }
        }

        // Save snapshot for rollback window
        val snapBytes = if (peer != null) serializeNative() else null
        val remoteFrame = confirmedRemoteInputs[currentFrame]
        val predictedRemote = remoteFrame?.buttons ?: lastKnownRemoteButtons
        if (remoteFrame != null) {
            lastKnownRemoteButtons = remoteFrame.buttons
        }

        if (snapBytes != null) {
            frameHistory[currentFrame] = FrameSnapshot(
                frame = currentFrame,
                stateBytes = snapBytes,
                localButtons = localButtons,
                localLx = lx,
                localLy = ly,
                localRx = rx,
                localRy = ry,
                predictedRemoteButtons = predictedRemote
            )
            frameHistory.remove(currentFrame - MAX_ROLLBACK_FRAMES - 1)
            confirmedRemoteInputs.remove(currentFrame - MAX_ROLLBACK_FRAMES - 1)
        }

        applyPortInput(localPortIndex, localButtons, lx, ly, rx, ry)
        applyPortInput(
            remotePortIndex,
            predictedRemote,
            remoteFrame?.lx?.toInt() ?: 0,
            remoteFrame?.ly?.toInt() ?: 0,
            remoteFrame?.rx?.toInt() ?: 0,
            remoteFrame?.ry?.toInt() ?: 0
        )
        stepNativeFrame()
        ++currentFrame
    }

    private fun startLoops(playerName: String, rom: GameRom) {
        val udp = transport ?: return
        ioJob = scope.launch {
            while (isActive) {
                val alive = udp.receive { packet, sender ->
                    handleIncomingPacket(packet, sender, playerName, rom)
                }
                if (!alive) break
            }
        }

        pingJob = scope.launch {
            while (isActive) {
                val peer = peerEndpoint
                if (peer != null && _telemetry.value.connected) {
                    try {
                        udp.send(NetplayPacket.Ping(System.nanoTime()), peer)
                    } catch (_: Exception) {
                    }
                }
                delay(1000)
            }
        }
    }

    private fun handleIncomingPacket(
        packet: NetplayPacket,
        sender: InetSocketAddress,
        localPlayerName: String,
        @Suppress("UNUSED_PARAMETER") rom: GameRom
    ) {
        val udp = transport ?: return
        when (packet) {
            is NetplayPacket.Hello -> {
                if (_telemetry.value.role == NetplayRole.HOST) {
                    peerEndpoint = sender
                    udp.send(
                        NetplayPacket.Welcome(
                            assignedPort = 1,
                            initialFrame = currentFrame,
                            hostName = localPlayerName
                        ),
                        sender
                    )
                    _telemetry.value = _telemetry.value.copy(
                        connected = true,
                        peerAddress = "${sender.address.hostAddress}:${sender.port}",
                        remotePlayerName = packet.playerName,
                        statusNote = "Conectado con ${packet.playerName} (Rollback ${_telemetry.value.connectionType} activo)"
                    )
                }
            }
            is NetplayPacket.Welcome -> {
                if (_telemetry.value.role == NetplayRole.CLIENT) {
                    peerEndpoint = sender
                    _telemetry.value = _telemetry.value.copy(
                        connected = true,
                        peerAddress = "${sender.address.hostAddress}:${sender.port}",
                        remotePlayerName = packet.hostName,
                        statusNote = "Unido a sala de ${packet.hostName} (Rollback ${_telemetry.value.connectionType} activo)"
                    )
                }
            }
            is NetplayPacket.InputFrame -> {
                confirmedRemoteInputs[packet.frameNumber] = packet
                val snap = frameHistory[packet.frameNumber]
                if (snap != null && snap.predictedRemoteButtons != packet.buttons) {
                    val existing = pendingRollbackFrame
                    if (existing < 0 || packet.frameNumber < existing) {
                        pendingRollbackFrame = packet.frameNumber
                    }
                }
            }
            is NetplayPacket.StateSync -> {
                syncTargetFrame = packet.frameNumber
                expectedSyncChunks = packet.totalChunks
                syncChunkBuffer[packet.chunkIndex] = packet.payload
                if (syncChunkBuffer.size >= expectedSyncChunks && expectedSyncChunks > 0) {
                    val assembled = ByteArray(
                        (0 until expectedSyncChunks).sumOf { syncChunkBuffer[it]?.size ?: 0 }
                    )
                    var pos = 0
                    for (i in 0 until expectedSyncChunks) {
                        val part = syncChunkBuffer[i] ?: continue
                        System.arraycopy(part, 0, assembled, pos, part.size)
                        pos += part.size
                    }
                    syncChunkBuffer.clear()
                    pendingStateSync = assembled
                }
            }
            is NetplayPacket.Ping -> {
                udp.send(NetplayPacket.Pong(packet.timestampNanos), sender)
            }
            is NetplayPacket.Pong -> {
                val rttMs = ((System.nanoTime() - packet.timestampNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                _telemetry.value = _telemetry.value.copy(pingMs = rttMs / 2)
            }
        }
    }

    private fun getLocalLanIp(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val ipInt = wm?.connectionInfo?.ipAddress ?: 0
            if (ipInt != 0) {
                return "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
            }
        } catch (_: Exception) {
        }
        return null
    }

    companion object {
        const val MAX_ROLLBACK_FRAMES = 8
        private val ONLINE_RELAY_ENDPOINT = InetSocketAddress(InetAddress.getLoopbackAddress(), 1)
    }
}
