package com.superretro.ultra.ui.cores

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.domain.model.CoreDescriptor
import com.superretro.ultra.domain.model.Manufacturer
import com.superretro.ultra.engine.CoreManager
import com.superretro.ultra.engine.DownloadProgress
import com.superretro.ultra.engine.DownloadState
import com.superretro.ultra.engine.DownloadableCoreCatalog
import com.superretro.ultra.engine.DownloadableCoreSpec
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

private val EXPERIMENTAL_CONSOLES = setOf(
    ConsoleSystem.GAMECUBE,
    ConsoleSystem.WII,
    ConsoleSystem.PS2,
    ConsoleSystem.WII_U
)

@Composable
fun CoresCatalogScreen(
    cores: List<CoreDescriptor>,
    installedBios: List<String>,
    installedCoreIds: Set<String>,
    coreDownloads: Map<String, DownloadProgress>,
    isBatchDownloading: Boolean,
    hasDolphinSys: Boolean,
    isDownloadingDolphinSys: Boolean,
    onDownloadDolphinSys: () -> Unit,
    onRefreshCores: () -> Unit,
    onDownloadCore: (DownloadableCoreSpec) -> Unit,
    onDeleteCore: (DownloadableCoreSpec) -> Unit,
    onSelectCore: (ConsoleSystem, String) -> Unit,
    onDownloadLibraryCores: () -> Unit,
    onImportCoreSo: (Uri, ConsoleSystem) -> Unit,
    onImportBios: (Uri) -> Unit,
    initialConsole: ConsoleSystem? = null,
    onOpenMenu: (() -> Unit)? = null
) {
    val palette = LocalSuperRetroPalette.current
    var filterManufacturer by remember { mutableStateOf<Manufacturer?>(null) }
    var targetImportConsole by remember { mutableStateOf<ConsoleSystem?>(null) }
    var expandedConsoles by remember { mutableStateOf(setOfNotNull(initialConsole)) }

    LaunchedEffect(initialConsole) {
        if (initialConsole != null) {
            filterManufacturer = null
            expandedConsoles = expandedConsoles + initialConsole
        }
    }

    val soPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = targetImportConsole
        if (uri != null && target != null) {
            onImportCoreSo(uri, target)
        }
    }

    val biosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBios(uri)
        }
    }

    val readyCount = remember(cores) {
        cores.count {
            it.availability == CoreAvailability.DOWNLOADED_READY ||
                it.availability == CoreAvailability.EMBEDDED_READY ||
                it.availability == CoreAvailability.CORE_PACK_INSTALLED ||
                it.availability == CoreAvailability.IMPORTED_EXTERNAL
        }
    }

    val filtered = remember(cores, filterManufacturer) {
        cores.filter { filterManufacturer == null || it.console.manufacturer == filterManufacturer }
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
                    Text(
                        text = "Consolas y Cores",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$readyCount/${cores.size} listas · ${installedBios.size} BIOS detectadas",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            IconButton(onClick = onRefreshCores) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reescanear", tint = palette.secondary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (BuildConfig.DYNAMIC_CORES_ENABLED) {
                Button(
                    onClick = onDownloadLibraryCores,
                    enabled = !isBatchDownloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isBatchDownloading) "Descargando..." else "Bajar Cores de mis ROMs",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            OutlinedButton(onClick = { biosPicker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Importar BIOS")
            }
        }

        if (installedBios.isNotEmpty()) {
            StatusPill(
                text = "BIOS instaladas: ${installedBios.joinToString(", ")}",
                tint = Color(0xFF34D399)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterManufacturer == null,
                onClick = { filterManufacturer = null },
                label = { Text("Todas (${cores.size})") }
            )
            Manufacturer.entries.forEach { mfg ->
                FilterChip(
                    selected = filterManufacturer == mfg,
                    onClick = { filterManufacturer = if (filterManufacturer == mfg) null else mfg },
                    label = { Text(mfg.displayName) }
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.console.id }) { desc ->
                val ready = desc.availability == CoreAvailability.DOWNLOADED_READY ||
                    desc.availability == CoreAvailability.EMBEDDED_READY ||
                    desc.availability == CoreAvailability.CORE_PACK_INSTALLED ||
                    desc.availability == CoreAvailability.IMPORTED_EXTERNAL

                val downloadableSpecs = remember(desc.console) {
                    DownloadableCoreCatalog.specsForConsole(desc.console)
                }
                val hasActiveDownload = downloadableSpecs.any { spec ->
                    val state = coreDownloads[spec.id]?.state
                    state == DownloadState.DOWNLOADING || state == DownloadState.EXTRACTING
                }
                val isExpanded = desc.console in expandedConsoles || hasActiveDownload
                val shape = RoundedCornerShape(16.dp)

                Surface(
                    shape = shape,
                    color = palette.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .border(
                            width = 1.dp,
                            color = if (isExpanded) palette.primary.copy(alpha = 0.55f) else palette.outline,
                            shape = shape
                        )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        // Collapsed / Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedConsoles = if (desc.console in expandedConsoles) {
                                        expandedConsoles - desc.console
                                    } else {
                                        expandedConsoles + desc.console
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ConsoleArtBadge(console = desc.console, size = 44.dp)

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = desc.console.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (desc.console in EXPERIMENTAL_CONSOLES) {
                                        StatusPill(text = "Beta", tint = palette.primary)
                                    }
                                }
                                Text(
                                    text = desc.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            StatusPill(
                                text = if (ready) "Listo" else "Disponible",
                                tint = if (ready) Color(0xFF34D399) else palette.primary
                            )

                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Contraer" else "Expandir",
                                tint = palette.textSecondary
                            )
                        }

                        // Expanded Detail Area
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = palette.outline)

                                Text(
                                    text = "Cheats: ${desc.console.cheatFormat.label} · Red: ${desc.console.netplayCapability.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )

                                Text(
                                    text = desc.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondary
                                )

                                val experimentalNote = when (desc.console) {
                                    ConsoleSystem.GAMECUBE, ConsoleSystem.WII ->
                                        "Estado experimental: en algunas GPUs móviles Mali el backend GLES de Dolphin puede dar cuadros en negro."
                                    ConsoleSystem.PS2, ConsoleSystem.WII_U ->
                                        "Núcleo experimental: compatibilidad por juego en progreso; requiere copias/claves aportadas legalmente por el usuario."
                                    else -> null
                                }
                                if (experimentalNote != null) {
                                    Text(
                                        text = experimentalNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                val biosHint = CoreManager.biosRequirementHint(desc.console)
                                if (!biosHint.isNullOrBlank()) {
                                    Text(
                                        text = biosHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary
                                    )
                                }

                                if (desc.console == ConsoleSystem.GAMECUBE || desc.console == ConsoleSystem.WII) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (hasDolphinSys) "Dolphin Sys instalado ✓" else "Falta dolphin-emu/Sys (~3 MB)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (hasDolphinSys) Color(0xFF34D399) else palette.primary
                                        )
                                        if (!hasDolphinSys) {
                                            OutlinedButton(
                                                onClick = onDownloadDolphinSys,
                                                enabled = !isDownloadingDolphinSys
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isDownloadingDolphinSys) "Bajando Sys..." else "Descargar Dolphin Sys")
                                            }
                                        }
                                    }
                                }

                                if (BuildConfig.DYNAMIC_CORES_ENABLED && downloadableSpecs.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        downloadableSpecs.forEach { spec ->
                                            val isInstalled = spec.id in installedCoreIds
                                            val isActive = desc.activeCoreId == spec.id
                                            val progress = coreDownloads[spec.id]
                                            val isDownloadingNow = progress != null &&
                                                (progress.state == DownloadState.DOWNLOADING || progress.state == DownloadState.EXTRACTING)

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                                                    .border(
                                                        width = if (isActive) 1.5.dp else 0.dp,
                                                        color = if (isActive) Color(0xFF34D399) else Color.Transparent,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = spec.displayName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = palette.textPrimary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (desc.console in spec.isRecommendedFor) {
                                                            StatusPill(text = "Recomendado", tint = palette.primary)
                                                        }
                                                        StatusPill(
                                                            text = spec.licenseLabel,
                                                            tint = if (spec.isCommercialPermissive) Color(0xFF34D399) else palette.textSecondary
                                                        )
                                                    }
                                                    Text(
                                                        text = spec.notes,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.textSecondary
                                                    )

                                                    if (isDownloadingNow) {
                                                        LinearProgressIndicator(
                                                            progress = { progress.percent / 100f },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(top = 4.dp),
                                                            color = palette.primary
                                                        )
                                                        Text(
                                                            text = if (progress.state == DownloadState.EXTRACTING) {
                                                                "Extrayendo .so..."
                                                            } else {
                                                                "Descargando ${progress.percent}% (${progress.downloadedBytes / 1024} KB)"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.primary
                                                        )
                                                    } else if (progress?.state == DownloadState.ERROR && !progress.error.isNullOrBlank()) {
                                                        Text(
                                                            text = progress.error,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFF87171)
                                                        )
                                                    }
                                                }

                                                if (isInstalled) {
                                                    if (isActive) {
                                                        StatusPill(text = "Activo ✓", tint = Color(0xFF34D399))
                                                    } else {
                                                        OutlinedButton(onClick = { onSelectCore(desc.console, spec.id) }) {
                                                            Text("Activar")
                                                        }
                                                    }
                                                    IconButton(onClick = { onDeleteCore(spec) }) {
                                                        Icon(
                                                            Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Eliminar core",
                                                            tint = Color(0xFFF87171)
                                                        )
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = { onDownloadCore(spec) },
                                                        enabled = !isDownloadingNow,
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = palette.primary,
                                                            contentColor = palette.onPrimary
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Bajar", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (!BuildConfig.DYNAMIC_CORES_ENABLED && !ready) {
                                    Text(
                                        text = "Los motores compatibles ya vienen incluidos en la app de Play Store; los módulos opcionales solo se cargan desde paquetes firmados con el mismo certificado.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary
                                    )
                                } else if (desc.console == ConsoleSystem.WII_U) {
                                    Text(
                                        text = "Nota Wii U: Cemu (MPL-2.0) no se distribuye en Libretro Buildbot nightly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Base: ${desc.console.recommendedCoreLib}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (BuildConfig.DYNAMIC_CORES_ENABLED) {
                                        OutlinedButton(
                                            onClick = {
                                                targetImportConsole = desc.console
                                                soPicker.launch(arrayOf("*/*"))
                                            }
                                        ) {
                                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Importar .so")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
