package com.pafleraf.auraaudiowave.ui.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.core.domain.BackupImportMode
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.components.ListeningHistoryChart

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MobileLibraryTab(
    state: PersistedAppState,
    bottomPadding: Dp,
    onSelectQueueIndex: (Int) -> Unit,
    onReorderQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String, String, List<Track>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onRequestAddToPlaylist: (Track) -> Unit,
    onPlayHistoryItem: (HistoryItem) -> Unit,
    onClearHistory: () -> Unit,
) {
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    var queueFilter by rememberSaveable { mutableStateOf("") }
    var historyFilter by rememberSaveable { mutableStateOf("") }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var expandedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    val subTabs = listOf(
        "Cola (${state.queue.size})",
        "Listas (${state.playlists.size})",
        "Historial (${state.history.size})",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        subTabs.forEachIndexed { idx, label ->
            ToggleButton(
                checked = subTab == idx,
                onCheckedChange = { subTab = idx },
                shapes = when (idx) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    subTabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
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

    when (subTab) {
        0 -> {
            val filteredQueue = remember(state.queue, queueFilter) {
                LibraryDomain.filterQueueTracks(state.queue, queueFilter)
            }
            OutlinedTextField(
                value = queueFilter,
                onValueChange = { queueFilter = it },
                placeholder = { Text("Filtrar cola...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                items(filteredQueue, key = { it.id }) { item ->
                    val idx = item.realIdx
                    val track = item.track
                    val isActive = idx == state.currentIndex
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectQueueIndex(idx) },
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
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = track.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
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
                            IconButton(
                                onClick = { onRequestAddToPlaylist(track) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Añadir a lista")
                            }
                            if (queueFilter.isBlank()) {
                                IconButton(
                                    onClick = { onReorderQueue(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir")
                                }
                                IconButton(
                                    onClick = { onReorderQueue(idx, idx + 1) },
                                    enabled = idx < state.queue.lastIndex,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Bajar")
                                }
                            }
                            if (state.queue.size > 1) {
                                IconButton(
                                    onClick = { onRemoveFromQueue(idx) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
                                }
                            }
                        }
                    }
                }
            }
        }

        1 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { showCreatePlaylistDialog = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nueva lista")
                }
                OutlinedButton(
                    onClick = {
                        onCreatePlaylist(
                            "Cola guardada (${TimeFormatting.localDateKey()})",
                            "Creada desde la cola activa",
                            state.queue,
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Guardar cola")
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                items(state.playlists, key = { it.id }) { playlist ->
                    val expanded = expandedPlaylistId == playlist.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedPlaylistId = if (expanded) null else playlist.id
                            },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        ),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${playlist.tracks.size} pistas" +
                                            if (playlist.description.isNotBlank()) " · ${playlist.description}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onPlayPlaylist(playlist) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Reproducir lista")
                                }
                                IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar lista")
                                }
                            }
                            if (expanded) {
                                Spacer(Modifier.height(8.dp))
                                if (playlist.tracks.isEmpty()) {
                                    Text(
                                        text = "Lista vacía. Añade pistas desde Buscar, Cola o Canales.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    playlist.tracks.forEach { tr ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onPlayTrackNow(tr) }
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AsyncImage(
                                                model = tr.thumbnailUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tr.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    tr.author,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveTrackFromPlaylist(playlist.id, tr.videoId) },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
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

        2 -> {
            val filteredHistory = remember(state.history, historyFilter) {
                LibraryDomain.filterHistoryItems(state.history, historyFilter)
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        ),
                    ) {
                        ListeningHistoryChart(
                            dailyListeningSeconds = state.dailyListeningSeconds,
                            barColor = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = historyFilter,
                            onValueChange = { historyFilter = it },
                            placeholder = { Text("Buscar historial...") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f),
                        )
                        if (state.history.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Text("Limpiar")
                            }
                        }
                    }
                }
                items(filteredHistory, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayHistoryItem(item) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = item.track.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "${item.track.author} · ${TimeFormatting.formatRelativeTime(item.playedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.lastPosition > 5) {
                                    Text(
                                        text = "Reanudar en ${TimeFormatting.formatDuration(item.lastPosition.toDouble())}",
                                        style = MaterialTheme.typography.labelSmall,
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

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Nueva lista de reproducción") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Descripción (opcional)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePlaylist(name, desc, emptyList())
                        showCreatePlaylistDialog = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
fun MobileChannelsTab(
    state: PersistedAppState,
    isRefreshing: Boolean,
    bottomPadding: Dp,
    onSubscribeChannel: (String) -> Unit,
    onRefreshChannels: () -> Unit,
    onUnsubscribeChannel: (String) -> Unit,
    onMarkSeen: (String) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
    onEnqueueTrack: (Track) -> Unit,
    onRequestAddToPlaylist: (Track) -> Unit,
) {
    var channelQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("all") }

    val unseenCounts = remember(state.subscriptions, state.seenEpisodes, state.lastConnectionAt) {
        LibraryDomain.countNewEpisodes(state.subscriptions, state.seenEpisodes, state.lastConnectionAt)
    }
    val episodes = remember(state.subscriptions, selectedFilter, state.seenEpisodes, state.lastConnectionAt) {
        LibraryDomain.getDisplayedChannelEpisodes(
            subscriptions = state.subscriptions,
            selectedChannelFilter = selectedFilter,
            channelEpisodeOrder = emptyList(),
            seenEpisodes = state.seenEpisodes,
            lastConnectionAt = state.lastConnectionAt,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = channelQuery,
            onValueChange = { channelQuery = it },
            placeholder = { Text("@canal, nombre o URL de YouTube...") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (channelQuery.isNotBlank()) {
                    onSubscribeChannel(channelQuery)
                    channelQuery = ""
                }
            }),
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = {
                if (channelQuery.isNotBlank()) {
                    onSubscribeChannel(channelQuery)
                    channelQuery = ""
                }
            },
            enabled = !isRefreshing && channelQuery.isNotBlank(),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Suscribirse")
        }
    }

    Spacer(Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = onRefreshChannels,
            enabled = !isRefreshing,
            leadingIcon = {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            },
            label = { Text(if (isRefreshing) "Actualizando..." else "Actualizar RSS") },
        )
        if (unseenCounts.total > 0) {
            AssistChip(
                onClick = { onMarkSeen(selectedFilter) },
                leadingIcon = {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Marcar vistos (${unseenCounts.total})") },
            )
        }
    }

    Spacer(Modifier.height(8.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedFilter == "all",
            onClick = { selectedFilter = "all" },
            label = { Text("Todos (${unseenCounts.total})") },
        )
        state.subscriptions.forEach { ch ->
            val newCount = unseenCounts.counts[ch.channelId] ?: 0
            FilterChip(
                selected = selectedFilter == ch.channelId,
                onClick = { selectedFilter = ch.channelId },
                label = {
                    Text(if (newCount > 0) "${ch.name} · $newCount" else ch.name)
                },
                trailingIcon = if (selectedFilter == ch.channelId) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Cancelar suscripción",
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    onUnsubscribeChannel(ch.channelId)
                                    selectedFilter = "all"
                                },
                        )
                    }
                } else {
                    null
                },
            )
        }
    }

    Spacer(Modifier.height(10.dp))

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        items(episodes, key = { "${it.channelId}-${it.videoId}" }) { ep ->
            val isNew = LibraryDomain.isEpisodeUnseen(ep, state.seenEpisodes, state.lastConnectionAt)
            val track = ep.toTrack()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayTrackNow(track) },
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
                        model = ep.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isNew) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "NUEVO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = ep.channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = ep.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = TimeFormatting.formatRelativeTime(ep.publishedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onEnqueueTrack(track) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Añadir a la cola")
                    }
                    IconButton(onClick = { onRequestAddToPlaylist(track) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Añadir a lista")
                    }
                }
            }
        }
    }
}

@Composable
fun MobileBackupCard(
    onExportBackup: () -> Unit,
    onImportBackup: (BackupImportMode) -> Unit,
) {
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
                        "Copia de seguridad JSON v2",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "100 % compatible con AuraTubeMac y AuraTube Web",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.Backup, contentDescription = null)
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onExportBackup,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Exportar auratube-backup.json")
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onImportBackup(BackupImportMode.MERGE) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Importar (Fusionar)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onImportBackup(BackupImportMode.REPLACE) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Sustituir", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<Playlist>,
    onAddToPlaylist: (String, Track) -> Unit,
    onCreateAndAdd: (String, Track) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir a lista") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                playlists.forEach { pl ->
                    FilledTonalButton(
                        onClick = {
                            onAddToPlaylist(pl.id, track)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("${pl.name} (${pl.tracks.size})")
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("O crear nueva lista...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                Button(onClick = {
                    onCreateAndAdd(newName, track)
                    onDismiss()
                }) { Text("Crear y añadir") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}
