package com.toukirstudio.accentcoach.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.repository.AiCritiqueSerializer
import com.toukirstudio.accentcoach.domain.engine.WeakPointAggregator
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.model.GeminiTtsModel
import com.toukirstudio.accentcoach.domain.model.GeminiTtsVoice
import com.toukirstudio.accentcoach.domain.model.TtsSpeakingStyle
import com.toukirstudio.accentcoach.domain.model.WeakPointStat
import com.toukirstudio.accentcoach.domain.repository.AttemptRepository
import com.toukirstudio.accentcoach.domain.repository.ClipImporter
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.PracticeAudioGateway
import com.toukirstudio.accentcoach.domain.repository.TtsClipGenerator
import com.toukirstudio.accentcoach.domain.repository.WeakPointDrillGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LibraryBanner {
    data class Imported(val sourceName: String, val count: Int) : LibraryBanner
    data object PermissionMissing : LibraryBanner
    data class Error(val detail: String) : LibraryBanner
}

data class LibraryUiState(
    val clips: List<Clip> = emptyList(),
    val weakPoints: List<WeakPointStat> = emptyList(),
    val isImporting: Boolean = false,
    val isGeneratingTts: Boolean = false,
    val isGeneratingDrill: Boolean = false,
    val showGenerateDialog: Boolean = false,
    val defaultGeminiVoice: String = GeminiTtsVoice.DEFAULT_VOICE_NAME,
    val isRecordingRef: Boolean = false,
    val micAmplitude: Float = 0f,
    val banner: LibraryBanner? = null,
    val renameTarget: Clip? = null,
    val deleteTarget: Clip? = null
)

