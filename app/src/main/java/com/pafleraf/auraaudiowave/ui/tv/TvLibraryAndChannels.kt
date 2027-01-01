package com.pafleraf.auraaudiowave.ui.tv

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.components.ListeningHistoryChart
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraSurface
import com.pafleraf.auraaudiowave.ui.theme.AuraTextPrimary
import com.pafleraf.auraaudiowave.ui.theme.AuraTextSecondary

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun TvLibrarySection(
    state: PersistedAppState,
    onPlayPlaylist: (Playlist) -> Unit,
    onSaveQueueAsPlaylist: () -> Unit,
    onPlayHistoryItem: (HistoryItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Playlists row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Listas personalizadas (${state.playlists.size})", style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onSaveQueueAsPlaylist) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar cola como lista")
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyRow(
                modifier = Modifier.focusRestorer(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(end = 32.dp),
            ) {
                items(state.playlists, key = { it.id }) { playlist ->
                    Card(
                        onClick = { onPlayPlaylist(playlist) },
                        border = CardDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(3.dp, AuraCyan),
                                shape = RoundedCornerShape(20.dp),
                            ),
                        ),
                        modifier = Modifier.width(280.dp),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AuraCyan)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${playlist.tracks.size} pistas",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraTextSecondary,
                            )
                            if (playlist.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = playlist.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuraTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7-day listening chart
        item {
            ListeningHistoryChart(
                dailyListeningSeconds = state.dailyListeningSeconds,
                barColor = AuraCyan,
                trackColor = AuraSurface,
                labelColor = AuraTextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 48.dp),
            )
        }

        // Recent History row with resume point
        item {
            Text("Historial reciente (${state.history.size})", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(14.dp))
            if (state.history.isEmpty()) {
                Text("Aún no has reproducido pistas.", color = AuraTextSecondary)
            } else {
                LazyRow(
                    modifier = Modifier.focusRestorer(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(end = 32.dp),
                ) {
                    items(state.history.take(20), key = { it.id }) { item ->
                        Card(
                            onClick = { onPlayHistoryItem(item) },
                            border = CardDefaults.border(
                                focusedBorder = Border(
                                    border = BorderStroke(3.dp, AuraCyan),
                                    shape = RoundedCornerShape(18.dp),
                                ),
                            ),
                            modifier = Modifier.width(250.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                AsyncImage(
                                    model = item.track.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = item.track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (item.lastPosition > 5) {
                                        "Reanudar ${TimeFormatting.formatDuration(item.lastPosition.toDouble())}"
                                    } else {
                                        item.track.author
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.lastPosition > 5) AuraCyan else AuraTextSecondary,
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

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun TvChannelsSection(
    state: PersistedAppState,
    isRefreshing: Boolean,
    onSubscribeChannel: (String) -> Unit,
    onRefreshChannels: () -> Unit,
    onMarkSeen: (String) -> Unit,
    onPlayTrackNow: (Track) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Suscribirse por @handle o nombre de canal...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AuraTextPrimary,
                        unfocusedTextColor = AuraTextPrimary,
                        focusedBorderColor = AuraCyan,
                        unfocusedBorderColor = AuraTextSecondary,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (query.isNotBlank()) {
                            onSubscribeChannel(query)
                            query = ""
                        }
                    }),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (query.isNotBlank()) {
                            onSubscribeChannel(query)
                            query = ""
                        }
                    },
                    enabled = !isRefreshing && query.isNotBlank(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Suscribirse")
                }
                Button(onClick = onRefreshChannels, enabled = !isRefreshing) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRefreshing) "Actualizando..." else "Actualizar")
                }
                if (unseenCounts.total > 0) {
                    Button(onClick = { onMarkSeen(selectedFilter) }) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Vistos (${unseenCounts.total})")
                    }
                }
            }
        }

        item {
            LazyRow(
                modifier = Modifier.focusRestorer(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Button(onClick = { selectedFilter = "all" }) {
                        Text(if (selectedFilter == "all") "✓ Todos (${unseenCounts.total})" else "Todos (${unseenCounts.total})")
                    }
                }
                items(state.subscriptions, key = { it.channelId }) { ch ->
                    val newCount = unseenCounts.counts[ch.channelId] ?: 0
                    val prefix = if (selectedFilter == ch.channelId) "✓ " else ""
                    val suffix = if (newCount > 0) " ($newCount)" else ""
                    Button(onClick = { selectedFilter = ch.channelId }) {
                        Text("$prefix${ch.name}$suffix")
                    }
                }
            }
        }

        item {
            Text("Episodios recientes", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.focusRestorer(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(end = 32.dp),
            ) {
                items(episodes, key = { "${it.channelId}-${it.videoId}" }) { ep ->
                    val isNew = LibraryDomain.isEpisodeUnseen(ep, state.seenEpisodes, state.lastConnectionAt)
                    Card(
                        onClick = { onPlayTrackNow(ep.toTrack()) },
                        border = CardDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(3.dp, AuraCyan),
                                shape = RoundedCornerShape(18.dp),
                            ),
                        ),
                        modifier = Modifier.width(268.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            AsyncImage(
                                model = ep.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isNew) "● NUEVO · ${ep.channelName}" else ep.channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNew) AuraCyan else AuraTextSecondary,
                                maxLines = 1,
                            )
                            Text(
                                text = ep.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = TimeFormatting.formatRelativeTime(ep.publishedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
