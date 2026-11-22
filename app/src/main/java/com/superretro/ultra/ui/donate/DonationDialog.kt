package com.superretro.ultra.ui.donate

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.superretro.ultra.billing.DonationStatus
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette

@Composable
fun DonationDialog(
    status: DonationStatus,
    onDismiss: () -> Unit,
    onDonate: (Activity, String) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val context = LocalContext.current
    val activity = context as? Activity
    val heart = Color(0xFFF472B6)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(heart, palette.primary)),
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = heart, modifier = Modifier.size(26.dp))
                        Text("APOYA EL DESARROLLO", style = MaterialTheme.typography.titleLarge, color = heart)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = palette.textSecondary)
                    }
                }

                Text(
                    text = "RetroVault Ultra es 100% gratis: todas las consolas, Auto-Cheats, temas, " +
                        "multijugador y carátulas sin pagar nada. Si te gusta, una donación voluntaria " +
                        "ayuda a seguir desarrollándolo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )

                if (status.isSupporter) {
                    Text(
                        text = "♥ Ya has apoyado ${status.donationCount} vez/veces. ¡Gracias!",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF4ADE80)
                    )
                }

                if (status.tiers.isEmpty()) {
                    Text(
                        text = "Edición 100 % software libre (sin servicios de Google Play). Puedes apoyar el desarrollo de forma voluntaria:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                status.tiers.forEach { tier ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceElevated, RoundedCornerShape(14.dp))
                            .clickable { activity?.let { onDonate(it, tier.sku) } }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(tier.emoji, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = tier.displayPrice,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = heart
                        )
                    }
                }

                if (status.hasExternalLink) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(status.externalDonationUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Apoyar en Ko-fi / GitHub")
                    }
                }

                Text(
                    text = "Las donaciones no desbloquean funciones: todo ya está incluido.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Ahora no", color = palette.textSecondary)
                }
            }
        }
    }
}
