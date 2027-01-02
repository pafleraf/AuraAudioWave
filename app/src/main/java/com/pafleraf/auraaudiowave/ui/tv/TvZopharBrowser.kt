package com.pafleraf.auraaudiowave.ui.tv

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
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
import com.pafleraf.auraaudiowave.ZopharUiState
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraTextPrimary
import com.pafleraf.auraaudiowave.ui.theme.AuraTextSecondary

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun TvZopharSection(
    zophar: ZopharUiState,
    onLoadSystems: () -> Unit,
    onToggleOnlyVgm: (Boolean) -> Unit,
    onSelectSystem: (ZopharSystem, Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchGames: (Int) -> Unit,
    onOpenGame: (ZopharGameSummary) -> Unit,
    onCloseGame: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayAllGameTracks: (ZopharGamePage) -> Unit,
    onImportOriginalArchive: (ZopharGamePage) -> Unit,
) {
    LaunchedEffect(Unit) {
        onLoadSystems()
    }

    val selectedGame = zophar.selectedGame
    BackHandler(enabled = selectedGame != null) {
        onCloseGame()
    }
    if (selectedGame != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Button(onClick = onCloseGame) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Volver")
                }
                if (!selectedGame.largeCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = selectedGame.largeCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedGame.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(selectedGame.consoleName, selectedGame.developer, selectedGame.releaseDate)
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraTextSecondary,
                    )
                }
                Button(onClick = { onPlayAllGameTracks(selectedGame) }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Álbum (${selectedGame.tracks.size})")
                }
                if (!selectedGame.originalArchiveUrl.isNullOrBlank()) {
                    Button(
                        onClick = { onImportOriginalArchive(selectedGame) },
                        enabled = !zophar.isImportingArchive,
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (zophar.isImportingArchive) "Importando..." else "Importar VGM .zip")
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRestorer(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(selectedGame.tracks, key = { it.id }) { entry ->
                    val directTrack = selectedGame.makeDirectTrack(entry)
                    Card(
                        onClick = { onPlayTrack(directTrack) },
                        border = CardDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, AuraCyan),
                                shape = RoundedCornerShape(14.dp),
                            ),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "%02d".format(entry.trackNumber),
                                style = MaterialTheme.typography.titleMedium,
                                color = AuraCyan,
                                modifier = Modifier.width(42.dp),
                            )
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = TimeFormatting.formatDuration(entry.durationSeconds),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraTextSecondary,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = zophar.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Buscar banda sonora en Zophar's Domain...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AuraTextPrimary,
                        unfocusedTextColor = AuraTextPrimary,
                        focusedBorderColor = AuraCyan,
                        unfocusedBorderColor = AuraTextSecondary,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchGames(1) }),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onSearchGames(1) }) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Buscar")
                }
                Button(onClick = { onToggleOnlyVgm(!zophar.onlyVgmSystems) }) {
                    Text(if (zophar.onlyVgmSystems) "✓ Solo VGM/VGZ" else "Todos los sistemas")
                }
            }
        }

        val visibleSystems = if (zophar.onlyVgmSystems) {
            zophar.systems.filter { it.isVgmNative }
        } else {
            zophar.systems
        }

        if (visibleSystems.isNotEmpty()) {
            item {
                Text("Sistemas retro", style = MaterialTheme.typography.titleMedium, color = AuraTextSecondary)
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    modifier = Modifier.focusRestorer(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 32.dp),
                ) {
                    items(visibleSystems, key = { it.slug }) { sys ->
                        val selected = zophar.selectedSystem?.slug == sys.slug
                        Button(onClick = { onSelectSystem(sys, 1) }) {
                            Text(if (selected) "✓ ${sys.name}" else sys.name)
                        }
                    }
                }
            }
        }

        item {
            if (zophar.isLoading) {
                Text("Cargando catálogo de Zophar's Domain...", color = AuraCyan)
            } else if (zophar.errorMessage != null) {
                Text(zophar.errorMessage, color = Color(0xFFFCA5A5))
            } else {
                val dir = zophar.directoryPage
                if (dir == null) {
                    Text(
                        text = "Selecciona una consola o busca un juego clásico (ej. Sonic, Streets of Rage, OutRun).",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuraTextSecondary,
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Juegos (${dir.games.size}) · Página ${dir.currentPage}/${dir.totalPages}",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (dir.totalPages > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val prev = (dir.currentPage - 1).coerceAtLeast(1)
                                            zophar.selectedSystem?.let { onSelectSystem(it, prev) } ?: onSearchGames(prev)
                                        },
                                        enabled = dir.currentPage > 1,
                                    ) { Text("Anterior") }
                                    Button(
                                        onClick = {
                                            val next = dir.currentPage + 1
                                            zophar.selectedSystem?.let { onSelectSystem(it, next) } ?: onSearchGames(next)
                                        },
                                        enabled = dir.hasNextPage,
                                    ) { Text("Siguiente") }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        LazyRow(
                            modifier = Modifier.focusRestorer(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            contentPadding = PaddingValues(end = 32.dp),
                        ) {
                            items(dir.games, key = { it.id }) { game ->
                                Card(
                                    onClick = { onOpenGame(game) },
                                    border = CardDefaults.border(
                                        focusedBorder = Border(
                                            border = BorderStroke(3.dp, AuraCyan),
                                            shape = RoundedCornerShape(18.dp),
                                        ),
                                    ),
                                    modifier = Modifier.width(240.dp),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        AsyncImage(
                                            model = game.inferredLargeCoverUrl ?: game.thumbnailUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(132.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = game.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        game.systemDisplayName?.let { sys ->
                                            Text(
                                                text = sys,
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
        }
    }
}
