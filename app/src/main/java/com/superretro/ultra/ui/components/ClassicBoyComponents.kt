package com.superretro.ultra.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class HardwareFormFactor {
    DISC,
    DUAL_SCREEN,
    HANDHELD,
    CARTRIDGE
}

private fun ConsoleSystem.formFactor(): HardwareFormFactor = when (this) {
    ConsoleSystem.PS1,
    ConsoleSystem.PS2,
    ConsoleSystem.SEGA_CD,
    ConsoleSystem.SATURN,
    ConsoleSystem.DREAMCAST,
    ConsoleSystem.GAMECUBE,
    ConsoleSystem.WII -> HardwareFormFactor.DISC

    ConsoleSystem.NDS,
    ConsoleSystem.N3DS,
    ConsoleSystem.WII_U -> HardwareFormFactor.DUAL_SCREEN

    ConsoleSystem.GB,
    ConsoleSystem.GBC,
    ConsoleSystem.GBA,
    ConsoleSystem.GAME_GEAR -> HardwareFormFactor.HANDHELD

    else -> HardwareFormFactor.CARTRIDGE
}

@Composable
fun ConsoleArtBadge(
    console: ConsoleSystem,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(console.accentHex)
    val corner = RoundedCornerShape(size * 0.25f)
    val factor = console.formFactor()

    Box(
        modifier = modifier
            .size(size)
            .clip(corner)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.88f),
                        Color(0xFF0F141D)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.65f), corner),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.16f)) {
            val w = this.size.width
            val h = this.size.height
            val strokeColor = Color.White.copy(alpha = 0.85f)
            val fillSoft = Color.White.copy(alpha = 0.16f)

            when (factor) {
                HardwareFormFactor.DISC -> {
                    val radius = minOf(w, h) * 0.44f
                    val center = Offset(w / 2f, h * 0.43f)
                    drawCircle(color = fillSoft, radius = radius, center = center)
                    drawCircle(
                        color = strokeColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = w * 0.06f)
                    )
                    drawCircle(
                        color = strokeColor,
                        radius = radius * 0.30f,
                        center = center,
                        style = Stroke(width = w * 0.05f)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.55f),
                        startAngle = -55f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius * 0.7f, center.y - radius * 0.7f),
                        size = Size(radius * 1.4f, radius * 1.4f),
                        style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
                    )
                }

                HardwareFormFactor.DUAL_SCREEN -> {
                    val screenW = w * 0.76f
                    val screenH = h * 0.28f
                    val left = (w - screenW) / 2f
                    drawRoundRect(
                        color = fillSoft,
                        topLeft = Offset(left, h * 0.08f),
                        size = Size(screenW, screenH),
                        cornerRadius = CornerRadius(w * 0.08f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(left, h * 0.08f),
                        size = Size(screenW, screenH),
                        cornerRadius = CornerRadius(w * 0.08f),
                        style = Stroke(width = w * 0.055f)
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.5f),
                        start = Offset(left - w * 0.06f, h * 0.43f),
                        end = Offset(left + screenW + w * 0.06f, h * 0.43f),
                        strokeWidth = w * 0.055f,
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = fillSoft,
                        topLeft = Offset(left + w * 0.05f, h * 0.50f),
                        size = Size(screenW - w * 0.10f, screenH * 0.92f),
                        cornerRadius = CornerRadius(w * 0.07f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(left + w * 0.05f, h * 0.50f),
                        size = Size(screenW - w * 0.10f, screenH * 0.92f),
                        cornerRadius = CornerRadius(w * 0.07f),
                        style = Stroke(width = w * 0.055f)
                    )
                }

                HardwareFormFactor.HANDHELD -> {
                    val bodyW = w * 0.68f
                    val bodyH = h * 0.80f
                    val left = (w - bodyW) / 2f
                    val top = h * 0.04f
                    drawRoundRect(
                        color = fillSoft,
                        topLeft = Offset(left, top),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(w * 0.12f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(left, top),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(w * 0.12f),
                        style = Stroke(width = w * 0.055f)
                    )
                    // Screen window
                    drawRoundRect(
                        color = Color(0xFF0D1117).copy(alpha = 0.72f),
                        topLeft = Offset(left + bodyW * 0.14f, top + bodyH * 0.12f),
                        size = Size(bodyW * 0.72f, bodyH * 0.36f),
                        cornerRadius = CornerRadius(w * 0.05f)
                    )
                    // Mini D-pad
                    val padCx = left + bodyW * 0.28f
                    val padCy = top + bodyH * 0.68f
                    drawLine(
                        color = strokeColor,
                        start = Offset(padCx - w * 0.08f, padCy),
                        end = Offset(padCx + w * 0.08f, padCy),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = strokeColor,
                        start = Offset(padCx, padCy - w * 0.08f),
                        end = Offset(padCx, padCy + w * 0.08f),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    // Two tiny A/B dots
                    drawCircle(
                        color = strokeColor,
                        radius = w * 0.042f,
                        center = Offset(left + bodyW * 0.74f, padCy - w * 0.04f)
                    )
                    drawCircle(
                        color = strokeColor,
                        radius = w * 0.042f,
                        center = Offset(left + bodyW * 0.60f, padCy + w * 0.04f)
                    )
                }

                HardwareFormFactor.CARTRIDGE -> {
                    val cartW = w * 0.78f
                    val cartH = h * 0.74f
                    val left = (w - cartW) / 2f
                    val top = h * 0.06f
                    drawRoundRect(
                        color = fillSoft,
                        topLeft = Offset(left, top),
                        size = Size(cartW, cartH),
                        cornerRadius = CornerRadius(w * 0.10f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(left, top),
                        size = Size(cartW, cartH),
                        cornerRadius = CornerRadius(w * 0.10f),
                        style = Stroke(width = w * 0.055f)
                    )
                    // Cartridge label inset
                    drawRoundRect(
                        color = accent.copy(alpha = 0.75f),
                        topLeft = Offset(left + cartW * 0.15f, top + cartH * 0.16f),
                        size = Size(cartW * 0.70f, cartH * 0.44f),
                        cornerRadius = CornerRadius(w * 0.05f)
                    )
                    // Bottom edge pins
                    drawLine(
                        color = Color.White.copy(alpha = 0.6f),
                        start = Offset(left + cartW * 0.22f, top + cartH * 0.80f),
                        end = Offset(left + cartW * 0.78f, top + cartH * 0.80f),
                        strokeWidth = w * 0.05f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        if (size >= 38.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = console.shortTag,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (console.shortTag.length > 4) 7.5.sp else 8.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ConsoleHubCard(
    console: ConsoleSystem,
    gameCount: Int,
    isCoreReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSuperRetroPalette.current
    val accent = Color(console.accentHex)
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.16f),
                        palette.surface
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (gameCount > 0) accent.copy(alpha = 0.45f) else palette.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            ConsoleArtBadge(console = console, size = 46.dp)
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(
                        if (isCoreReady) Color(0xFF34D399) else palette.primary.copy(alpha = 0.85f),
                        CircleShape
                    )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = console.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (gameCount > 0) "$gameCount juego(s)" else "Sin ROMs aún",
                style = MaterialTheme.typography.bodySmall,
                color = if (gameCount > 0) palette.secondary else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ClassicSectionHeader(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSuperRetroPalette.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .background(palette.primary, RoundedCornerShape(2.dp))
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surfaceElevated
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun rememberDecodedBoxArt(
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

fun formatRomSizeLabel(bytes: Long): String {
    if (bytes <= 0L) return "Integrado"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.ROOT, "%.1f MB", mb)
    } else {
        "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
