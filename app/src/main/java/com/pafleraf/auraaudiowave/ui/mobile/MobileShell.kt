package com.pafleraf.auraaudiowave.ui.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.theme.AuraAmbientBackground

private enum class MobileDestination(val label: String, val icon: ImageVector) {
    NOW_PLAYING("Audio", Icons.Rounded.GraphicEq),
    QUEUE("Cola", Icons.AutoMirrored.Rounded.QueueMusic),
    CHANNELS("Canales", Icons.Rounded.Subscriptions),
    SETTINGS("Ajustes", Icons.Rounded.Settings),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MobileShell(
    state: PersistedAppState,
    statusBanner: String?,
    onSelectQueueIndex: (Int) -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectCompressor: (DynamicCompressorPreset, Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onTogglePureOled: (Boolean) -> Unit,
    onDismissBanner: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val destinations = MobileDestination.entries
    val currentTrack = state.queue.getOrNull(state.currentIndex)

    NavigationSuiteScaffold(
        containerColor = Color.Transparent,
        navigationSuiteItems = {
            destinations.forEachIndexed { idx, dest ->
                item(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                    label = { Text(dest.label) },
                )
            }
        },
    ) {
        AuraAmbientBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = AuraAudioWaveInfo.APP_NAME,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Solo audio · Material 3 Expressive",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = if (state.compressorSettings.enabled) {
                                "DSP · ${state.compressorSettings.preset.label}"
                            } else {
                                "DSP Off"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                if (statusBanner != null) {
                    Spacer(Modifier.height(10.dp))
                    AssistChip(
                        onClick = onDismissBanner,
                        label = { Text(statusBanner) },
                    )
                }

                Spacer(Modifier.height(18.dp))

                when (destinations[selectedTab]) {
                    MobileDestination.NOW_PLAYING -> {
                        if (currentTrack != null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.extraLarge,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AsyncImage(
                                        model = currentTrack.thumbnailUrl,
                                        contentDescription = currentTrack.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(236.dp)
                                            .clip(RoundedCornerShape(32.dp)),
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    Text(
                                        text = currentTrack.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = currentTrack.author,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(20.dp))

                                    // Material 3 Expressive Wavy Audio Progress Indicator
                                    LinearWavyProgressIndicator(
                                        progress = { 0.32f },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "00:00",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = TimeFormatting.formatDuration(currentTrack.durationSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Spacer(Modifier.height(20.dp))

                                    // Expressive Hero Transport Controls
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        FilledTonalIconButton(
                                            onClick = {
                                                if (state.currentIndex > 0) onSelectQueueIndex(state.currentIndex - 1)
                                            },
                                            modifier = Modifier.size(52.dp),
                                        ) {
                                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior")
                                        }

                                        FilledIconButton(
                                            onClick = {},
                                            shape = RoundedCornerShape(24.dp),
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.size(72.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Reproducir",
                                                modifier = Modifier.size(36.dp),
                                            )
                                        }

                                        FilledTonalIconButton(
                                            onClick = {
                                                if (state.currentIndex < state.queue.lastIndex) {
                                                    onSelectQueueIndex(state.currentIndex + 1)
                                                }
                                            },
                                            modifier = Modifier.size(52.dp),
                                        ) {
                                            Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente")
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AssistChip(
                                            onClick = onCycleRepeat,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (state.repeatMode == RepeatMode.ONE) {
                                                        Icons.Rounded.RepeatOne
                                                    } else {
                                                        Icons.Rounded.Repeat
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    when (state.repeatMode) {
                                                        RepeatMode.OFF -> "Repetir: Off"
                                                        RepeatMode.ALL -> "Repetir: Todo"
                                                        RepeatMode.ONE -> "Repetir: 1"
                                                    },
                                                )
                                            },
                                        )
                                        AssistChip(
                                            onClick = { selectedTab = 3 },
                                            label = { Text("${state.playbackRate}x") },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MobileDestination.QUEUE -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            itemsIndexed(state.queue, key = { idx, t -> "$idx-${t.videoId}" }) { idx, track ->
                                val isActive = idx == state.currentIndex
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectQueueIndex(idx)
                                            selectedTab = 0
                                        },
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isActive) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                                        },
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AsyncImage(
                                            model = track.thumbnailUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(14.dp)),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            )
                                            Text(
                                                text = "${track.author} · ${TimeFormatting.formatDuration(track.durationSeconds)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MobileDestination.CHANNELS -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            itemsIndexed(state.subscriptions, key = { _, ch -> ch.channelId }) { _, channel ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LibraryMusic,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column {
                                            Text(channel.name, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${channel.handle} · ${channel.episodes.size} episodios",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MobileDestination.SETTINGS -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Normalizador DSP en tiempo real",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = state.compressorSettings.preset.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = state.compressorSettings.enabled,
                                                onCheckedChange = { enabled ->
                                                    onSelectCompressor(state.compressorSettings.preset, enabled)
                                                },
                                            )
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        val presets = DynamicCompressorPreset.entries
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                        ) {
                                            presets.forEachIndexed { idx, preset ->
                                                val checked = state.compressorSettings.preset == preset
                                                ToggleButton(
                                                    checked = checked,
                                                    onCheckedChange = { onSelectCompressor(preset, true) },
                                                    shapes = when (idx) {
                                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                                        presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .semantics { role = Role.RadioButton },
                                                ) {
                                                    Text(
                                                        text = preset.label,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Text(
                                            "Apariencia y pantalla OLED",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        val modes = listOf(
                                            ThemeMode.SYSTEM to "Sistema",
                                            ThemeMode.DARK to "Oscuro",
                                            ThemeMode.LIGHT to "Claro",
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                        ) {
                                            modes.forEachIndexed { idx, (mode, label) ->
                                                ToggleButton(
                                                    checked = state.themeMode == mode,
                                                    onCheckedChange = { onSelectThemeMode(mode) },
                                                    shapes = when (idx) {
                                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                                        modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .semantics { role = Role.RadioButton },
                                                ) {
                                                    Text(label, maxLines = 1)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Negro puro OLED nocturno", fontWeight = FontWeight.Medium)
                                                Text(
                                                    "Fondo #000000 en horario nocturno o forzado",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = state.nightDimSettings.pureOledBlack,
                                                onCheckedChange = onTogglePureOled,
                                            )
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
