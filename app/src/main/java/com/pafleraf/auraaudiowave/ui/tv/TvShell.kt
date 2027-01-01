package com.pafleraf.auraaudiowave.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import coil.compose.AsyncImage
import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.ui.theme.AuraAmbientBackground
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraObsidian
import com.pafleraf.auraaudiowave.ui.theme.AuraSurface
import com.pafleraf.auraaudiowave.ui.theme.AuraViolet

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvShell(
    state: PersistedAppState,
    onSelectQueueIndex: (Int) -> Unit,
    onSelectCompressor: (DynamicCompressorPreset, Boolean) -> Unit,
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val currentTrack = state.queue.getOrNull(state.currentIndex)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AuraCyan,
            secondary = AuraViolet,
            background = AuraObsidian,
            surface = AuraSurface,
        ),
    ) {
        AuraAmbientBackground {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 32.dp),
            ) {
                // D-pad friendly sidebar for Google TV
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = AuraAudioWaveInfo.APP_NAME,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Google TV · Solo audio",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraCyan,
                    )
                    Spacer(Modifier.height(16.dp))

                    val navItems = listOf("En reproducción", "Cola (${state.queue.size})", "Canales", "DSP / Ajustes")
                    navItems.forEachIndexed { idx, label ->
                        Button(
                            onClick = { selectedSection = idx },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (selectedSection == idx) "▸ $label" else label)
                        }
                    }
                }

                Spacer(Modifier.width(40.dp))

                // Main 10-foot stage
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    when (selectedSection) {
                        0 -> {
                            if (currentTrack != null) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = currentTrack.thumbnailUrl,
                                        contentDescription = currentTrack.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(280.dp)
                                            .clip(RoundedCornerShape(28.dp)),
                                    )
                                    Spacer(Modifier.width(36.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "AMBIENT AUDIO STAGE",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AuraCyan,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = currentTrack.title,
                                            style = MaterialTheme.typography.headlineMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "${currentTrack.author} · ${TimeFormatting.formatDuration(currentTrack.durationSeconds)}",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(20.dp))
                                        Text(
                                            text = "Fase 1 lista · Media3 + NewPipeExtractor + búsqueda por mando en Fase 2",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            Text(
                                text = "Cola de reproducción",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(state.queue, key = { idx, t -> "$idx-${t.videoId}" }) { idx, track ->
                                    Card(
                                        onClick = {
                                            onSelectQueueIndex(idx)
                                            selectedSection = 0
                                        },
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
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            Text(
                                text = "Canales suscritos",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(state.subscriptions, key = { _, ch -> ch.channelId }) { _, channel ->
                                    Card(
                                        onClick = {},
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(18.dp)) {
                                            Text(channel.name, style = MaterialTheme.typography.titleMedium)
                                            Text("${channel.handle} · ${channel.episodes.size} episodios")
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            Text(
                                text = "Normalizador DSP en tiempo real",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                DynamicCompressorPreset.entries.forEach { preset ->
                                    Button(onClick = { onSelectCompressor(preset, true) }) {
                                        Text(
                                            if (state.compressorSettings.enabled && state.compressorSettings.preset == preset) {
                                                "✓ ${preset.label}"
                                            } else {
                                                preset.label
                                            },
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
