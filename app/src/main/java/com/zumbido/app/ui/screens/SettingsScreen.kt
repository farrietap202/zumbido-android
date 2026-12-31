package com.zumbido.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zumbido.app.BuildConfig
import com.zumbido.app.data.UpdateCheckStatus
import com.zumbido.app.model.AccentPalette
import com.zumbido.app.model.BadgeStyle
import com.zumbido.app.model.CardCornerStyle
import com.zumbido.app.model.FontScaleOption
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.LayoutStyle
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.ThemeMode
import com.zumbido.app.model.UserPreferences
import com.zumbido.app.ui.components.HashtagChip
import com.zumbido.app.ui.components.PlatformAvatar
import com.zumbido.app.ui.components.PlatformBadge
import com.zumbido.app.ui.components.ViralScorePill
import com.zumbido.app.ui.components.ZumbidoFilterChip
import com.zumbido.app.ui.components.ZumbidoLogoBadge
import com.zumbido.app.ui.theme.AdaptiveUiInfo
import com.zumbido.app.ui.theme.LocalZumbidoColors
import com.zumbido.app.ui.theme.tvFocusRing
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    cacheSizeBytes: Long,
    updateStatus: UpdateCheckStatus,
    adaptive: AdaptiveUiInfo,
    onUpdatePreferences: ((UserPreferences) -> UserPreferences) -> Unit,
    onHideHashtag: (String) -> Unit,
    onUnhideHashtag: (String) -> Unit,
    onClearHiddenHashtags: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onClearCaches: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenGitHub: () -> Unit,
    onRequestExit: () -> Unit
) {
    val ext = LocalZumbidoColors.current
    val cacheMb = String.format(Locale.US, "%.1f MB", cacheSizeBytes / (1024.0 * 1024.0))
    var newHiddenTag by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(
            start = adaptive.horizontalPadding,
            end = adaptive.horizontalPadding,
            top = 12.dp + adaptive.verticalSafePadding,
            bottom = if (adaptive.useNavigationRail) 32.dp else 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Ajustes y Apariencia",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Personaliza Zumbido para tu teléfono, tablet o Android TV",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ZumbidoLogoBadge(size = 40.dp, showWordmark = false)
            }
        }

        // 1. Apariencia y Tema
        item {
            SettingsCard(title = "Tema y Colores", icon = Icons.Rounded.Palette) {
                // Live Mini Appearance Preview
                Surface(
                    shape = RoundedCornerShape(ext.cardCornerDp),
                    color = ext.subtleSurface,
                    border = BorderStroke(1.dp, ext.cardBorderHighlight.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PlatformBadge(platform = Platform.TIKTOK, badgeStyle = preferences.badgeStyle, compact = true)
                            if (preferences.showViralScore) {
                                ViralScorePill(score = 96)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlatformAvatar(creatorName = "Zumbido", platform = Platform.TIKTOK, size = 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Vista previa de tu estilo viral",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${preferences.themeMode.displayName} · ${preferences.accentPalette.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.accentPrimary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Modo de pantalla", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        ZumbidoFilterChip(
                            label = mode.displayName,
                            selected = preferences.themeMode == mode,
                            onClick = { onUpdatePreferences { it.copy(themeMode = mode) } }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("Paleta de acento", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentPalette.entries.forEach { palette ->
                        val selected = preferences.accentPalette == palette
                        val p1 = Color(palette.primaryHex)
                        val p2 = Color(palette.secondaryHex)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .tvFocusRing(shape = RoundedCornerShape(12.dp))
                                .clickable { onUpdatePreferences { it.copy(accentPalette = palette) } }
                                .padding(4.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(p1, p2)))
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                        else Modifier
                                    )
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = palette.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) p1 else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("Estilo de feed", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LayoutStyle.entries.forEach { style ->
                        ZumbidoFilterChip(
                            label = style.displayName,
                            selected = preferences.layoutStyle == style,
                            onClick = { onUpdatePreferences { it.copy(layoutStyle = style) } }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Bordes de tarjetas", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardCornerStyle.entries.forEach { corner ->
                        ZumbidoFilterChip(
                            label = corner.displayName,
                            selected = preferences.cardCornerStyle == corner,
                            onClick = { onUpdatePreferences { it.copy(cardCornerStyle = corner) } }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Tamaño de texto", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FontScaleOption.entries.forEach { opt ->
                        ZumbidoFilterChip(
                            label = opt.displayName,
                            selected = preferences.fontScale == opt,
                            onClick = { onUpdatePreferences { it.copy(fontScale = opt) } }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Estilo de etiqueta de plataforma", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BadgeStyle.entries.forEach { bs ->
                        ZumbidoFilterChip(
                            label = bs.displayName,
                            selected = preferences.badgeStyle == bs,
                            onClick = { onUpdatePreferences { it.copy(badgeStyle = bs) } }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    title = "Mostrar índice Viralómetro (🔥)",
                    subtitle = "Calcula qué tan viral es cada video según sus interacciones",
                    checked = preferences.showViralScore,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(showViralScore = v) } }
                )
                ToggleRow(
                    title = "Métricas compactas",
                    subtitle = "Ahorra espacio en pantallas pequeñas",
                    checked = preferences.compactMetrics,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(compactMetrics = v) } }
                )
                ToggleRow(
                    title = "Animaciones fluidas",
                    subtitle = "Desactívalo para ahorrar batería en equipos básicos",
                    checked = preferences.animationsEnabled,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(animationsEnabled = v) } }
                )
            }
        }

        // 2. Región y Contenido
        item {
            SettingsCard(title = "Región y Feed Hispano", icon = Icons.Rounded.Public) {
                Text("País / Región principal", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HispanicRegion.entries.forEach { region ->
                        ZumbidoFilterChip(
                            label = "${region.flag} ${region.displayName}",
                            selected = preferences.region == region,
                            onClick = { onUpdatePreferences { it.copy(region = region) } }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Orden al iniciar la app", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(SortMode.RANDOM, SortMode.MOST_VIRAL, SortMode.MOST_LIKED, SortMode.RECENT).forEach { sort ->
                        ZumbidoFilterChip(
                            label = sort.displayName,
                            selected = preferences.defaultSortMode == sort,
                            onClick = { onUpdatePreferences { it.copy(defaultSortMode = sort) } }
                        )
                    }
                }
            }
        }

        // 2b. Hashtags Ocultos
        item {
            SettingsCard(title = "Hashtags ocultos", icon = Icons.Rounded.VisibilityOff) {
                Text(
                    text = "Los videos con estos #hashtags no aparecerán en Inicio, Top Virales, Buscador ni Zapping. También puedes mantener pulsado cualquier #hashtag en la app para ocultarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newHiddenTag,
                    onValueChange = { newHiddenTag = it },
                    placeholder = { Text("Escribe un #hashtag para ocultar...") },
                    leadingIcon = { Icon(Icons.Rounded.Tag, null, tint = ext.accentSecondary) },
                    trailingIcon = {
                        if (newHiddenTag.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onHideHashtag(newHiddenTag)
                                    newHiddenTag = ""
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Ocultar hashtag", tint = ext.accentPrimary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ext.accentSecondary,
                        unfocusedBorderColor = ext.cardBorder
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (newHiddenTag.isNotBlank()) {
                                onHideHashtag(newHiddenTag)
                                newHiddenTag = ""
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (preferences.hiddenHashtags.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        preferences.hiddenHashtags.forEach { tag ->
                            HashtagChip(
                                tag = tag,
                                highlighted = false,
                                showRemoveIcon = true,
                                onClick = { onUnhideHashtag(tag) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onClearHiddenHashtags) {
                        Text("Restaurar todos (${preferences.hiddenHashtags.size})", color = ext.accentSecondary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Reproducción, TV y Bienestar
        item {
            SettingsCard(title = "Reproducción y Android TV", icon = Icons.Rounded.Tune) {
                ToggleRow(
                    title = "Reproducción automática",
                    subtitle = "Inicia el video inmediatamente al abrir el reproductor",
                    checked = preferences.autoplayEnabled,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(autoplayEnabled = v) } }
                )
                ToggleRow(
                    title = "Mantener pantalla encendida",
                    subtitle = "Evita que se apague la pantalla mientras ves videos",
                    checked = preferences.keepScreenOn,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(keepScreenOn = v) } }
                )
                ToggleRow(
                    title = "Margen seguro Android TV (Overscan)",
                    subtitle = "Agrega bordes seguros para televisores con recorte",
                    checked = preferences.tvOverscanSafe,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(tvOverscanSafe = v) } }
                )
                ToggleRow(
                    title = "Modo ahorro de datos",
                    subtitle = "Solo carga más videos cuando tú lo pides",
                    checked = preferences.dataSaver,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(dataSaver = v) } }
                )

                Spacer(Modifier.height(12.dp))
                Text("Temporizador de descanso", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Apagado", 15 to "15 min", 30 to "30 min", 60 to "60 min").forEach { (mins, label) ->
                        ZumbidoFilterChip(
                            label = label,
                            selected = preferences.sleepTimerMinutes == mins,
                            accentOverride = ext.accentSecondary,
                            onClick = { onUpdatePreferences { it.copy(sleepTimerMinutes = mins) } }
                        )
                    }
                }
            }
        }

        // 4. Almacenamiento y Optimización
        item {
            SettingsCard(title = "Almacenamiento y Rendimiento", icon = Icons.Rounded.DeleteSweep) {
                Text(
                    text = "Caché actual de miniaturas y feeds: $cacheMb",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onClearCaches,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                    ) {
                        Text("Limpiar caché", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onClearHistory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                    ) {
                        Text("Borrar historial", maxLines = 1)
                    }
                }
            }
        }

        // 5. Actualizaciones de la App (OTA desde GitHub Releases)
        item {
            val statusText = when (updateStatus) {
                is UpdateCheckStatus.Available -> "¡Nueva versión v${updateStatus.release.versionName} lista para instalar!"
                is UpdateCheckStatus.UpToDate -> "Tienes la última versión disponible (v${updateStatus.currentVersion})"
                is UpdateCheckStatus.Checking -> "Consultando GitHub Releases..."
                is UpdateCheckStatus.Downloading -> "Descargando actualización (${(updateStatus.progress * 100).toInt()}%)..."
                is UpdateCheckStatus.ReadyToInstall -> "APK descargada y lista para instalar"
                is UpdateCheckStatus.Error -> updateStatus.message
                UpdateCheckStatus.Idle -> "Versión instalada: v${BuildConfig.VERSION_NAME} · Actualización directa desde la app"
            }
            SettingsCard(title = "Actualizaciones de Zumbido", icon = Icons.Rounded.SystemUpdate) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (updateStatus is UpdateCheckStatus.Available) ext.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onCheckAppUpdate,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .tvFocusRing(shape = RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (updateStatus is UpdateCheckStatus.Available) "Actualizar a v${updateStatus.release.versionName}" else "Buscar actualizaciones",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        // 6. Diagnóstico y Acerca de
        item {
            SettingsCard(title = "Dispositivo y Proyecto Abierto", icon = Icons.Rounded.Devices) {
                Text(
                    text = "Zumbido v${BuildConfig.VERSION_NAME} · El pulso viral en español",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Modo detectado: ${adaptive.formFactor.labelEs} (${adaptive.screenWidthDp}×${adaptive.screenHeightDp} dp)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenGitHub,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GitHub", maxLines = 1)
                    }
                    Button(
                        onClick = onRequestExit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.dangerRed),
                        modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(shape = RoundedCornerShape(14.dp))
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salir", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val ext = LocalZumbidoColors.current
    Surface(
        shape = RoundedCornerShape(ext.cardCornerDp),
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(ext.accentPrimary.copy(alpha = 0.16f))
                ) {
                    Icon(icon, null, tint = ext.accentPrimary, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = LocalZumbidoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tvFocusRing(shape = RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ext.accentPrimary)
        )
    }
}
