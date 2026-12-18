package com.zumbido.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zumbido.app.BuildConfig
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.data.UpdateReleaseInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import java.io.File
import java.util.Locale

@Composable
fun AppUpdateDialog(
    status: UpdateCheckStatus,
    onDismiss: () -> Unit,
    onCheckAgain: () -> Unit,
    onStartDownload: (UpdateReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit
) {
    val ext = LocalZumbidoColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ext.cardElevated,
            border = BorderStroke(1.2.dp, ext.cardBorder),
            tonalElevation = 8.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                when (status) {
                    is UpdateCheckStatus.Checking, UpdateCheckStatus.Idle -> {
                        CircularProgressIndicator(color = ext.accentPrimary)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Buscando actualizaciones...",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Versión instalada: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateCheckStatus.UpToDate -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ext.accentSecondary,
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "¡Zumbido está al día!",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ya tienes la última versión disponible (v${status.currentVersion}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                        ) {
                            Text("Aceptar", fontWeight = FontWeight.Bold)
                        }
                    }

                    is UpdateCheckStatus.Available -> {
                        val sizeMb = if (status.release.apkSizeBytes > 0) {
                            String.format(Locale.US, " · %.1f MB", status.release.apkSizeBytes / (1024.0 * 1024.0))
                        } else ""

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ext.accentPrimary.copy(alpha = 0.18f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = ext.accentPrimary,
                                modifier = Modifier.padding(14.dp).size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Nueva versión v${status.release.versionName}",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Actual: v${BuildConfig.VERSION_NAME}$sizeMb",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accentSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.subtleSurface,
                            modifier = Modifier.fillMaxWidth().height(130.dp)
                        ) {
                            Text(
                                text = status.release.changelog.ifBlank { "Mejoras de velocidad, fuentes virales y diseño." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.9f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                            ) {
                                Text("Más tarde", maxLines = 1)
                            }
                            Button(
                                onClick = { onStartDownload(status.release) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                                modifier = Modifier.weight(1.1f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                            ) {
                                Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Actualizar", fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                    }

                    is UpdateCheckStatus.Downloading -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = ext.accentPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Descargando v${status.release.versionName}...",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { status.progress },
                            color = ext.accentPrimary,
                            trackColor = ext.subtleSurface,
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "%d%%  (%.1f / %.1f MB)",
                                (status.progress * 100).toInt(),
                                status.downloadedMb,
                                status.totalMb
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateCheckStatus.ReadyToInstall -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ext.accentSecondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Actualización descargada",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Zumbido v${status.release.versionName} está lista para instalarse. Si Android pide permiso de orígenes desconocidos, actívalo para Zumbido.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.85f).height(48.dp)
                            ) {
                                Text("Cerrar")
                            }
                            Button(
                                onClick = { onInstallApk(status.apkFile) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                                modifier = Modifier.weight(1.15f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                            ) {
                                Text("Instalar ahora", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    is UpdateCheckStatus.Error -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ext.dangerRed,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("No se pudo actualizar", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Cerrar")
                            }
                            Button(
                                onClick = onCheckAgain,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Reintentar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
