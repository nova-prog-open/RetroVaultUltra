package com.superretro.ultra.ui.multiplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.netplay.LanRoomInfo
import com.superretro.ultra.netplay.NetplayTelemetry
import com.superretro.ultra.netplay.OnlineRoomCode
import com.superretro.ultra.ui.components.ClassicSectionHeader
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@Composable
fun MultiplayerScreen(
    roms: List<GameRom>,
    playerName: String,
    telemetry: NetplayTelemetry,
    discoveredRooms: List<LanRoomInfo>,
    isScanning: Boolean,
    isOnlineRelayConfigured: Boolean,
    onPlayerNameChange: (String) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onHostRoom: (GameRom) -> Unit,
    onJoinRoom: (LanRoomInfo) -> Unit,
    onJoinManualIp: (String, Int, GameRom) -> Unit,
    onHostOnline: (String, GameRom) -> Unit,
    onJoinOnline: (String, GameRom) -> Unit,
    onStopSession: () -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    val palette = LocalSuperRetroPalette.current
    var selectedRom by remember(roms) { mutableStateOf(roms.firstOrNull()) }
    var manualIp by remember { mutableStateOf("192.168.1.") }
    var manualPort by remember { mutableStateOf("55435") }
    var onlineRoomCode by remember { mutableStateOf(OnlineRoomCode.generate()) }

    DisposableEffect(Unit) {
        onStartScan()
        onDispose { onStopScan() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onOpenMenu != null) {
                        IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Abrir menú", tint = palette.textPrimary)
                        }
                    }
                    Column {
                        Text("Multijugador", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                        Text(
                            text = "Juego cooperativo o versus por Wi-Fi LAN / Internet",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                StatusPill(
                    text = if (telemetry.connected) "Conectado" else "Listo",
                    tint = if (telemetry.connected) Color(0xFF34D399) else palette.primary
                )
            }
        }

        // Player nickname & active telemetry
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = playerName,
                            onValueChange = onPlayerNameChange,
                            label = { Text("Tu nombre de jugador") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (telemetry.active) {
                            Button(
                                onClick = onStopSession,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Cerrar")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Estado: ${telemetry.role.label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (telemetry.connected) Color(0xFF34D399) else palette.textPrimary
                            )
                            Text(
                                text = telemetry.statusNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (telemetry.connected) {
                            Text(
                                text = "${telemetry.pingMs} ms · RB ${telemetry.rollbackCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondary
                            )
                        }
                    }
                }
            }
        }

        // Host section
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClassicSectionHeader(title = "Crear Sala Wi-Fi (Jugador 1)")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        roms.forEach { rom ->
                            FilterChip(
                                selected = selectedRom?.id == rom.id,
                                onClick = { selectedRom = rom },
                                label = {
                                    Text(
                                        text = "${rom.console.shortTag}: ${rom.cleanTitle}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    Button(
                        onClick = { selectedRom?.let(onHostRoom) },
                        enabled = selectedRom != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Abrir Sala LAN (${selectedRom?.cleanTitle ?: "Selecciona juego"})",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Discovered LAN rooms
        item {
            ClassicSectionHeader(
                title = "Salas LAN detectadas",
                badgeText = if (isScanning) "Escaneando…" else "${discoveredRooms.size}",
                actionLabel = "Buscar",
                onAction = onStartScan
            )
        }

        if (discoveredRooms.isEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface, RoundedCornerShape(14.dp))
                        .border(1.dp, palette.outline, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = palette.secondary)
                    Text(
                        text = "No se detectaron salas mDNS aún. Abre una sala en otro dispositivo bajo la misma red Wi-Fi o conéctate por IP abajo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            items(discoveredRooms, key = { "${it.hostAddress}:${it.port}" }) { room ->
                val console = remember(room.consoleId) { ConsoleSystem.fromId(room.consoleId) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface, RoundedCornerShape(14.dp))
                        .border(1.dp, palette.secondary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConsoleArtBadge(console = console, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.gameTitle, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            text = "Host: ${room.hostPlayer} · ${room.hostAddress}:${room.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Button(
                        onClick = { onJoinRoom(room) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        )
                    ) {
                        Text("Unirse", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Direct IP connect
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Lan, contentDescription = null, tint = palette.tertiary)
                        Text("Conexión Directa por IP:Puerto", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            label = { Text("IP Host") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = manualPort,
                            onValueChange = { manualPort = it },
                            label = { Text("Puerto") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.75f)
                        )
                        Button(
                            onClick = {
                                val rom = selectedRom ?: return@Button
                                val p = manualPort.toIntOrNull() ?: 55435
                                onJoinManualIp(manualIp, p, rom)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            )
                        ) {
                            Text("Conectar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Internet relay rooms
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Salas privadas por Internet", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                if (isOnlineRelayConfigured) {
                                    "Relay WebSocket cifrado listo. Comparte el código de seis caracteres."
                                } else {
                                    "Relay opcional en preparación. El modo LAN Wi-Fi funciona directamente sin servidor."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = onlineRoomCode,
                            onValueChange = { onlineRoomCode = OnlineRoomCode.normalize(it).take(6) },
                            label = { Text("Código de sala") },
                            supportingText = {
                                if (!OnlineRoomCode.isValid(onlineRoomCode)) {
                                    Text("6 caracteres sin I, O, 0 ni 1")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onlineRoomCode = OnlineRoomCode.generate() },
                            enabled = isOnlineRelayConfigured
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Nuevo código", modifier = Modifier.size(16.dp))
                        }
                        Button(
                            onClick = {
                                val rom = selectedRom ?: return@Button
                                onHostOnline(onlineRoomCode, rom)
                            },
                            enabled = isOnlineRelayConfigured && selectedRom != null && OnlineRoomCode.isValid(onlineRoomCode),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            )
                        ) {
                            Text("Crear")
                        }
                        Button(
                            onClick = {
                                val rom = selectedRom ?: return@Button
                                onJoinOnline(onlineRoomCode, rom)
                            },
                            enabled = isOnlineRelayConfigured && selectedRom != null && OnlineRoomCode.isValid(onlineRoomCode)
                        ) {
                            Text("Unirse")
                        }
                    }
                }
            }
        }
    }
}
