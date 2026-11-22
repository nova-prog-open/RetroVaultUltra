package com.superretro.ultra.ui.library

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.billing.DonationStatus
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.domain.model.CoreDescriptor
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.Manufacturer
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    roms: List<GameRom>,
    cores: List<CoreDescriptor>,
    preferences: AppPreferences,
    donationStatus: DonationStatus,
    isScanning: Boolean,
    scanProgressCount: Int,
    boxArtPaths: Map<String, String>,
    isFetchingBoxArt: Boolean,
    boxArtProgress: Pair<Int, Int>,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: (GameRom) -> Unit,
    onDownloadAllBoxArt: () -> Unit,
    onScanFolder: (Uri) -> Unit,
    onLaunchRom: (GameRom) -> Unit,
    onToggleFavorite: (GameRom) -> Unit,
    onToggleViewMode: (LibraryViewMode) -> Unit,
    onOpenCheats: (GameRom) -> Unit,
    onHostLan: (GameRom) -> Unit,
    onOpenDonate: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedManufacturer by remember { mutableStateOf<Manufacturer?>(null) }
    var selectedConsole by remember { mutableStateOf<ConsoleSystem?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onScanFolder(uri)
    }

    val coreMap = remember(cores) { cores.associateBy { it.console } }

    val filteredRoms = remember(roms, searchQuery, selectedManufacturer, selectedConsole, onlyFavorites) {
        roms.filter { rom ->
            val matchQuery = searchQuery.isBlank() ||
                rom.title.contains(searchQuery, ignoreCase = true) ||
                rom.cleanTitle.contains(searchQuery, ignoreCase = true) ||
                rom.console.displayName.contains(searchQuery, ignoreCase = true)
            val matchMan = selectedManufacturer == null || rom.console.manufacturer == selectedManufacturer
            val matchCon = selectedConsole == null || rom.console == selectedConsole
            val matchFav = !onlyFavorites || rom.isFavorite
            matchQuery && matchMan && matchCon && matchFav
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // SuperRetro16 Header Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RETROVAULT ULTRA",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "${roms.size} juego(s) • ${boxArtPaths.size} carátulas en caché",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (donationStatus.isSupporter) Color(0xFF14532D) else palette.surfaceElevated,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (donationStatus.isSupporter) Color(0xFF4ADE80) else Color(0xFFF472B6),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { onOpenDonate() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (donationStatus.isSupporter) Color(0xFF4ADE80) else Color(0xFFF472B6),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (donationStatus.isSupporter) "¡GRACIAS!" else "DONAR",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (donationStatus.isSupporter) Color(0xFF4ADE80) else Color(0xFFF472B6)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val next = if (preferences.viewMode == LibraryViewMode.CARTRIDGE_GRID) {
                            LibraryViewMode.CLASSIC_LIST
                        } else {
                            LibraryViewMode.CARTRIDGE_GRID
                        }
                        onToggleViewMode(next)
                    }
                ) {
                    Icon(
                        imageVector = if (preferences.viewMode == LibraryViewMode.CARTRIDGE_GRID) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = "Cambiar vista",
                        tint = palette.secondary
                    )
                }

                OutlinedButton(
                    onClick = onDownloadAllBoxArt,
                    enabled = !isFetchingBoxArt && roms.size > 1,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    val (done, total) = boxArtProgress
                    Text(if (isFetchingBoxArt && total > 0) "Carátulas $done/$total" else "Carátulas")
                }

                Button(
                    onClick = { folderPicker.launch(null) },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isScanning) "Escaneando..." else "Carpeta ROMs")
                }
            }
        }

        if (isScanning) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = "Indexando ROMs y calculando hashes ($scanProgressCount encontrados)...",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.tertiary
                )
            }
        }

        // Search & Favorites row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar ROM, consola o código...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = onlyFavorites,
                onClick = { onlyFavorites = !onlyFavorites },
                label = { Text("Favoritos") },
                leadingIcon = {
                    Icon(
                        imageVector = if (onlyFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        // Manufacturer filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedManufacturer == null && selectedConsole == null,
                onClick = {
                    selectedManufacturer = null
                    selectedConsole = null
                },
                label = { Text("Todas") }
            )
            Manufacturer.entries.forEach { mfg ->
                FilterChip(
                    selected = selectedManufacturer == mfg,
                    onClick = {
                        selectedManufacturer = if (selectedManufacturer == mfg) null else mfg
                        selectedConsole = null
                    },
                    label = { Text(mfg.displayName) }
                )
            }
        }

        // Console sub-chips
        val consolesToShow = remember(selectedManufacturer) {
            ConsoleSystem.entries.filter {
                selectedManufacturer == null || it.manufacturer == selectedManufacturer
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            consolesToShow.forEach { console ->
                FilterChip(
                    selected = selectedConsole == console,
                    onClick = {
                        selectedConsole = if (selectedConsole == console) null else console
                    },
                    label = { Text(console.shortTag) }
                )
            }
        }

        // Game list / cartridge grid
        if (filteredRoms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.surface, RoundedCornerShape(18.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = palette.secondary,
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = "No hay juegos en este filtro",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Toca 'Carpeta ROMs' para indexar tus juegos (.sfc, .nes, .gba, .n64, .md, .chd, .iso, .wua) o limpia los filtros.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        } else if (preferences.viewMode == LibraryViewMode.CARTRIDGE_GRID) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (preferences.gridDensityColumns > 0) {
                    preferences.gridDensityColumns
                } else {
                    when {
                        maxWidth >= 960.dp -> 4
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredRoms, key = { it.id }) { rom ->
                        CartridgeCard(
                            rom = rom,
                            coreDescriptor = coreMap[rom.console],
                            artPath = boxArtPaths[rom.id],
                            decodeBoxArt = decodeBoxArt,
                            onRequestBoxArt = { onRequestBoxArt(rom) },
                            onPlay = { onLaunchRom(rom) },
                            onFavorite = { onToggleFavorite(rom) },
                            onCheats = { onOpenCheats(rom) },
                            onHostLan = { onHostLan(rom) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredRoms, key = { it.id }) { rom ->
                    ClassicRomRow(
                        rom = rom,
                        coreAvailability = coreMap[rom.console]?.availability ?: CoreAvailability.MISSING_INSTALL,
                        artPath = boxArtPaths[rom.id],
                        decodeBoxArt = decodeBoxArt,
                        onRequestBoxArt = { onRequestBoxArt(rom) },
                        onPlay = { onLaunchRom(rom) },
                        onFavorite = { onToggleFavorite(rom) },
                        onCheats = { onOpenCheats(rom) },
                        onHostLan = { onHostLan(rom) }
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberDecodedArt(
    rom: GameRom,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit
): ImageBitmap? {
    LaunchedEffect(rom.id) {
        if (artPath == null && !rom.isBuiltin) {
            onRequestBoxArt()
        }
    }
    val img by produceState<ImageBitmap?>(initialValue = null, artPath) {
        value = if (artPath != null) {
            withContext(Dispatchers.IO) { decodeBoxArt(artPath)?.asImageBitmap() }
        } else {
            null
        }
    }
    return img
}

@Composable
private fun CartridgeCard(
    rom: GameRom,
    coreDescriptor: CoreDescriptor?,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onCheats: () -> Unit,
    onHostLan: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val consoleAccent = Color(rom.console.accentHex)
    val coreAvailability = coreDescriptor?.availability ?: CoreAvailability.MISSING_INSTALL
    val isPlayable = coreDescriptor?.resolvedSoPath != null

    val boxArtBitmap = rememberDecodedArt(rom, artPath, decodeBoxArt, onRequestBoxArt)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .border(1.5.dp, consoleAccent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .clickable { onPlay() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            consoleAccent.copy(alpha = 0.85f),
                            palette.surfaceElevated
                        )
                    )
                )
        ) {
            if (boxArtBitmap != null) {
                Image(
                    bitmap = boxArtBitmap,
                    contentDescription = rom.cleanTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Top and bottom readability scrims
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                )
            } else {
                Text(
                    text = rom.console.shortTag,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = rom.console.shortTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (boxArtBitmap == null) {
                    Text(
                        text = rom.console.generationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            IconButton(
                onClick = onFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Icon(
                    imageVector = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorito",
                    tint = if (rom.isFavorite) Color(0xFFFACC15) else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "CRC ${rom.crc32}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBAE6FD),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (rom.cheatCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF14532D).copy(alpha = 0.9f)
                    ) {
                        Text(
                            text = "${rom.cheatCount} CHEATS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4ADE80),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = rom.cleanTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isPlayable) coreDescriptor.notes.ifBlank { "Motor listo" } else coreAvailability.label,
                style = MaterialTheme.typography.bodySmall,
                color = if (isPlayable) Color(0xFF4ADE80) else palette.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Jugar", fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = onCheats,
                    modifier = Modifier
                        .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                        .size(38.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Cheats", tint = palette.tertiary, modifier = Modifier.size(18.dp))
                }

                IconButton(
                    onClick = onHostLan,
                    modifier = Modifier
                        .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                        .size(38.dp)
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = "LAN", tint = palette.secondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ClassicRomRow(
    rom: GameRom,
    coreAvailability: CoreAvailability,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onCheats: () -> Unit,
    onHostLan: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val consoleAccent = Color(rom.console.accentHex)
    val boxArtBitmap = rememberDecodedArt(rom, artPath, decodeBoxArt, onRequestBoxArt)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, consoleAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onPlay() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(consoleAccent),
            contentAlignment = Alignment.Center
        ) {
            if (boxArtBitmap != null) {
                Image(
                    bitmap = boxArtBitmap,
                    contentDescription = rom.cleanTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(rom.console.shortTag, style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(rom.cleanTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(
                text = "${rom.console.displayName} • CRC ${rom.crc32} • ${rom.cheatCount} cheats (${coreAvailability.label})",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onFavorite) {
            Icon(
                imageVector = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorito",
                tint = if (rom.isFavorite) Color(0xFFFACC15) else palette.textSecondary
            )
        }
        IconButton(onClick = onCheats) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Cheats", tint = palette.tertiary)
        }
        IconButton(onClick = onHostLan) {
            Icon(Icons.Rounded.Wifi, contentDescription = "Host LAN", tint = palette.secondary)
        }
        Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = palette.primary)) {
            Text("Jugar")
        }
    }
}
