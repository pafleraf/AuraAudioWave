package com.pafleraf.auraaudiowave.ui.tv

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalView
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
import com.pafleraf.auraaudiowave.ZopharUiState
import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.components.QrCodeCard
import com.pafleraf.auraaudiowave.ui.theme.AuraAmbientBackground
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraDarkFallbackColors
import com.pafleraf.auraaudiowave.ui.theme.AuraObsidian
import com.pafleraf.auraaudiowave.ui.theme.AuraPaletteColors
import com.pafleraf.auraaudiowave.ui.theme.AuraSurface
import com.pafleraf.auraaudiowave.ui.theme.AuraTextPrimary
import com.pafleraf.auraaudiowave.ui.theme.AuraTextSecondary
import com.pafleraf.auraaudiowave.ui.theme.AuraViolet
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class TvDestination(val label: String, val icon: ImageVector) {
    STAGE("En reproducción", Icons.Rounded.GraphicEq),
    SEARCH("Buscar", Icons.Rounded.Search),
    ZOPHAR("Zophar Retro", Icons.Rounded.Memory),
    QUEUE("Cola", Icons.AutoMirrored.Rounded.QueueMusic),
    LIBRARY("Listas e Historial", Icons.Rounded.LibraryMusic),
    CHANNELS("Canales", Icons.Rounded.Subscriptions),
    TRANSFER("Enviar (QR)", Icons.Rounded.QrCode2),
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
    zophar: ZopharUiState,
    palette: AuraPaletteColors,
    isRefreshingChannels: Boolean,
    transferServerUrl: String?,
    statusBanner: String?,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onReorderQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSelectCompressor: (DynamicCompressorPreset, Boolean) -> Unit,
    onToggleTransferServer: () -> Unit,
    onSubscribeChannel: (String) -> Unit,
    onRefreshChannels: () -> Unit,
    onMarkChannelEpisodesSeen: (String) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onSaveQueueAsPlaylist: () -> Unit,
    onPlayHistoryItem: (HistoryItem) -> Unit,
    onLoadZopharSystems: () -> Unit,
    onToggleZopharOnlyVgm: (Boolean) -> Unit,
    onSelectZopharSystem: (ZopharSystem, Int) -> Unit,
    onZopharSearchQueryChange: (String) -> Unit,
    onSearchZopharGames: (Int) -> Unit,
    onOpenZopharGame: (ZopharGameSummary) -> Unit,
    onCloseZopharGame: () -> Unit,
    onPlayAllZopharTracks: (ZopharGamePage) -> Unit,
    onImportZopharArchive: (ZopharGamePage) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPerformSearch: (String?) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    var livingRoomMode by rememberSaveable { mutableStateOf(false) }
    val destinations = TvDestination.entries
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val currentTrack = state.queue.getOrNull(state.currentIndex)

    val animatedPrimary by animateColorAsState(targetValue = palette.primary, label = "tvAuraPrimary")
    val animatedSecondary by animateColorAsState(targetValue = palette.secondary, label = "tvAuraSecondary")

    val view = LocalView.current
    DisposableEffect(livingRoomMode) {
        if (livingRoomMode) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    androidx.compose.material3.MaterialTheme(
        colorScheme = AuraDarkFallbackColors,
    ) {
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
            if (livingRoomMode && currentTrack != null) {
                BackHandler(enabled = true) { livingRoomMode = false }
                TvAmbientFocusStage(
                    track = currentTrack,
                    playback = playback,
                    accentPrimary = animatedPrimary,
                    accentSecondary = animatedSecondary,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipPrevious = onSkipPrevious,
                    onSkipNext = onSkipNext,
                    onExit = { livingRoomMode = false },
                )
                return@MaterialTheme
            }

        AuraAmbientBackground(
            baseColor = AuraObsidian,
            accentPrimary = animatedPrimary,
            accentSecondary = animatedSecondary,
            animatePulse = playback.isPlaying,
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

                    if (statusBanner != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = statusBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF6EE7B7),
                        )
                    }

                    if (playback.errorMessage != null) {
                        Spacer(Modifier.height(6.dp))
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
                                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                                    Button(onClick = { livingRoomMode = true }) {
                                                        Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Modo Salón")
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

                        TvDestination.ZOPHAR -> {
                            TvZopharSection(
                                zophar = zophar,
                                onLoadSystems = onLoadZopharSystems,
                                onToggleOnlyVgm = onToggleZopharOnlyVgm,
                                onSelectSystem = onSelectZopharSystem,
                                onSearchQueryChange = onZopharSearchQueryChange,
                                onSearchGames = onSearchZopharGames,
                                onOpenGame = onOpenZopharGame,
                                onCloseGame = onCloseZopharGame,
                                onPlayTrack = { tr ->
                                    onPlayTrackNow(tr)
                                    selectedSection = 0
                                },
                                onPlayAllGameTracks = { game ->
                                    onPlayAllZopharTracks(game)
                                    selectedSection = 0
                                },
                                onImportOriginalArchive = { game ->
                                    onImportZopharArchive(game)
                                    selectedSection = 0
                                },
                            )
                        }

                        TvDestination.QUEUE -> {
                            Text("Cola de reproducción (${state.queue.size})", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(16.dp))
                            LazyColumn(
                                modifier = Modifier.focusRestorer(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(state.queue, key = { idx, t -> "$idx-${t.videoId}" }) { idx, track ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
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
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                AsyncImage(
                                                    model = track.thumbnailUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(12.dp)),
                                                )
                                                Spacer(Modifier.width(14.dp))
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
                                        Button(
                                            onClick = { onReorderQueue(idx, idx - 1) },
                                            enabled = idx > 0,
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir")
                                        }
                                        Button(
                                            onClick = { onReorderQueue(idx, idx + 1) },
                                            enabled = idx < state.queue.lastIndex,
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Bajar")
                                        }
                                        if (state.queue.size > 1) {
                                            Button(onClick = { onRemoveFromQueue(idx) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        TvDestination.LIBRARY -> {
                            TvLibrarySection(
                                state = state,
                                onPlayPlaylist = { pl ->
                                    onPlayPlaylist(pl)
                                    selectedSection = 0
                                },
                                onSaveQueueAsPlaylist = onSaveQueueAsPlaylist,
                                onPlayHistoryItem = { item ->
                                    onPlayHistoryItem(item)
                                    selectedSection = 0
                                },
                            )
                        }

                        TvDestination.CHANNELS -> {
                            TvChannelsSection(
                                state = state,
                                isRefreshing = isRefreshingChannels,
                                onSubscribeChannel = onSubscribeChannel,
                                onRefreshChannels = onRefreshChannels,
                                onMarkSeen = onMarkChannelEpisodesSeen,
                                onPlayTrackNow = { tr ->
                                    onPlayTrackNow(tr)
                                    selectedSection = 0
                                },
                            )
                        }

                        TvDestination.TRANSFER -> {
                            Text("Enviar desde móvil o Mac (Wi-Fi / QR)", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Escanea el código QR desde tu móvil o abre la dirección en tu Mac (en la misma Wi-Fi) para enviar enlaces de YouTube o importar un backup auratube-backup-*.json v2.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AuraTextSecondary,
                            )
                            Spacer(Modifier.height(22.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(32.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Button(onClick = onToggleTransferServer) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (transferServerUrl != null) {
                                                "Detener servidor local"
                                            } else {
                                                "Activar recepción Wi-Fi"
                                            },
                                        )
                                    }
                                    if (transferServerUrl != null) {
                                        Text(
                                            text = "Abre en tu navegador:",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AuraTextSecondary,
                                        )
                                        Text(
                                            text = transferServerUrl,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = AuraCyan,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                if (transferServerUrl != null) {
                                    QrCodeCard(content = transferServerUrl, size = 210.dp)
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
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvAmbientFocusStage(
    track: Track,
    playback: PlaybackUiState,
    accentPrimary: Color,
    accentSecondary: Color,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onExit: () -> Unit,
) {
    val durMs = playback.durationMs.coerceAtLeast(1L)
    val progress = (playback.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
    val clockFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var currentClock by remember { mutableStateOf(LocalTime.now().format(clockFormatter)) }

    LaunchedEffect(Unit) {
        while (true) {
            currentClock = LocalTime.now().format(clockFormatter)
            delay(15_000L)
        }
    }

    AuraAmbientBackground(
        baseColor = Color.Black,
        accentPrimary = accentPrimary,
        accentSecondary = accentSecondary,
        animatePulse = playback.isPlaying,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 64.dp, vertical = 44.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AUDIOWAVE · MODO SALÓN",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuraCyan,
                )
                Text(
                    text = currentClock,
                    style = MaterialTheme.typography.headlineMedium,
                    color = AuraTextPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(296.dp)
                        .clip(RoundedCornerShape(36.dp)),
                )
                Spacer(Modifier.width(48.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.displayMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = track.author,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AuraTextSecondary,
                    )
                    Spacer(Modifier.height(24.dp))
                    LinearProgressIndicator(
                        progress = { if (playback.isLiveStream) 1f else progress },
                        color = AuraCyan,
                        trackColor = AuraSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = TimeFormatting.formatDuration(playback.currentPositionMs / 1000.0),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraTextSecondary,
                        )
                        Text(
                            text = TimeFormatting.formatDuration(durMs / 1000.0),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraTextSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Button(onClick = onSkipPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Anterior")
                    }
                    Button(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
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
                }
                Button(onClick = onExit) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Salir del Modo Salón")
                }
            }
        }
    }
}
