package com.superretro.ultra.ui.cheats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@OptIn(ExperimentalMaterial3Api::class)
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
    onDeleteCheat: (CheatEntry) -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    val palette = LocalSuperRetroPalette.current
    var showGamePickerSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showManualDialog by remember { mutableStateOf(false) }

    val activeRom = remember(roms, selectedRomId) {
        roms.firstOrNull { it.id == selectedRomId } ?: roms.firstOrNull()
    }
    val romCheats = remember(allCheats, activeRom) {
        if (activeRom == null) emptyList() else allCheats.filter { it.romId == activeRom.id }
    }
    val enabledCount = remember(romCheats) { romCheats.count { it.enabled } }

    LaunchedEffect(activeRom?.id) {
        activeRom?.let(onAutoEnsureForRom)
    }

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
                    Text("Auto-Cheats", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text(
                        text = "Libretro DB, GeckoCodes, CTRPF, PNACH y Cemu",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))
            if (hasOfflineCheatPack) {
                StatusPill(
                    text = "Base Offline ✓",
                    tint = Color(0xFF34D399),
                    icon = Icons.Rounded.CheckCircle
                )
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

        if (roms.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(roms.take(12), key = { it.id }) { rom ->
                    FilterChip(
                        selected = rom.id == activeRom?.id,
                        onClick = { onSelectRom(rom.id) },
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
        }

        if (activeRom != null) {
            // Selected Game Hero Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleArtBadge(console = activeRom.console, size = 46.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = activeRom.cleanTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeRom.console.shortTag} · ${romCheats.size} cheats ($enabledCount activos)",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (roms.size > 1) {
                            OutlinedButton(
                                onClick = { showGamePickerSheet = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cambiar")
                            }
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
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isFetching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Recuperar", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(onClick = { showManualDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual")
                        }

                        OutlinedButton(onClick = { fileImporter.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archivo")
                        }
                    }
                }
            }

            if (romCheats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.surface, RoundedCornerShape(16.dp))
                        .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Sin trucos guardados para este juego",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Pulsa 'Auto-Recuperar' para buscar códigos automáticamente o añade los tuyos manualmente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(romCheats, key = { it.id }) { cheat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (cheat.enabled) Color(0xFF34D399).copy(alpha = 0.65f) else palette.outline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(34.dp)
                                    .background(
                                        if (cheat.enabled) Color(0xFF34D399) else palette.surfaceElevated,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = cheat.description,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = palette.background
                                    ) {
                                        Text(
                                            text = cheat.code.lines().firstOrNull().orEmpty(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = palette.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${cheat.source.label} (${cheat.format.extension})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
    }

    if (showGamePickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val pickerFiltered = remember(roms, searchQuery) {
            val q = searchQuery.trim()
            if (q.isBlank()) roms else roms.filter {
                it.cleanTitle.contains(q, ignoreCase = true) || it.console.shortTag.contains(q, ignoreCase = true)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showGamePickerSheet = false },
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Seleccionar juego", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Filtrar por nombre o consola…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pickerFiltered, key = { it.id }) { rom ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfaceElevated)
                                .border(
                                    width = if (rom.id == activeRom?.id) 1.5.dp else 1.dp,
                                    color = if (rom.id == activeRom?.id) palette.primary else palette.outline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onSelectRom(rom.id)
                                    showGamePickerSheet = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConsoleArtBadge(console = rom.console, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rom.cleanTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rom.console.displayName} · ${rom.cheatCount} cheats",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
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
    val palette = LocalSuperRetroPalette.current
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
            Button(
                onClick = { if (code.isNotBlank()) onSave(desc, code) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                )
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
