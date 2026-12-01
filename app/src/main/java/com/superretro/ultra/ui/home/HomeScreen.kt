package com.superretro.ultra.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.domain.model.CoreDescriptor
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.ui.components.ClassicSectionHeader
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.ConsoleHubCard
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.components.rememberDecodedBoxArt
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@Composable
fun HomeScreen(
    roms: List<GameRom>,
    cores: List<CoreDescriptor>,
    boxArtPaths: Map<String, String>,
    isScanning: Boolean,
    scanProgressCount: Int,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: (GameRom) -> Unit,
    onLaunchRom: (GameRom) -> Unit,
    onToggleFavorite: (GameRom) -> Unit,
    onScanFolder: (Uri) -> Unit,
    onSelectConsole: (ConsoleSystem) -> Unit,
    onOpenLibraryAll: () -> Unit,
    onOpenCheats: (GameRom?) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenCores: () -> Unit,
    onOpenMenu: (() -> Unit)?
) {
    val palette = LocalSuperRetroPalette.current
    var showAllConsoles by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onScanFolder(uri)
    }

    val coreMap = remember(cores) { cores.associateBy { it.console } }
    val romCountsByConsole = remember(roms) { roms.groupingBy { it.console }.eachCount() }
    val readyCoreCount = remember(cores) {
        cores.count {
            it.availability == CoreAvailability.EMBEDDED_READY ||
                it.availability == CoreAvailability.DOWNLOADED_READY ||
                it.availability == CoreAvailability.CORE_PACK_INSTALLED ||
                it.availability == CoreAvailability.IMPORTED_EXTERNAL
        }
    }

    val heroRom = remember(roms) {
        roms.maxByOrNull { it.lastPlayedEpochMs } ?: roms.firstOrNull()
    }
    val favoriteRoms = remember(roms) { roms.filter { it.isFavorite } }
    val recentRoms = remember(roms, heroRom) {
        roms.filter { it.id != heroRom?.id }
            .sortedByDescending { it.lastPlayedEpochMs }
            .take(12)
    }

    val consolesDisplayed = remember(romCountsByConsole, cores, showAllConsoles) {
        val sortedAll = ConsoleSystem.entries.sortedWith(
            compareByDescending<ConsoleSystem> { romCountsByConsole[it] ?: 0 }
                .thenByDescending { coreMap[it]?.resolvedSoPath != null }
                .thenBy { it.ordinal }
        )
        if (showAllConsoles) {
            sortedAll
        } else {
            val withGames = sortedAll.filter { (romCountsByConsole[it] ?: 0) > 0 }
            if (withGames.isNotEmpty()) withGames else sortedAll.take(8)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ClassicBoy Compact Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenMenu != null) {
                            IconButton(onClick = onOpenMenu) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Abrir menú",
                                    tint = palette.textPrimary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Inicio",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${roms.size} juegos · $readyCoreCount consolas listas",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onOpenLibraryAll,
                            modifier = Modifier
                                .size(40.dp)
                                .background(palette.surface, CircleShape)
                                .border(1.dp, palette.outline, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Buscar juegos",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier
                                .size(40.dp)
                                .background(palette.primary, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = "Añadir carpeta ROMs",
                                tint = palette.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (isScanning) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.primary
                            )
                            Text(
                                text = "Escaneando biblioteca de ROMs ($scanProgressCount encontrados)…",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary
                            )
                        }
                    }
                }
            }

            // Continue Playing Hero Banner
            if (heroRom != null) {
                item {
                    ContinuePlayingHeroCard(
                        rom = heroRom,
                        coreReady = coreMap[heroRom.console]?.resolvedSoPath != null,
                        artPath = boxArtPaths[heroRom.id],
                        isWide = isWide,
                        decodeBoxArt = decodeBoxArt,
                        onRequestBoxArt = { onRequestBoxArt(heroRom) },
                        onPlay = { onLaunchRom(heroRom) },
                        onCheats = { onOpenCheats(heroRom) },
                        onToggleFavorite = { onToggleFavorite(heroRom) }
                    )
                }
            }

            // ClassicBoy Quick Shortcuts Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.CreateNewFolder,
                        label = "Carpeta ROMs",
                        accent = palette.primary,
                        onClick = { folderPicker.launch(null) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Auto-Cheats",
                        accent = palette.tertiary,
                        onClick = { onOpenCheats(heroRom) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Wifi,
                        label = "Multijugador",
                        accent = palette.secondary,
                        onClick = onOpenMultiplayer,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Memory,
                        label = "Cores / BIOS",
                        accent = Color(0xFFC084FC),
                        onClick = onOpenCores,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Consoles Gallery Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val activeCount = romCountsByConsole.size
                    ClassicSectionHeader(
                        title = "Consolas",
                        badgeText = if (activeCount > 0) "$activeCount con juegos" else "${ConsoleSystem.entries.size} sistemas",
                        actionLabel = if (showAllConsoles) "Solo mis ROMs" else "Ver todas (${ConsoleSystem.entries.size})",
                        onAction = { showAllConsoles = !showAllConsoles }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(consolesDisplayed, key = { it.id }) { console ->
                            ConsoleHubCard(
                                console = console,
                                gameCount = romCountsByConsole[console] ?: 0,
                                isCoreReady = coreMap[console]?.resolvedSoPath != null,
                                onClick = { onSelectConsole(console) },
                                modifier = Modifier.width(164.dp)
                            )
                        }
                    }
                }
            }

            // Favorites Carousel
            if (favoriteRoms.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ClassicSectionHeader(
                            title = "Favoritos",
                            badgeText = "${favoriteRoms.size}",
                            actionLabel = "Ver biblioteca",
                            onAction = onOpenLibraryAll
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(favoriteRoms, key = { "fav_${it.id}" }) { rom ->
                                HomePosterCard(
                                    rom = rom,
                                    artPath = boxArtPaths[rom.id],
                                    decodeBoxArt = decodeBoxArt,
                                    onRequestBoxArt = { onRequestBoxArt(rom) },
                                    onPlay = { onLaunchRom(rom) }
                                )
                            }
                        }
                    }
                }
            }

            // Recently Played / Added Carousel
            if (recentRoms.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ClassicSectionHeader(
                            title = "En tu colección",
                            badgeText = "${recentRoms.size}",
                            actionLabel = "Explorar todos",
                            onAction = onOpenLibraryAll
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentRoms, key = { "recent_${it.id}" }) { rom ->
                                HomePosterCard(
                                    rom = rom,
                                    artPath = boxArtPaths[rom.id],
                                    decodeBoxArt = decodeBoxArt,
                                    onRequestBoxArt = { onRequestBoxArt(rom) },
                                    onPlay = { onLaunchRom(rom) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinuePlayingHeroCard(
    rom: GameRom,
    coreReady: Boolean,
    artPath: String?,
    isWide: Boolean,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onPlay: () -> Unit,
    onCheats: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val accent = Color(rom.console.accentHex)
    val bitmap = rememberDecodedBoxArt(rom, artPath, decodeBoxArt, onRequestBoxArt)
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isWide) 190.dp else 172.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.55f),
                        palette.surfaceElevated,
                        palette.surface
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .clickable(onClick = onPlay)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = rom.cleanTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF0A0E14).copy(alpha = 0.94f),
                            Color(0xFF0A0E14).copy(alpha = 0.78f),
                            Color(0xFF0A0E14).copy(alpha = 0.42f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConsoleArtBadge(console = rom.console, size = 40.dp)
                    Column {
                        Text(
                            text = if (rom.lastPlayedEpochMs > 0L) "CONTINUAR JUGANDO" else "LISTO PARA JUGAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                        Text(
                            text = rom.console.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }

                StatusPill(
                    text = if (coreReady) "Core listo" else "Requiere core",
                    tint = if (coreReady) Color(0xFF34D399) else palette.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = rom.cleanTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rom.cheatCount > 0) {
                        Text(
                            text = "${rom.cheatCount} cheats disponibles",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF34D399)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorito",
                            tint = if (rom.isFavorite) palette.primary else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onCheats,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Auto-Cheats",
                            tint = palette.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Jugar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSuperRetroPalette.current
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomePosterCard(
    rom: GameRom,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onPlay: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val accent = Color(rom.console.accentHex)
    val bitmap = rememberDecodedBoxArt(rom, artPath, decodeBoxArt, onRequestBoxArt)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.65f), palette.surfaceElevated)
                    )
                )
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = rom.cleanTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(36.dp).align(Alignment.Center)
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = rom.console.shortTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Text(
            text = rom.cleanTitle,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(10.dp)
        )
    }
}
