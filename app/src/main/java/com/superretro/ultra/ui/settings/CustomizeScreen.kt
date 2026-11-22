package com.superretro.ultra.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.superretro.ultra.billing.DonationStatus
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.domain.model.VideoFilterMode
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
    onOpenDonate: () -> Unit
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
            Text("PERSONALIZACIÓN RETROVAULT", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
            Text(
                "Adapta la estética de consola, la densidad de biblioteca y el motor de shaders/video.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        // Theme presets
        item {
            SectionCard(title = "Tema Visual Retro Clásico") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetroThemePreset.entries.forEach { preset ->
                        val active = preferences.themeId == preset.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfaceElevated)
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) Color(preset.primaryHex) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectTheme(preset) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(16.dp).background(Color(preset.primaryHex), CircleShape))
                                Box(Modifier.size(16.dp).background(Color(preset.secondaryHex), CircleShape))
                                Box(Modifier.size(16.dp).background(Color(preset.tertiaryHex), CircleShape))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                            if (active) {
                                Text("ACTIVO", style = MaterialTheme.typography.labelMedium, color = Color(0xFF4ADE80))
                            }
                        }
                    }
                }
            }
        }

        // Library layout options
        item {
            SectionCard(title = "GUI Adaptable de Biblioteca") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LibraryViewMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.viewMode == mode,
                                onClick = { onSelectViewMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Columnas en cuadrícula", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            SectionCard(title = "Motor de Video, Filtros CRT y Aspecto") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Filtro de pantalla por defecto", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoFilterMode.entries.take(2).forEach { f ->
                            FilterChip(
                                selected = preferences.videoFilter == f,
                                onClick = { onSelectVideoFilter(f) },
                                label = { Text(f.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoFilterMode.entries.drop(2).forEach { f ->
                            FilterChip(
                                selected = preferences.videoFilter == f,
                                onClick = { onSelectVideoFilter(f) },
                                label = { Text(f.label) }
                            )
                        }
                    }

                    Text("Relación de aspecto", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.aspectMode == mode,
                                onClick = { onSelectAspectMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Mostrar HUD FPS / Ping LAN", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Telemetría en esquina durante el juego", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(checked = preferences.showHudTelemetry, onCheckedChange = onToggleHud)
                    }
                }
            }
        }

        item {
            SectionCard(title = "Apoya el desarrollo") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Todo es gratis", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            if (donationStatus.isSupporter) "¡Gracias por tu apoyo! ♥" else "Las donaciones son voluntarias y no desbloquean nada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Button(onClick = onOpenDonate) { Text("Donar ♥") }
                }
            }
        }

        item {
            SectionCard(title = "Acerca de y licencias") {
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
                        Button(onClick = { showLicenses = true }) {
                            Text("Ver avisos y licencias")
                        }
                        OutlinedButton(onClick = { showPrivacy = true }) {
                            Text("Política de privacidad")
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
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    val palette = LocalSuperRetroPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.surfaceElevated, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            content()
        }
    }
}
