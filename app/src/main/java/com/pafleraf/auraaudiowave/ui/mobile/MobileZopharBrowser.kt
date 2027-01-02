package com.pafleraf.auraaudiowave.ui.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.ZopharUiState
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem

@Composable
fun MobileZopharBrowser(
    zophar: ZopharUiState,
    bottomPadding: Dp,
    onLoadSystems: () -> Unit,
    onToggleOnlyVgm: (Boolean) -> Unit,
    onSelectSystem: (ZopharSystem, Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchGames: (Int) -> Unit,
    onOpenGame: (ZopharGameSummary) -> Unit,
    onCloseGame: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onEnqueueTrack: (Track) -> Unit,
    onPlayAllGameTracks: (ZopharGamePage) -> Unit,
    onImportOriginalArchive: (ZopharGamePage) -> Unit,
    onOpenLocalVgmFile: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onLoadSystems()
    }

    val selectedGame = zophar.selectedGame
    BackHandler(enabled = selectedGame != null) {
        onCloseGame()
    }
    if (selectedGame != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCloseGame) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedGame.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(selectedGame.consoleName, selectedGame.developer, selectedGame.releaseDate)
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))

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
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!selectedGame.largeCoverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = selectedGame.largeCoverUrl,
                                    contentDescription = selectedGame.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                )
                                Spacer(Modifier.width(14.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onPlayAllGameTracks(selectedGame) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reproducir álbum (${selectedGame.tracks.size})")
                                }
                                if (!selectedGame.originalArchiveUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { onImportOriginalArchive(selectedGame) },
                                        enabled = !zophar.isImportingArchive,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (zophar.isImportingArchive) "Importando VGM/VGZ..." else "Importar VGM/VGZ (.zip)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(selectedGame.tracks, key = { it.id }) { entry ->
                val directTrack = selectedGame.makeDirectTrack(entry)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTrack(directTrack) },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "%02d".format(entry.trackNumber),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(30.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                text = TimeFormatting.formatDuration(entry.durationSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onEnqueueTrack(directTrack) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "Añadir a la cola")
                        }
                    }
                }
            }
        }
        return
    }

    // Systems + Search view
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = zophar.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Buscar juego en Zophar Music...") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            trailingIcon = {
                IconButton(onClick = { onSearchGames(1) }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Buscar en Zophar")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchGames(1) }),
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(onClick = onOpenLocalVgmFile) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = "Abrir .vgm/.vgz")
        }
    }

    Spacer(Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = zophar.onlyVgmSystems,
            onClick = { onToggleOnlyVgm(true) },
            leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Solo VGM/VGZ") },
        )
        FilterChip(
            selected = !zophar.onlyVgmSystems,
            onClick = { onToggleOnlyVgm(false) },
            label = { Text("Todos los sistemas") },
        )
    }

    val visibleSystems = if (zophar.onlyVgmSystems) {
        zophar.systems.filter { it.isVgmNative }
    } else {
        zophar.systems
    }

    if (visibleSystems.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            visibleSystems.forEach { sys ->
                FilterChip(
                    selected = zophar.selectedSystem?.slug == sys.slug,
                    onClick = { onSelectSystem(sys, 1) },
                    label = { Text(sys.name) },
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    if (zophar.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    } else if (zophar.errorMessage != null) {
        Text(text = zophar.errorMessage, color = MaterialTheme.colorScheme.error)
    } else {
        val dir = zophar.directoryPage
        if (dir == null) {
            Text(
                text = "Elige una consola arriba, busca un juego clásico o pulsa el icono de carpeta para abrir un archivo .vgm / .vgz local.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                items(dir.games, key = { it.id }) { game ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGame(game) },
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
                                model = game.inferredLargeCoverUrl ?: game.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(game.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                val sub = listOfNotNull(game.systemDisplayName, game.alternativeNames).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                if (dir.totalPages > 1) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AssistChip(
                                onClick = {
                                    val prev = (dir.currentPage - 1).coerceAtLeast(1)
                                    zophar.selectedSystem?.let { onSelectSystem(it, prev) } ?: onSearchGames(prev)
                                },
                                enabled = dir.currentPage > 1,
                                label = { Text("Anterior") },
                            )
                            Text(
                                text = "Página ${dir.currentPage} de ${dir.totalPages}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            AssistChip(
                                onClick = {
                                    val next = dir.currentPage + 1
                                    zophar.selectedSystem?.let { onSelectSystem(it, next) } ?: onSearchGames(next)
                                },
                                enabled = dir.hasNextPage,
                                label = { Text("Siguiente") },
                            )
                        }
                    }
                }
            }
        }
    }
}
