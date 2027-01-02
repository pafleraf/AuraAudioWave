package com.pafleraf.auraaudiowave.ui.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.PlaybackUiState
import com.pafleraf.auraaudiowave.SearchUiState
import com.pafleraf.auraaudiowave.ZopharUiState
import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.domain.BackupImportMode
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.SleepTimerOption
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.components.QrCodeCard
import com.pafleraf.auraaudiowave.ui.theme.AuraAmbientBackground
import com.pafleraf.auraaudiowave.ui.theme.AuraPaletteColors

private enum class MobileDestination(val label: String, val icon: ImageVector) {
    NOW_PLAYING("Audio", Icons.Rounded.GraphicEq),
    SEARCH("Buscar", Icons.Rounded.Search),
    LIBRARY("Biblioteca", Icons.AutoMirrored.Rounded.QueueMusic),
    CHANNELS("Canales", Icons.Rounded.Subscriptions),
    SETTINGS("Ajustes", Icons.Rounded.Settings),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MobileShell(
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
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onReorderQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSelectCompressor: (DynamicCompressorPreset, Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onTogglePureOled: (Boolean) -> Unit,
    onToggleTransferServer: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (BackupImportMode) -> Unit,
    onSubscribeChannel: (String) -> Unit,
    onRefreshChannels: () -> Unit,
    onUnsubscribeChannel: (String) -> Unit,
    onMarkChannelEpisodesSeen: (String) -> Unit,
    onCreatePlaylist: (String, String, List<Track>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, Track) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onPlayHistoryItem: (HistoryItem) -> Unit,
    onClearHistory: () -> Unit,
    onLoadZopharSystems: () -> Unit,
    onToggleZopharOnlyVgm: (Boolean) -> Unit,
    onSelectZopharSystem: (ZopharSystem, Int) -> Unit,
    onZopharSearchQueryChange: (String) -> Unit,
    onSearchZopharGames: (Int) -> Unit,
    onOpenZopharGame: (ZopharGameSummary) -> Unit,
    onCloseZopharGame: () -> Unit,
    onPlayAllZopharTracks: (ZopharGamePage) -> Unit,
    onImportZopharArchive: (ZopharGamePage) -> Unit,
    onOpenLocalVgmFile: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPerformSearch: (String?) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
    onEnqueueTrack: (Track) -> Unit,
    onDismissBanner: () -> Unit,
    onDismissError: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchSourceTab by rememberSaveable { mutableIntStateOf(0) }
    var focusMode by rememberSaveable { mutableStateOf(false) }
    var pendingTrackForPlaylist by remember { mutableStateOf<Track?>(null) }
    val destinations = MobileDestination.entries
    val currentTrack = state.queue.getOrNull(state.currentIndex)
    val unseenTotal = remember(state.subscriptions, state.seenEpisodes, state.lastConnectionAt) {
        LibraryDomain.countNewEpisodes(state.subscriptions, state.seenEpisodes, state.lastConnectionAt).total
    }

    val animatedPrimary by animateColorAsState(targetValue = palette.primary, label = "auraPrimary")
    val animatedSecondary by animateColorAsState(targetValue = palette.secondary, label = "auraSecondary")

    // Keep screen gently awake only while Focus Mode is active
    val view = LocalView.current
    DisposableEffect(focusMode) {
        if (focusMode) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    if (focusMode && currentTrack != null) {
        BackHandler(enabled = true) { focusMode = false }
        MobileFocusModeScreen(
            track = currentTrack,
            playback = playback,
            accentPrimary = animatedPrimary,
            accentSecondary = animatedSecondary,
            onTogglePlayPause = onTogglePlayPause,
            onSkipPrevious = onSkipPrevious,
            onSkipNext = onSkipNext,
            onExitFocus = { focusMode = false },
        )
        return
    }

    NavigationSuiteScaffold(
        containerColor = Color.Transparent,
        navigationSuiteItems = {
            destinations.forEachIndexed { idx, dest ->
                item(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    alwaysShowLabel = false,
                    icon = {
                        if (dest == MobileDestination.CHANNELS && unseenTotal > 0) {
                            BadgedBox(
                                badge = {
                                    Badge {
                                        Text(if (unseenTotal > 99) "99+" else unseenTotal.toString())
                                    }
                                },
                            ) {
                                Icon(dest.icon, contentDescription = dest.label)
                            }
                        } else {
                            Icon(dest.icon, contentDescription = dest.label)
                        }
                    },
                )
            }
        },
    ) {
        AuraAmbientBackground(
            accentPrimary = animatedPrimary,
            accentSecondary = animatedSecondary,
            animatePulse = playback.isPlaying,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        ) {
                            Text(
                                text = AuraAudioWaveInfo.APP_NAME,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val streamSubtitle = buildString {
                                append("Solo audio")
                                if (playback.activeCodecLabel != null) {
                                    append(" · ${playback.activeCodecLabel}")
                                    playback.activeBitrateKbps?.let { append(" ${it}k") }
                                }
                            }
                            Text(
                                text = streamSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selectedTab == 0 && currentTrack != null) {
                                IconButton(
                                    onClick = { focusMode = true },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Fullscreen,
                                        contentDescription = "Modo enfoque",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (state.compressorSettings.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ) {
                                Text(
                                    text = if (state.compressorSettings.enabled) {
                                        "DSP · ${state.compressorSettings.preset.label}"
                                    } else {
                                        "DSP Off"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.compressorSettings.enabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    if (statusBanner != null) {
                        Spacer(Modifier.height(8.dp))
                        AssistChip(onClick = onDismissBanner, label = { Text(statusBanner) })
                    }

                    if (playback.errorMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onDismissError),
                        ) {
                            Text(
                                text = playback.errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val bottomListPadding = if (selectedTab != 0 && currentTrack != null) 96.dp else 24.dp

                    when (destinations[selectedTab]) {
                        MobileDestination.NOW_PLAYING -> {
                            if (currentTrack != null) {
                                val durMs = playback.durationMs.coerceAtLeast(1L)
                                val progress = (playback.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    shape = MaterialTheme.shapes.extraLarge,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        // Flexible Hero Artwork Zone: scales up to ~296dp on tall phones, adapts cleanly on compact screens
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val artworkSize = minOf(maxWidth * 0.90f, maxHeight * 0.94f, 296.dp)
                                                .coerceAtLeast(140.dp)
                                            Box(contentAlignment = Alignment.Center) {
                                                AsyncImage(
                                                    model = currentTrack.thumbnailUrl,
                                                    contentDescription = currentTrack.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(artworkSize)
                                                        .clip(RoundedCornerShape(32.dp)),
                                                )
                                                if (playback.isResolvingStream || playback.isBuffering) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = Color.Black.copy(alpha = 0.62f),
                                                    ) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier
                                                                .padding(14.dp)
                                                                .size(28.dp),
                                                            strokeWidth = 3.dp,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Metadata Zone
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp, bottom = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = currentTrack.title,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = currentTrack.author,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val chips = currentTrack.vgmMetadata?.chips.orEmpty()
                                            if (chips.isNotEmpty()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = chips.joinToString(" · "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }

                                        // Interactive Wavy Scrubber Zone
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(30.dp)
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                LinearWavyProgressIndicator(
                                                    progress = { if (playback.isLiveStream) 1f else progress },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                if (!playback.isLiveStream) {
                                                    var isDragging by remember(currentTrack.videoId) { mutableStateOf(false) }
                                                    val sliderState = remember(currentTrack.videoId) { SliderState(value = progress) }
                                                    LaunchedEffect(progress, isDragging) {
                                                        if (!isDragging) sliderState.value = progress
                                                    }
                                                    Slider(
                                                        state = sliderState,
                                                        onValueChange = { nextVal ->
                                                            isDragging = true
                                                            sliderState.value = nextVal
                                                        },
                                                        onValueChangeFinished = {
                                                            onSeekTo((sliderState.value * durMs).toLong())
                                                            isDragging = false
                                                        },
                                                        colors = SliderDefaults.colors(
                                                            activeTrackColor = Color.Transparent,
                                                            inactiveTrackColor = Color.Transparent,
                                                            thumbColor = MaterialTheme.colorScheme.primary,
                                                        ),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = if (playback.isLiveStream) {
                                                        "EN DIRECTO"
                                                    } else {
                                                        TimeFormatting.formatDuration(playback.currentPositionMs / 1000.0)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (playback.isLiveStream) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                                Text(
                                                    text = if (playback.isLiveStream) {
                                                        "Audio HLS"
                                                    } else {
                                                        TimeFormatting.formatDuration(durMs / 1000.0)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }

                                        // Centered Material 3 Expressive Hero Transport Controls
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                        ) {
                                            FilledTonalIconButton(
                                                onClick = { onSeekRelative(-10_000L) },
                                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                                ),
                                                modifier = Modifier.size(46.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Replay10,
                                                    contentDescription = "-10s",
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            FilledTonalIconButton(
                                                onClick = onSkipPrevious,
                                                modifier = Modifier.size(56.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.SkipPrevious,
                                                    contentDescription = "Anterior",
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            }
                                            FilledIconButton(
                                                onClick = onTogglePlayPause,
                                                shape = RoundedCornerShape(if (playback.isPlaying) 24.dp else 42.dp),
                                                colors = IconButtonDefaults.filledIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
                                                modifier = Modifier.size(84.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (playback.isPlaying) {
                                                        Icons.Rounded.Pause
                                                    } else {
                                                        Icons.Rounded.PlayArrow
                                                    },
                                                    contentDescription = if (playback.isPlaying) "Pausar" else "Reproducir",
                                                    modifier = Modifier.size(42.dp),
                                                )
                                            }
                                            FilledTonalIconButton(
                                                onClick = onSkipNext,
                                                modifier = Modifier.size(56.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.SkipNext,
                                                    contentDescription = "Siguiente",
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            }
                                            FilledTonalIconButton(
                                                onClick = { onSeekRelative(10_000L) },
                                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                                ),
                                                modifier = Modifier.size(46.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Forward10,
                                                    contentDescription = "+10s",
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }

                                        // Bottom Utility Chips Zone
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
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
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        when (state.repeatMode) {
                                                            RepeatMode.OFF -> "Off"
                                                            RepeatMode.ALL -> "Todo"
                                                            RepeatMode.ONE -> "1"
                                                        },
                                                    )
                                                },
                                            )
                                            AssistChip(
                                                onClick = onCycleSpeed,
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Speed,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = { Text("${state.playbackRate}x") },
                                            )
                                            AssistChip(
                                                onClick = onCycleSleepTimer,
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Bedtime,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = {
                                                    val timerText = when {
                                                        playback.sleepTimerRemainingSec != null ->
                                                            TimeFormatting.formatDuration(playback.sleepTimerRemainingSec.toDouble())
                                                        playback.sleepTimer == SleepTimerOption.EndOfTrack -> "Fin pista"
                                                        else -> "Sleep"
                                                    }
                                                    Text(timerText)
                                                },
                                            )
                                        }
                                    }
                                }
                            } else {
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    shape = MaterialTheme.shapes.extraLarge,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(52.dp),
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        Text(
                                            text = "Sin pistas en la cola",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Busca audio en YouTube, explora Zophar Retro o importa un archivo .vgm/.vgz.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(16.dp))
                                        FilledTonalButton(onClick = { selectedTab = 1 }) {
                                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Explorar música")
                                        }
                                    }
                                }
                            }
                        }

                        MobileDestination.SEARCH -> {
                            val sourceLabels = listOf("YouTube", "Zophar Retro / VGM")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            ) {
                                sourceLabels.forEachIndexed { idx, label ->
                                    ToggleButton(
                                        checked = searchSourceTab == idx,
                                        onCheckedChange = { searchSourceTab = idx },
                                        shapes = if (idx == 0) {
                                            ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        } else {
                                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .semantics { role = Role.RadioButton },
                                    ) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            if (searchSourceTab == 1) {
                                MobileZopharBrowser(
                                    zophar = zophar,
                                    bottomPadding = bottomListPadding,
                                    onLoadSystems = onLoadZopharSystems,
                                    onToggleOnlyVgm = onToggleZopharOnlyVgm,
                                    onSelectSystem = onSelectZopharSystem,
                                    onSearchQueryChange = onZopharSearchQueryChange,
                                    onSearchGames = onSearchZopharGames,
                                    onOpenGame = onOpenZopharGame,
                                    onCloseGame = onCloseZopharGame,
                                    onPlayTrack = { tr ->
                                        onPlayTrackNow(tr)
                                        selectedTab = 0
                                    },
                                    onEnqueueTrack = onEnqueueTrack,
                                    onPlayAllGameTracks = { game ->
                                        onPlayAllZopharTracks(game)
                                        selectedTab = 0
                                    },
                                    onImportOriginalArchive = { game ->
                                        onImportZopharArchive(game)
                                        selectedTab = 0
                                    },
                                    onOpenLocalVgmFile = onOpenLocalVgmFile,
                                )
                            } else {
                                OutlinedTextField(
                                    value = search.query,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = { Text("Buscar en YouTube o pegar enlace...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(24.dp),
                                    trailingIcon = {
                                        IconButton(onClick = { onPerformSearch(null) }) {
                                            Icon(Icons.Rounded.Search, contentDescription = "Buscar")
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { onPerformSearch(null) }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(10.dp))

                                if (search.isSearching) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else if (search.errorMessage != null) {
                                    Text(
                                        text = search.errorMessage,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = bottomListPadding),
                                    ) {
                                        items(search.results, key = { it.videoId }) { track ->
                                            Card(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        onPlayTrackNow(track)
                                                        selectedTab = 0
                                                    },
                                                shape = MaterialTheme.shapes.large,
                                                colors = CardDefaults.cardColors(
                                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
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
                                                            .size(58.dp)
                                                            .clip(RoundedCornerShape(14.dp)),
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = track.title,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            fontWeight = FontWeight.Medium,
                                                        )
                                                        Text(
                                                            text = "${track.author} · ${TimeFormatting.formatDuration(track.durationSeconds)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    IconButton(onClick = { onEnqueueTrack(track) }) {
                                                        Icon(Icons.Rounded.Add, contentDescription = "Añadir a la cola")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MobileDestination.LIBRARY -> {
                            MobileLibraryTab(
                                state = state,
                                bottomPadding = bottomListPadding,
                                onSelectQueueIndex = { idx ->
                                    onSelectQueueIndex(idx)
                                    selectedTab = 0
                                },
                                onReorderQueue = onReorderQueue,
                                onRemoveFromQueue = onRemoveFromQueue,
                                onPlayTrackNow = { tr ->
                                    onPlayTrackNow(tr)
                                    selectedTab = 0
                                },
                                onPlayPlaylist = { pl ->
                                    onPlayPlaylist(pl)
                                    selectedTab = 0
                                },
                                onCreatePlaylist = onCreatePlaylist,
                                onDeletePlaylist = onDeletePlaylist,
                                onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                                onRequestAddToPlaylist = { tr -> pendingTrackForPlaylist = tr },
                                onPlayHistoryItem = { item ->
                                    onPlayHistoryItem(item)
                                    selectedTab = 0
                                },
                                onClearHistory = onClearHistory,
                            )
                        }

                        MobileDestination.CHANNELS -> {
                            MobileChannelsTab(
                                state = state,
                                isRefreshing = isRefreshingChannels,
                                bottomPadding = bottomListPadding,
                                onSubscribeChannel = onSubscribeChannel,
                                onRefreshChannels = onRefreshChannels,
                                onUnsubscribeChannel = onUnsubscribeChannel,
                                onMarkSeen = onMarkChannelEpisodesSeen,
                                onPlayTrackNow = { tr ->
                                    onPlayTrackNow(tr)
                                    selectedTab = 0
                                },
                                onEnqueueTrack = onEnqueueTrack,
                                onRequestAddToPlaylist = { tr -> pendingTrackForPlaylist = tr },
                            )
                        }

                        MobileDestination.SETTINGS -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(bottom = bottomListPadding),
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

                                item {
                                    MobileBackupCard(
                                        onExportBackup = onExportBackup,
                                        onImportBackup = onImportBackup,
                                    )
                                }

                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Envío rápido Wi-Fi / QR",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        "Recibe enlaces de YouTube o backups JSON v2 desde tu Mac u otro móvil",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Icon(Icons.Rounded.QrCode2, contentDescription = null)
                                            }
                                            Spacer(Modifier.height(12.dp))
                                            FilledTonalButton(
                                                onClick = onToggleTransferServer,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    if (transferServerUrl != null) {
                                                        "Detener servidor local"
                                                    } else {
                                                        "Activar recepción por Wi-Fi / QR"
                                                    },
                                                )
                                            }
                                            if (transferServerUrl != null) {
                                                Spacer(Modifier.height(14.dp))
                                                QrCodeCard(content = transferServerUrl, size = 160.dp)
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = transferServerUrl,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Persistent Floating Expressive Mini-Player on secondary tabs
                pendingTrackForPlaylist?.let { targetTrack ->
                    AddToPlaylistDialog(
                        track = targetTrack,
                        playlists = state.playlists,
                        onAddToPlaylist = onAddTrackToPlaylist,
                        onCreateAndAdd = { name, tr -> onCreatePlaylist(name, "", listOf(tr)) },
                        onDismiss = { pendingTrackForPlaylist = null },
                    )
                }

                AnimatedVisibility(
                    visible = selectedTab != 0 && currentTrack != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (currentTrack != null) {
                        val durMs = playback.durationMs.coerceAtLeast(1L)
                        val progress = (playback.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            tonalElevation = 8.dp,
                            shadowElevation = 10.dp,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTab = 0 },
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = currentTrack.thumbnailUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentTrack.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = currentTrack.author,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    FilledIconButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (playback.isPlaying) {
                                                Icons.Rounded.Pause
                                            } else {
                                                Icons.Rounded.PlayArrow
                                            },
                                            contentDescription = "Reproducir o pausar",
                                        )
                                    }
                                    IconButton(onClick = onSkipNext) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente")
                                    }
                                }
                                LinearWavyProgressIndicator(
                                    progress = { if (playback.isLiveStream) 1f else progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MobileFocusModeScreen(
    track: Track,
    playback: PlaybackUiState,
    accentPrimary: Color,
    accentSecondary: Color,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onExitFocus: () -> Unit,
) {
    val durMs = playback.durationMs.coerceAtLeast(1L)
    val progress = (playback.currentPositionMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

    AuraAmbientBackground(
        accentPrimary = accentPrimary,
        accentSecondary = accentSecondary,
        animatePulse = playback.isPlaying,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MODO ENFOQUE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FilledTonalIconButton(onClick = onExitFocus) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Salir del modo enfoque")
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(276.dp)
                        .clip(RoundedCornerShape(36.dp)),
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = track.author,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LinearWavyProgressIndicator(
                    progress = { if (playback.isLiveStream) 1f else progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = TimeFormatting.formatDuration(playback.currentPositionMs / 1000.0),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = TimeFormatting.formatDuration(durMs / 1000.0),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(22.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior")
                    }
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        shape = RoundedCornerShape(if (playback.isPlaying) 24.dp else 40.dp),
                        modifier = Modifier.size(80.dp),
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir o pausar",
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente")
                    }
                }
            }
        }
    }
}
