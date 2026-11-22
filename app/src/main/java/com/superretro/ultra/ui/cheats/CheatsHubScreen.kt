package com.superretro.ultra.ui.cheats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@Composable
fun CheatsHubScreen(
    roms: List<GameRom>,
    allCheats: List<CheatEntry>,
    selectedRomId: String?,
    isFetching: Boolean,
    hasOfflineCheatPack: Boolean,
    isDownloadingCheatPack: Boolean,
    cheatPackProgress: Int,
    onDownloadOfflinePack: () -> Unit,
    onAutoEnsureForRom: (GameRom) -> Unit,
    onSelectRom: (String) -> Unit,
    onAutoFetch: (GameRom) -> Unit,
    onAddManual: (GameRom, String, String) -> Unit,
    onImportFile: (GameRom, Uri) -> Unit,
    onToggleCheat: (CheatEntry, Boolean) -> Unit,
    onDeleteCheat: (CheatEntry) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    var searchQuery by remember { mutableStateOf("") }
    val filteredRoms = remember(roms, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) roms else roms.filter {
            it.cleanTitle.contains(q, ignoreCase = true) ||
                it.console.shortTag.contains(q, ignoreCase = true)
        }
    }
    val activeRom = remember(roms, filteredRoms, selectedRomId) {
        roms.firstOrNull { it.id == selectedRomId } ?: filteredRoms.firstOrNull() ?: roms.firstOrNull()
    }
    val romCheats = remember(allCheats, activeRom) {
        if (activeRom == null) emptyList() else allCheats.filter { it.romId == activeRom.id }
    }

    LaunchedEffect(activeRom?.id) {
        activeRom?.let(onAutoEnsureForRom)
    }

    var showManualDialog by remember { mutableStateOf(false) }

    val fileImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeRom != null) {
            onImportFile(activeRom, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("CENTRO DE AUTO-CHEATS", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                Text(
                    "Fuentes reales: Libretro DB, GeckoCodes (GC/Wii), CTRPF (3DS), PCSX2 (.pnach) y Cemu",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            if (hasOfflineCheatPack) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF14532D)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp))
                        Text("Base Offline ✓", style = MaterialTheme.typography.labelMedium, color = Color(0xFF4ADE80))
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onDownloadOfflinePack,
                    enabled = !isDownloadingCheatPack
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isDownloadingCheatPack) "Bajando $cheatPackProgress%" else "Base Offline (39 MB)")
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Buscar juego en tu biblioteca...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Game selector chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredRoms, key = { it.id }) { rom ->
                FilterChip(
                    selected = rom.id == activeRom?.id,
                    onClick = { onSelectRom(rom.id) },
                    label = { Text("${rom.console.shortTag}: ${rom.cleanTitle}") }
                )
            }
        }

        if (activeRom != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.borderGlow, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeRom.cleanTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                "${activeRom.console.displayName} • CRC32: ${activeRom.crc32} • Formato ${activeRom.console.cheatFormat.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAutoFetch(activeRom) },
                            enabled = !isFetching,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isFetching) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Auto-Recuperar Nube",
                                color = Color.White
                            )
                        }

                        OutlinedButton(onClick = { showManualDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual (Gratis)")
                        }

                        OutlinedButton(onClick = { fileImporter.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Importar")
                        }
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(romCheats, key = { it.id }) { cheat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface, RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                if (cheat.enabled) Color(0xFF4ADE80).copy(alpha = 0.6f) else palette.surfaceElevated,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cheat.description, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(
                                text = "${cheat.code.lines().firstOrNull().orEmpty()} • ${cheat.source.label} (${cheat.format.extension})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = cheat.enabled,
                            onCheckedChange = { onToggleCheat(cheat, it) }
                        )
                        IconButton(onClick = { onDeleteCheat(cheat) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = Color(0xFFF87171))
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog && activeRom != null) {
        AddManualCheatDialog(
            rom = activeRom,
            onDismiss = { showManualDialog = false },
            onSave = { desc, code ->
                onAddManual(activeRom, desc, code)
                showManualDialog = false
            }
        )
    }
}

@Composable
fun AddManualCheatDialog(
    rom: GameRom,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var desc by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir Cheat Manual (${rom.console.cheatFormat.extension})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Descripción (ej. Vidas infinitas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Código (${rom.console.cheatFormat.label})") },
                    placeholder = { Text("Ej. 7E0DBE63 o SR16-SHIELD-GOD") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (code.isNotBlank()) onSave(desc, code) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
