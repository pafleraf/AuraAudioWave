package com.pafleraf.auraaudiowave

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.domain.PlaybackDomain
import com.pafleraf.auraaudiowave.core.domain.YouTubeIDExtractor
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.persistence.LocalPersistenceStore
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class AuraAppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalPersistenceStore(File(application.filesDir, "AuraAudioWave"))

    private val _state = MutableStateFlow(PersistedAppState.initialDefault())
    val state: StateFlow<PersistedAppState> = _state.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = store.loadState()
            _state.value = loaded
        }
    }

    fun selectQueueIndex(index: Int) {
        updateState { current ->
            if (index !in current.queue.indices) current
            else current.copy(currentIndex = index)
        }
    }

    fun cycleRepeatMode() {
        updateState { current ->
            current.copy(repeatMode = PlaybackDomain.nextRepeatMode(current.repeatMode))
        }
    }

    fun selectCompressorPreset(preset: DynamicCompressorPreset, enabled: Boolean) {
        updateState { current ->
            current.copy(
                compressorSettings = DynamicCompressorSettings.withPreset(preset, enabled),
            )
        }
    }

    fun selectThemeMode(themeMode: com.pafleraf.auraaudiowave.core.models.ThemeMode) {
        updateState { current ->
            current.copy(themeMode = themeMode)
        }
    }

    fun togglePureOled(enabled: Boolean) {
        updateState { current ->
            current.copy(
                nightDimSettings = current.nightDimSettings.copy(pureOledBlack = enabled),
            )
        }
    }

    fun enqueueSharedText(rawText: String) {
        val videoId = YouTubeIDExtractor.extract(rawText)
        if (videoId == null) {
            _statusBanner.value = "No se encontró un enlace válido de YouTube."
            return
        }

        val track = Track(
            videoId = videoId,
            url = "https://www.youtube.com/watch?v=$videoId",
            title = "YouTube ($videoId)",
            author = "Pendiente de metadatos (Fase 2)",
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        )
        updateState { current ->
            val result = LibraryDomain.appendTracksToQueue(current.queue, listOf(track))
            current.copy(queue = result.queue)
        }
        _statusBanner.value = "Añadido a la cola: $videoId"
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    private fun updateState(transform: (PersistedAppState) -> PersistedAppState) {
        var nextState: PersistedAppState? = null
        _state.update { current ->
            transform(current).also { nextState = it }
        }
        val toPersist = nextState ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.saveState(toPersist) }
        }
    }
}
