package com.superretro.ultra.ui.library

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.superretro.ultra.domain.model.LibrarySortOrder
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.Manufacturer
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.components.formatRomSizeLabel
import com.superretro.ultra.ui.components.rememberDecodedBoxArt
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenDonate: () -> Unit,
    initialConsoleFilter: ConsoleSystem? = null,
    onConsoleFilterChanged: (ConsoleSystem?) -> Unit = {},
    startWithSearchOpen: Boolean = false,
    onConsumeSearchTrigger: () -> Unit = {},
    onOpenCoresForConsole: (ConsoleSystem) -> Unit = {},
    onOpenMenu: (() -> Unit)? = null
) {
    val palette = LocalSuperRetroPalette.current
    var searchVisible by remember { mutableStateOf(startWithSearchOpen) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedManufacturer by remember { mutableStateOf<Manufacturer?>(null) }
    var selectedConsole by remember { mutableStateOf(initialConsoleFilter) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(LibrarySortOrder.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showManufacturerBar by remember { mutableStateOf(false) }
    var detailRom by remember { mutableStateOf<GameRom?>(null) }

    LaunchedEffect(initialConsoleFilter) {
        selectedConsole = initialConsoleFilter
        if (initialConsoleFilter != null) {
            selectedManufacturer = null
        }
    }

    LaunchedEffect(startWithSearchOpen) {
        if (startWithSearchOpen) {
            searchVisible = true
            onConsumeSearchTrigger()
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onScanFolder(uri)
    }

    val coreMap = remember(cores) { cores.associateBy { it.console } }
    val consoleCounts = remember(roms) { roms.groupingBy { it.console }.eachCount() }
    val presentConsoles = remember(roms, consoleCounts, selectedConsole) {
        ConsoleSystem.entries.filter {
            (consoleCounts[it] ?: 0) > 0 || it == selectedConsole
        }
    }
    val presentManufacturers = remember(presentConsoles) {
        presentConsoles.map { it.manufacturer }.distinct()
    }

    val filteredRoms = remember(
        roms,
        searchQuery,
        selectedManufacturer,
        selectedConsole,
        onlyFavorites,
        sortOrder
    ) {
        val base = roms.filter { rom ->
            val matchQuery = searchQuery.isBlank() ||
                rom.title.contains(searchQuery, ignoreCase = true) ||
                rom.cleanTitle.contains(searchQuery, ignoreCase = true) ||
                rom.console.displayName.contains(searchQuery, ignoreCase = true) ||
                rom.crc32.contains(searchQuery, ignoreCase = true)
            val matchMan = selectedManufacturer == null || rom.console.manufacturer == selectedManufacturer
            val matchCon = selectedConsole == null || rom.console == selectedConsole
            val matchFav = !onlyFavorites || rom.isFavorite
            matchQuery && matchMan && matchCon && matchFav
        }
        when (sortOrder) {
            LibrarySortOrder.RECENT -> base.sortedWith(
                compareByDescending<GameRom> { it.isBuiltin }
                    .thenByDescending { it.lastPlayedEpochMs }
                    .thenBy { it.cleanTitle.lowercase() }
            )
            LibrarySortOrder.TITLE_ASC -> base.sortedBy { it.cleanTitle.lowercase() }
            LibrarySortOrder.CONSOLE -> base.sortedWith(
                compareBy<GameRom> { it.console.ordinal }.thenBy { it.cleanTitle.lowercase() }
            )
            LibrarySortOrder.FAVORITES -> base.sortedWith(
                compareByDescending<GameRom> { it.isFavorite }.thenBy { it.cleanTitle.lowercase() }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact ClassicBoy Top Bar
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
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Abrir menú",
                                tint = palette.textPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = selectedConsole?.displayName ?: "Biblioteca",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val countLabel = if (filteredRoms.size == roms.size) {
                            "${roms.size} juego(s) · ${boxArtPaths.size} carátulas"
                        } else {
                            "${filteredRoms.size} de ${roms.size} juegos"
                        }
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        }
                    ) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = if (searchVisible) palette.primary else palette.textPrimary
                        )
                    }

                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Ordenar",
                                tint = palette.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            LibrarySortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (sortOrder == order) "✓ ${order.label}" else order.label,
                                            fontWeight = if (sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        sortOrder = order
                                        showSortMenu = false
                                    }
                                )
                            }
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

                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Más opciones",
                                tint = palette.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                text = {
                                    val (done, total) = boxArtProgress
                                    Text(
                                        if (isFetchingBoxArt && total > 0) {
                                            "Descargando carátulas ($done/$total)"
                                        } else {
                                            "Descargar todas las carátulas"
                                        }
                                    )
                                },
                                enabled = !isFetchingBoxArt && roms.size > 1,
                                onClick = {
                                    showOverflowMenu = false
                                    onDownloadAllBoxArt()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                text = { Text("Escanear carpeta ROMs") },
                                onClick = {
                                    showOverflowMenu = false
                                    folderPicker.launch(null)
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFF472B6)
                                    )
                                },
                                text = {
                                    Text(if (donationStatus.isSupporter) "Apoyo activo ♥" else "Apoyar desarrollo ♥")
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenDonate()
                                }
                            )
                        }
                    }
                }
            }

            if (isScanning) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.primary
                    )
                    Text(
                        text = "Indexando ROMs y calculando hashes ($scanProgressCount encontrados)…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary
                    )
                }
            }

            if (isFetchingBoxArt && boxArtProgress.second > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val (done, total) = boxArtProgress
                    LinearProgressIndicator(
                        progress = { done.toFloat() / total.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.secondary
                    )
                    Text(
                        text = "Descargando carátulas $done de $total…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondary
                    )
                }
            }

            // Collapsible Search Bar
            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar ROM, consola o CRC…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Smart Single-Row Console Filter Strip (only consoles present in library)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedConsole == null && selectedManufacturer == null && !onlyFavorites,
                    onClick = {
                        selectedConsole = null
                        selectedManufacturer = null
                        onlyFavorites = false
                        onConsoleFilterChanged(null)
                    },
                    label = { Text("Todas (${roms.size})") }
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

                presentConsoles.forEach { console ->
                    val count = consoleCounts[console] ?: 0
                    FilterChip(
                        selected = selectedConsole == console,
                        onClick = {
                            val next = if (selectedConsole == console) null else console
                            selectedConsole = next
                            selectedManufacturer = null
                            onConsoleFilterChanged(next)
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(console.accentHex), CircleShape)
                            )
                        },
                        label = { Text("${console.shortTag} ($count)") }
                    )
                }

                if (presentManufacturers.size > 1) {
                    FilterChip(
                        selected = showManufacturerBar || selectedManufacturer != null,
                        onClick = { showManufacturerBar = !showManufacturerBar },
                        label = { Text("Por marca") }
                    )
                }
            }

            AnimatedVisibility(visible = showManufacturerBar && presentManufacturers.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presentManufacturers.forEach { mfg ->
                        FilterChip(
                            selected = selectedManufacturer == mfg,
                            onClick = {
                                selectedManufacturer = if (selectedManufacturer == mfg) null else mfg
                                selectedConsole = null
                                onConsoleFilterChanged(null)
                            },
                            label = { Text(mfg.displayName) }
                        )
                    }
                }
            }

            // Game List / Cartridge Grid
            if (filteredRoms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.surface, RoundedCornerShape(18.dp))
                        .border(1.dp, palette.outline, RoundedCornerShape(18.dp))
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
                            tint = palette.primary,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "No hay juegos en este filtro",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Toca el botón de carpeta para importar tus ROMs o selecciona 'Todas' para ver toda la colección.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedConsole != null || onlyFavorites || searchQuery.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        selectedConsole = null
                                        selectedManufacturer = null
                                        onlyFavorites = false
                                        searchQuery = ""
                                        onConsoleFilterChanged(null)
                                    }
                                ) {
                                    Text("Limpiar filtros")
                                }
                            }
                            Button(
                                onClick = { folderPicker.launch(null) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                )
                            ) {
                                Text("Elegir carpeta ROMs")
                            }
                        }
                    }
                }
            } else if (preferences.viewMode == LibraryViewMode.CARTRIDGE_GRID) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (preferences.gridDensityColumns > 0) {
                        preferences.gridDensityColumns
                    } else {
                        when {
                            maxWidth >= 960.dp -> 5
                            maxWidth >= 680.dp -> 4
                            maxWidth >= 460.dp -> 3
                            else -> 2
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 84.dp),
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
                                onOpenDetails = { detailRom = rom }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredRoms, key = { it.id }) { rom ->
                        ClassicRomRow(
                            rom = rom,
                            coreDescriptor = coreMap[rom.console],
                            artPath = boxArtPaths[rom.id],
                            decodeBoxArt = decodeBoxArt,
                            onRequestBoxArt = { onRequestBoxArt(rom) },
                            onPlay = { onLaunchRom(rom) },
                            onFavorite = { onToggleFavorite(rom) },
                            onOpenDetails = { detailRom = rom }
                        )
                    }
                }
            }
        }

        // ClassicBoy Quick Folder Import FAB
        FloatingActionButton(
            onClick = { folderPicker.launch(null) },
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CreateNewFolder,
                contentDescription = "Añadir carpeta ROMs"
            )
        }
    }

    val currentDetailRom = detailRom?.let { stale ->
        roms.firstOrNull { it.id == stale.id } ?: stale
    }
    if (currentDetailRom != null) {
        GameDetailBottomSheet(
            rom = currentDetailRom,
            coreDescriptor = coreMap[currentDetailRom.console],
            artPath = boxArtPaths[currentDetailRom.id],
            decodeBoxArt = decodeBoxArt,
            onRequestBoxArt = { onRequestBoxArt(currentDetailRom) },
            onDismiss = { detailRom = null },
            onPlay = {
                detailRom = null
                onLaunchRom(currentDetailRom)
            },
            onToggleFavorite = { onToggleFavorite(currentDetailRom) },
            onOpenCheats = {
                detailRom = null
                onOpenCheats(currentDetailRom)
            },
            onHostLan = {
                detailRom = null
                onHostLan(currentDetailRom)
            },
            onOpenCoreSettings = {
                detailRom = null
                onOpenCoresForConsole(currentDetailRom.console)
            }
        )
    }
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
    onOpenDetails: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val consoleAccent = Color(rom.console.accentHex)
    val isPlayable = coreDescriptor?.resolvedSoPath != null
    val boxArtBitmap = rememberDecodedBoxArt(rom, artPath, decodeBoxArt, onRequestBoxArt)
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            consoleAccent.copy(alpha = 0.78f),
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
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ConsoleArtBadge(console = rom.console, size = 54.dp)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = rom.console.shortTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            IconButton(
                onClick = onFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .background(Color.Black.copy(alpha = 0.48f), CircleShape)
            ) {
                Icon(
                    imageVector = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorito",
                    tint = if (rom.isFavorite) palette.primary else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = rom.cleanTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            if (isPlayable) Color(0xFF34D399) else palette.primary,
                            CircleShape
                        )
                )
                Text(
                    text = if (isPlayable) "Listo" else "Sin core",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPlayable) Color(0xFF34D399) else palette.primary,
                    maxLines = 1
                )

                if (rom.cheatCount > 0) {
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.tertiary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${rom.cheatCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.tertiary
                    )
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onOpenDetails,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opciones de juego",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicRomRow(
    rom: GameRom,
    coreDescriptor: CoreDescriptor?,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val isPlayable = coreDescriptor?.resolvedSoPath != null
    val boxArtBitmap = rememberDecodedBoxArt(rom, artPath, decodeBoxArt, onRequestBoxArt)
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
            .clickable(onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (boxArtBitmap != null) {
            Image(
                bitmap = boxArtBitmap,
                contentDescription = rom.cleanTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            ConsoleArtBadge(console = rom.console, size = 54.dp)
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = rom.cleanTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = rom.console.shortTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(rom.console.accentHex)
                )
                Text("·", color = palette.textSecondary)
                Text(
                    text = if (isPlayable) "Listo" else (coreDescriptor?.availability?.label ?: "Sin core"),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlayable) Color(0xFF34D399) else palette.primary,
                    maxLines = 1
                )
                if (rom.cheatCount > 0) {
                    Text("·", color = palette.textSecondary)
                    Text(
                        text = "${rom.cheatCount} cheats",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.tertiary
                    )
                }
            }
        }

        IconButton(onClick = onFavorite) {
            Icon(
                imageVector = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorito",
                tint = if (rom.isFavorite) palette.primary else palette.textSecondary
            )
        }
        IconButton(onClick = onOpenDetails) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Detalles",
                tint = palette.textSecondary
            )
        }
        IconButton(
            onClick = onPlay,
            modifier = Modifier
                .size(38.dp)
                .background(palette.primary, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Jugar",
                tint = palette.onPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameDetailBottomSheet(
    rom: GameRom,
    coreDescriptor: CoreDescriptor?,
    artPath: String?,
    decodeBoxArt: (String) -> Bitmap?,
    onRequestBoxArt: () -> Unit,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenCheats: () -> Unit,
    onHostLan: () -> Unit,
    onOpenCoreSettings: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val boxArtBitmap = rememberDecodedBoxArt(rom, artPath, decodeBoxArt, onRequestBoxArt)
    val isPlayable = coreDescriptor?.resolvedSoPath != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (boxArtBitmap != null) {
                    Image(
                        bitmap = boxArtBitmap,
                        contentDescription = rom.cleanTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    ConsoleArtBadge(console = rom.console, size = 84.dp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = rom.cleanTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${rom.console.displayName} · ${formatRomSizeLabel(rom.fileSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = if (isPlayable) "Motor listo" else (coreDescriptor?.availability?.label ?: "Sin core"),
                            tint = if (isPlayable) Color(0xFF34D399) else palette.primary
                        )
                        StatusPill(
                            text = "CRC ${rom.crc32}",
                            tint = palette.secondary
                        )
                    }
                }
            }

            if (coreDescriptor != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = coreDescriptor.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Jugar ahora", fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = palette.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Cheats (${rom.cheatCount})",
                    tint = palette.tertiary,
                    onClick = onOpenCheats,
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Wifi,
                    label = "Sala LAN",
                    tint = palette.secondary,
                    onClick = onHostLan,
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = if (rom.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (rom.isFavorite) "En favs" else "Favorito",
                    tint = palette.primary,
                    onClick = onToggleFavorite,
                    modifier = Modifier.weight(1f)
                )
                SheetActionTile(
                    icon = Icons.Rounded.Memory,
                    label = "Core",
                    tint = Color(0xFFC084FC),
                    onClick = onOpenCoreSettings,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!rom.isBuiltin && artPath == null) {
                OutlinedButton(
                    onClick = onRequestBoxArt,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buscar carátula en Libretro")
                }
            }
        }
    }
}

@Composable
private fun SheetActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSuperRetroPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