class LibraryViewModel(
    private val clipRepository: ClipRepository,
    private val attemptRepository: AttemptRepository,
    private val clipImporter: ClipImporter,
    private val audioGateway: PracticeAudioGateway,
    private val ttsClipGenerator: TtsClipGenerator,
    private val weakPointDrillGateway: WeakPointDrillGateway,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            clipRepository.observeClips()
                .catch { e -> _uiState.update { it.copy(banner = LibraryBanner.Error(e.message.orEmpty())) } }
                .collect { clips -> _uiState.update { it.copy(clips = clips) } }
        }
        viewModelScope.launch {
            attemptRepository.observeAllAttempts()
                .catch { /* keep weakPoints empty if DB stream errors */ }
                .collect { attempts ->
                    val critiques = attempts.mapNotNull { AiCritiqueSerializer.decode(it.aiCritiqueJson) }
                    val stats = WeakPointAggregator.aggregate(critiques, maxItems = 4)
                    _uiState.update { it.copy(weakPoints = stats) }
                }
        }
        viewModelScope.launch {
            audioGateway.micAmplitude.collect { amp ->
                _uiState.update { it.copy(micAmplitude = amp) }
            }
        }
        viewModelScope.launch {
            themePreferences.geminiVoiceName.collect { voice ->
                _uiState.update { it.copy(defaultGeminiVoice = voice) }
            }
        }
    }

    fun openGenerateDialog() = _uiState.update { it.copy(showGenerateDialog = true, banner = null) }
    fun closeGenerateDialog() = _uiState.update { it.copy(showGenerateDialog = false) }

    fun generateTtsClip(
        text: String,
        voiceName: String,
        style: TtsSpeakingStyle,
        sourceLabel: String,
        onCreated: (Long) -> Unit
    ) {
        if (_uiState.value.isGeneratingTts || _uiState.value.isGeneratingDrill) return
        _uiState.update { it.copy(showGenerateDialog = false, isGeneratingTts = true, banner = null) }
        viewModelScope.launch {
            runCatching {
                val modelId = themePreferences.geminiModelId.first().ifBlank { GeminiTtsModel.DEFAULT_MODEL_ID }
                ttsClipGenerator.generateClip(text, voiceName, modelId, style, sourceLabel)
            }.onSuccess { clipId ->
                _uiState.update { it.copy(isGeneratingTts = false) }
                onCreated(clipId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingTts = false,
                        banner = LibraryBanner.Error(err.message ?: "TTS failed")
                    )
                }
            }
        }
    }

    fun drillWeakPoint(
        stat: WeakPointStat,
        sourceLabel: String,
        onCreated: (Long) -> Unit
    ) {
        if (_uiState.value.isGeneratingTts || _uiState.value.isGeneratingDrill) return
        _uiState.update { it.copy(isGeneratingDrill = true, banner = null) }
        viewModelScope.launch {
            runCatching {
                val sentence = weakPointDrillGateway.generateDrillText(stat.area, stat.recentExamples)
                val voice = themePreferences.geminiVoiceName.first().ifBlank { GeminiTtsVoice.DEFAULT_VOICE_NAME }
                val modelId = themePreferences.geminiModelId.first().ifBlank { GeminiTtsModel.DEFAULT_MODEL_ID }
                ttsClipGenerator.generateClip(sentence, voice, modelId, TtsSpeakingStyle.NATURAL, sourceLabel)
            }.onSuccess { clipId ->
                _uiState.update { it.copy(isGeneratingDrill = false) }
                onCreated(clipId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingDrill = false,
                        banner = LibraryBanner.Error(err.message ?: "Drill failed")
                    )
                }
            }
        }
    }

    fun importAudio(uriString: String, fallbackTitle: String) {
        if (_uiState.value.isImporting) return
        _uiState.update { it.copy(isImporting = true, banner = null) }
        viewModelScope.launch {
            runCatching { clipImporter.importFromUri(uriString, fallbackTitle) }
                .onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            banner = LibraryBanner.Imported(outcome.sourceName, outcome.slicedCount)
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isImporting = false, banner = LibraryBanner.Error(err.message ?: "unknown"))
                    }
                }
        }
    }

    fun toggleRecordReference(titlePrefix: String, sourceLabel: String) {
        if (_uiState.value.isRecordingRef) {
            _uiState.update { it.copy(isRecordingRef = false, isImporting = true) }
            viewModelScope.launch {
                val buf = audioGateway.stopRecording()
                val title = titlePrefix.format(_uiState.value.clips.size + 1)
                runCatching { clipImporter.saveRecordedReference(buf, title, sourceLabel) }
                    .onSuccess {
                        _uiState.update { it.copy(isImporting = false, banner = LibraryBanner.Imported(sourceLabel, 1)) }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isImporting = false, banner = LibraryBanner.Error(err.message ?: "short")) }
                    }
            }
        } else {
            val started = audioGateway.startRecording(viewModelScope)
            if (started) _uiState.update { it.copy(isRecordingRef = true, banner = null) }
            else _uiState.update { it.copy(banner = LibraryBanner.PermissionMissing) }
        }
    }

    fun onPermissionDenied() = _uiState.update { it.copy(banner = LibraryBanner.PermissionMissing) }
    fun dismissBanner() = _uiState.update { it.copy(banner = null) }
    fun requestRename(clip: Clip) = _uiState.update { it.copy(renameTarget = clip) }
    fun cancelRename() = _uiState.update { it.copy(renameTarget = null) }
    fun confirmRename(newTitle: String) {
        val target = _uiState.value.renameTarget ?: return
        _uiState.update { it.copy(renameTarget = null) }
        viewModelScope.launch { clipRepository.renameClip(target.id, newTitle) }
    }

    fun requestDelete(clip: Clip) = _uiState.update { it.copy(deleteTarget = clip) }
    fun cancelDelete() = _uiState.update { it.copy(deleteTarget = null) }
    fun confirmDelete() {
        val target = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(deleteTarget = null) }
        viewModelScope.launch { clipRepository.deleteClip(target.id) }
    }

    override fun onCleared() {
        if (_uiState.value.isRecordingRef) audioGateway.release()
    }
}
