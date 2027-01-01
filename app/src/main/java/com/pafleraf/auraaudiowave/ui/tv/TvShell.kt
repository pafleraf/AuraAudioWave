package com.pafleraf.auraaudiowave.ui.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.ModalNavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.rememberDrawerState
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.PlaybackUiState
import com.pafleraf.auraaudiowave.SearchUiState
import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.theme.AuraAmbientBackground
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraObsidian
import com.pafleraf.auraaudiowave.ui.theme.AuraPaletteColors
import com.pafleraf.auraaudiowave.ui.theme.AuraSurface
import com.pafleraf.auraaudiowave.ui.theme.AuraTextPrimary
import com.pafleraf.auraaudiowave.ui.theme.AuraTextSecondary
import com.pafleraf.auraaudiowave.ui.theme.AuraViolet

private enum class TvDestination(val label: String, val icon: ImageVector) {
    STAGE("En reproducción", Icons.Rounded.GraphicEq),
    SEARCH("Buscar", Icons.Rounded.Search),
    QUEUE("Cola", Icons.AutoMirrored.Rounded.QueueMusic),
    CHANNELS("Canales", Icons.Rounded.Subscriptions),
    SETTINGS("DSP y Ajustes", Icons.Rounded.Settings),
}

private val TvQuickSearchTags = listOf(
    "Lofi Hip Hop",
    "Synthwave Radio",
    "Ambient Study",
    "Retro VGM OST",
    "Jazz Café",
)

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun TvShell(
    state: PersistedAppState,
    playback: PlaybackUiState,
    search: SearchUiState,
    palette: AuraPaletteColors,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSelectCompressor: (DynamicCompressorPreset, Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPerformSearch: (String?) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val destinations = TvDestination.entries
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val currentTrack = state.queue.getOrNull(state.currentIndex)

    val animatedPrimary by animateColorAsState(targetValue = palette.primary, label = "tvAuraPrimary")
    val animatedSecondary by animateColorAsState(targetValue = palette.secondary, label = "tvAuraSecondary")

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AuraCyan,
            onPrimary = Color(0xFF04131E),
            secondary = AuraViolet,
            background = AuraObsidian,
            onBackground = AuraTextPrimary,
            surface = AuraSurface,
            onSurface = AuraTextPrimary,
            onSurfaceVariant = AuraTextSecondary,
        ),
    ) {
        AuraAmbientBackground(
            baseColor = AuraObsidian,
            accentPrimary = animatedPrimary,
            accentSecondary = animatedSecondary,
        ) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        destinations.forEachIndexed { idx, dest ->
                            NavigationDrawerItem(
                                selected = selectedSection == idx,
                                onClick = {
                                    selectedSection = idx
                                    drawerState.setValue(DrawerValue.Closed)
                                },
                                leadingContent = {
                                    Icon(imageVector = dest.icon, contentDescription = dest.label)
                                },
                            ) {
                                Text(dest.label, maxLines = 1)
                            }
                        }
                    }
                },
            ) {
                // 10-foot overscan-safe content container
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 88.dp, end = 48.dp, top = 32.dp, bottom = 32.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = AuraAudioWaveInfo.APP_NAME,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val badge = buildString {
                            append("Google TV · Solo audio")
                            playback.activeCodecLabel?.let { append(" · $it") }
                            if (state.compressorSettings.enabled) {
                                append(" · DSP ${state.compressorSettings.preset.label}")
                            }
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelLarge,
                            color = AuraCyan,
                        )
                    }

                    if (playback.errorMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = playback.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFCA5A5),
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    when (destinations[selectedSection]) {
                        TvDestination.STAGE -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRestorer(),
                                verticalArrangement = Arrangement.spacedBy(26.dp),
                            ) {
                                item {
                                    if (currentTrack != null) {
                                        val durMs = playback.durationMs.coerceAtLeast(1L)
                                        val progress = (playback.currentPositionMs.toFloat() / durMs.toFloat())
                                            .coerceIn(0f, 1f)

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AsyncImage(
                                                model = currentTrack.thumbnailUrl,
                                                contentDescription = currentTrack.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(236.dp)
                                                    .clip(RoundedCornerShape(28.dp)),
                                            )
                                            Spacer(Modifier.width(36.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = when {
                                                        playback.isResolvingStream -> "EXTRAYENDO AUDIO YOUTUBE..."
                                                        playback.isBuffering -> "CARGANDO BUFFER..."
                                                        playback.isLiveStream -> "EN DIRECTO · SOLO AUDIO"
                                                        playback.isPlaying -> "REPRODUCIENDO AHORA"
                                                        else -> "EN PAUSA"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = AuraCyan,
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = currentTrack.title,
                                                    style = MaterialTheme.typography.displaySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = currentTrack.author,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = AuraTextSecondary,
                                                )
                                                Spacer(Modifier.height(14.dp))
                                                LinearProgressIndicator(
                                                    progress = { if (playback.isLiveStream) 1f else progress },
                                                    color = AuraCyan,
                                                    trackColor = AuraSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(50)),
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = TimeFormatting.formatDuration(playback.currentPositionMs / 1000.0),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AuraTextSecondary,
                                                    )
                                                    Text(
                                                        text = TimeFormatting.formatDuration(durMs / 1000.0),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AuraTextSecondary,
                                                    )
                                                }
                                                Spacer(Modifier.height(18.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                                    Button(onClick = onSkipPrevious) {
                                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = null)
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Anterior")
                                                    }
                                                    Button(onClick = onTogglePlayPause) {
                                                        Icon(
                                                            imageVector = if (playback.isPlaying) {
                                                                Icons.Rounded.Pause
                                                            } else {
                                                                Icons.Rounded.PlayArrow
                                                            },
                                                            contentDescription = null,
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(if (playback.isPlaying) "Pausar" else "Reproducir")
                                                    }
                                                    Button(onClick = onSkipNext) {
                                                        Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Siguiente")
                                                    }
                                                    Button(onClick = onCycleSpeed) {
                                                        Text("${state.playbackRate}x")
                                                    }
                                                    Button(onClick = onCycleSleepTimer) {
                                                        Text(playback.sleepTimer.label)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Column {
                                        Text(
                                            text = "A continuación en cola",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        LazyRow(
                                            modifier = Modifier.focusRestorer(),
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                            contentPadding = PaddingValues(end = 32.dp),
                                        ) {
                                            itemsIndexed(state.queue, key = { idx, t -> "$idx-${t.videoId}" }) { idx, track ->
                                                Card(
                                                    onClick = { onSelectQueueIndex(idx) },
                                                    border = CardDefaults.border(
                                                        focusedBorder = Border(
                                                            border = BorderStroke(3.dp, AuraCyan),
                                                            shape = RoundedCornerShape(18.dp),
                                                        ),
                                                    ),
                                                    shape = CardDefaults.shape(RoundedCornerShape(18.dp)),
                                                    modifier = Modifier.width(250.dp),
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp)) {
                                                        AsyncImage(
                                                            model = track.thumbnailUrl,
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(118.dp)
                                                                .clip(RoundedCornerShape(12.dp)),
                                                        )
                                                        Spacer(Modifier.height(10.dp))
                                                        Text(
                                                            text = track.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = track.author,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = AuraTextSecondary,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        TvDestination.SEARCH -> {
                            Text("Buscar audio en YouTube", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedTextField(
                                    value = search.query,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = { Text("Escribe o usa el micrófono del mando...") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = AuraTextPrimary,
                                        unfocusedTextColor = AuraTextPrimary,
                                        focusedBorderColor = AuraCyan,
                                        unfocusedBorderColor = AuraTextSecondary,
                                    ),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { onPerformSearch(null) }),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(onClick = { onPerformSearch(null) }) {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Buscar")
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            LazyRow(
                                modifier = Modifier.focusRestorer(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(TvQuickSearchTags) { tag ->
                                    Button(onClick = { onPerformSearch(tag) }) {
                                        Text(tag)
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            if (search.isSearching) {
                                Text("Buscando en YouTube...", color = AuraCyan)
                            } else if (search.errorMessage != null) {
                                Text(search.errorMessage, color = Color(0xFFFCA5A5))
                            } else {
                                LazyRow(
                                    modifier = Modifier.focusRestorer(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    items(search.results, key = { it.videoId }) { track ->
                                        Card(
                                            onClick = {
                                                onPlayTrackNow(track)
                                                selectedSection = 0
                                            },
                                            border = CardDefaults.border(
                                                focusedBorder = Border(
                                                    border = BorderStroke(3.dp, AuraCyan),
                                                    shape = RoundedCornerShape(18.dp),
                                                ),
                                            ),
                                            modifier = Modifier.width(260.dp),
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                AsyncImage(
                                                    model = track.thumbnailUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(126.dp)
                                                        .clip(RoundedCornerShape(12.dp)),
                                                )
                                                Spacer(Modifier.height(10.dp))
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${track.author} · ${TimeFormatting.formatDuration(track.durationSeconds)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = AuraTextSecondary,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        TvDestination.QUEUE -> {
                            Text("Cola de reproducción", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(16.dp))
                            LazyColumn(
                                modifier = Modifier.focusRestorer(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(state.queue, key = { idx, t -> "$idx-${t.videoId}" }) { idx, track ->
                                    Card(
                                        onClick = {
                                            onSelectQueueIndex(idx)
                                            selectedSection = 0
                                        },
                                        border = CardDefaults.border(
                                            focusedBorder = Border(
                                                border = BorderStroke(2.dp, AuraCyan),
                                                shape = RoundedCornerShape(16.dp),
                                            ),
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AsyncImage(
                                                model = track.thumbnailUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                            )
                                            Spacer(Modifier.width(16.dp))
                                            Column {
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${track.author} · ${TimeFormatting.formatDuration(track.durationSeconds)}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = AuraTextSecondary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        TvDestination.CHANNELS -> {
                            Text("Canales suscritos", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(16.dp))
                            LazyRow(
                                modifier = Modifier.focusRestorer(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                itemsIndexed(state.subscriptions, key = { _, ch -> ch.channelId }) { _, channel ->
                                    Card(
                                        onClick = {},
                                        border = CardDefaults.border(
                                            focusedBorder = Border(
                                                border = BorderStroke(3.dp, AuraCyan),
                                                shape = RoundedCornerShape(20.dp),
                                            ),
                                        ),
                                        modifier = Modifier.width(280.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(20.dp)) {
                                            Text(channel.name, style = MaterialTheme.typography.titleLarge)
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "${channel.handle} · ${channel.episodes.size} episodios",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = AuraTextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        TvDestination.SETTINGS -> {
                            Text("Normalizador DSP en tiempo real", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = state.compressorSettings.preset.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AuraTextSecondary,
                            )
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                DynamicCompressorPreset.entries.forEach { preset ->
                                    val selected = state.compressorSettings.enabled &&
                                        state.compressorSettings.preset == preset
                                    Button(onClick = { onSelectCompressor(preset, true) }) {
                                        Text(if (selected) "✓ ${preset.label}" else preset.label)
                                    }
                                }
                                Button(onClick = { onSelectCompressor(state.compressorSettings.preset, false) }) {
                                    Text(if (!state.compressorSettings.enabled) "✓ Desactivado" else "Desactivar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
