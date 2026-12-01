package com.superretro.ultra.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.billing.DonationStatus
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.domain.model.VideoFilterMode
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@Composable
fun CustomizeScreen(
    preferences: AppPreferences,
    donationStatus: DonationStatus,
    onSelectTheme: (RetroThemePreset) -> Unit,
    onSelectViewMode: (LibraryViewMode) -> Unit,
    onSelectGridCols: (Int) -> Unit,
    onSelectVideoFilter: (VideoFilterMode) -> Unit,
    onSelectAspectMode: (AspectRatioMode) -> Unit,
    onToggleHud: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onOpenDonate: () -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    val palette = LocalSuperRetroPalette.current
    val context = LocalContext.current
    var showLicenses by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    val licensesText = remember {
        runCatching {
            context.assets.open("OPEN_SOURCE_LICENSES.md").bufferedReader().use { it.readText() }
        }.getOrDefault("No se pudo cargar el archivo de licencias.")
    }
    val privacyText = remember {
        runCatching {
            context.assets.open("PRIVACY_POLICY.md").bufferedReader().use { it.readText() }
        }.getOrDefault("No se pudo cargar la política de privacidad.")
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
                        text = "Ajustes y Apariencia",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Personaliza el tema visual, la biblioteca, el video y los controles táctiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Theme presets 2-column swatch grid
        item {
            SectionCard(title = "Tema Visual", icon = Icons.Rounded.Palette) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RetroThemePreset.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { preset ->
                                val active = preferences.themeId == preset.id
                                ThemeSwatchCard(
                                    preset = preset,
                                    active = active,
                                    onClick = { onSelectTheme(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Library layout options
        item {
            SectionCard(title = "Biblioteca Adaptable", icon = Icons.Rounded.GridView) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryViewMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.viewMode == mode,
                                onClick = { onSelectViewMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Columnas en cuadrícula", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Auto", 2 to "2 Col", 3 to "3 Col", 4 to "4 Col").forEach { (cols, label) ->
                            FilterChip(
                                selected = preferences.gridDensityColumns == cols,
                                onClick = { onSelectGridCols(cols) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Video & Shaders
        item {
            SectionCard(title = "Video, Filtros CRT y Aspecto", icon = Icons.Rounded.Tv) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Filtro de pantalla por defecto", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoFilterMode.entries.forEach { f ->
                            FilterChip(
                                selected = preferences.videoFilter == f,
                                onClick = { onSelectVideoFilter(f) },
                                label = { Text(f.label) }
                            )
                        }
                    }

                    Text("Relación de aspecto", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.aspectMode == mode,
                                onClick = { onSelectAspectMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = palette.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mostrar HUD FPS / Ping LAN", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Telemetría compacta en la barra superior", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(checked = preferences.showHudTelemetry, onCheckedChange = onToggleHud)
                    }
                }
            }
        }

        // Touch Controls & Haptics
        item {
            SectionCard(title = "Controles Táctiles y Mandos", icon = Icons.Rounded.SportsEsports) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vibración háptica en controles táctiles",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Respuesta física sutil al pulsar cruceta y botones",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(checked = preferences.hapticFeedback, onCheckedChange = onToggleHaptic)
                }
            }
        }

        // Support project
        item {
            SectionCard(title = "Apoya el desarrollo", icon = Icons.Rounded.Favorite) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Todo incluido y gratuito", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            if (donationStatus.isSupporter) "¡Gracias por tu apoyo! ♥" else "Las donaciones son voluntarias y no bloquean nada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Button(
                        onClick = onOpenDonate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        )
                    ) {
                        Text("Donar ♥", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // About & Licenses
        item {
            SectionCard(title = "Acerca de y licencias", icon = Icons.Rounded.Info) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "RetroVault Ultra ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        "Sin ROMs, BIOS ni claves incluidas. Los núcleos integrados conservan sus licencias de código abierto originales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showLicenses = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            )
                        ) {
                            Text("Ver licencias", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { showPrivacy = true }) {
                            Text("Privacidad")
                        }
                    }
                }
            }
        }
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Licencias de código abierto") },
            text = {
                Text(
                    licensesText,
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Cerrar") }
            }
        )
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("Política de privacidad") },
            text = {
                Text(
                    privacyText,
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            dismissButton = {
                if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) {
                        Text("Abrir en navegador")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun ThemeSwatchCard(
    preset: RetroThemePreset,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSuperRetroPalette.current
    val primary = Color(preset.primaryHex)
    val secondary = Color(preset.secondaryHex)
    val tertiary = Color(preset.tertiaryHex)
    val bg = Color(preset.backgroundHex)
    val cardSurf = Color(preset.surfaceHex)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceElevated)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) primary else palette.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Mini ClassicBoy UI Preview Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 8.dp)
                        .background(primary, RoundedCornerShape(4.dp))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(8.dp).background(secondary, CircleShape))
                    Box(Modifier.size(8.dp).background(tertiary, CircleShape))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .background(cardSurf, RoundedCornerShape(4.dp))
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (active) {
                StatusPill(text = "ACTIVO", tint = Color(0xFF34D399))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            content()
        }
    }
}
