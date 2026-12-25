package com.toukirstudio.accentcoach.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.repository.ComparisonSerializer
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.AccentComparator
import com.toukirstudio.accentcoach.domain.engine.TdPsolaEngine
import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import com.toukirstudio.accentcoach.domain.model.ShadowMode
import com.toukirstudio.accentcoach.domain.repository.AttemptRepository
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.PracticeAudioGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PracticeStatus { IDLE, RECORDING, ANALYZING, TRANSPLANTING, TOO_SHORT, PERMISSION_DENIED }

data class PracticeUiState(
    val clip: Clip? = null,
    val attempts: List<Attempt> = emptyList(),
    val activeAttempt: Attempt? = null,
    val activeComparison: ComparisonResult? = null,
    val shadowMode: ShadowMode = ShadowMode.REPEAT,
    val speed: Float = 1.0f,
    val loopEnabled: Boolean = false,
    val status: PracticeStatus = PracticeStatus.IDLE,
    val playingTag: String? = null,
    val playbackProgress: Float = 0f,
    val micAmplitude: Float = 0f
)

class PracticeViewModel(
    private val clipId: Long,
    private val clipRepository: ClipRepository,
    private val attemptRepository: AttemptRepository,
    private val audioGateway: PracticeAudioGateway,
    private val themePreferences: ThemePreferences,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedSpeed = themePreferences.defaultPlaybackSpeed.first()
            _uiState.update { it.copy(speed = savedSpeed) }
        }
        viewModelScope.launch {
            clipRepository.observeClip(clipId).collect { clip ->
                _uiState.update { it.copy(clip = clip) }
            }
        }
        viewModelScope.launch {
            attemptRepository.observeAttemptsForClip(clipId).collect { attempts ->
                _uiState.update { current ->
                    val chosen = attempts.firstOrNull { it.id == current.activeAttempt?.id }
                        ?: attempts.firstOrNull()
                    val comp = chosen?.let { ComparisonSerializer.decodeComparison(it.comparisonJson) }
                    current.copy(attempts = attempts, activeAttempt = chosen, activeComparison = comp)
                }
            }
        }
        viewModelScope.launch { audioGateway.playingTag.collect { tag -> _uiState.update { it.copy(playingTag = tag) } } }
        viewModelScope.launch { audioGateway.playbackProgress.collect { p -> _uiState.update { it.copy(playbackProgress = p) } } }
        viewModelScope.launch { audioGateway.micAmplitude.collect { amp -> _uiState.update { it.copy(micAmplitude = amp) } } }
    }

    fun setShadowMode(mode: ShadowMode) = _uiState.update { it.copy(shadowMode = mode) }
    fun setSpeed(speed: Float) = _uiState.update { it.copy(speed = speed) }
    fun toggleLoop() = _uiState.update { it.copy(loopEnabled = !it.loopEnabled) }
    fun onPermissionDenied() = _uiState.update { it.copy(status = PracticeStatus.PERMISSION_DENIED) }

    fun selectAttempt(attempt: Attempt) {
        val comp = ComparisonSerializer.decodeComparison(attempt.comparisonJson)
        _uiState.update { it.copy(activeAttempt = attempt, activeComparison = comp) }
    }

    fun togglePlayReference() {
        val state = _uiState.value
        val clip = state.clip ?: return
        if (state.playingTag == "ref") {
            audioGateway.stopPlayback()
        } else {
            audioGateway.play(viewModelScope, clip.filePath, "ref", state.speed, state.loopEnabled)
        }
    }

    fun togglePlayUser() {
        val state = _uiState.value
        val attempt = state.activeAttempt ?: return
        if (state.playingTag == "user") {
            audioGateway.stopPlayback()
        } else {
            audioGateway.play(viewModelScope, attempt.userFilePath, "user", state.speed, false)
        }
    }

    fun playFullAB() {
        val state = _uiState.value
        val clip = state.clip ?: return
        val attempt = state.activeAttempt ?: return
        val comp = state.activeComparison
        val userDur = comp?.userDurationMs ?: clip.durationMs
        audioGateway.playAB(viewModelScope, clip.filePath, 0L, clip.durationMs, attempt.userFilePath, 0L, userDur, state.speed)
    }

    fun playMismatchAB(seg: MismatchSegment) {
        val state = _uiState.value
        val clip = state.clip ?: return
        val attempt = state.activeAttempt ?: return
        audioGateway.playAB(
            viewModelScope, clip.filePath, seg.refStartMs, seg.refEndMs.coerceAtLeast(seg.refStartMs + 250L),
            attempt.userFilePath, seg.userStartMs, seg.userEndMs.coerceAtLeast(seg.userStartMs + 250L), state.speed
        )
    }

    fun toggleRecordTake() {
        val state = _uiState.value
        if (state.status == PracticeStatus.RECORDING) {
            stopAndAnalyzeTake()
        } else if (state.status != PracticeStatus.ANALYZING && state.status != PracticeStatus.TRANSPLANTING) {
            startTakeRecording()
        }
    }

    fun playOrCreateTransplanted() {
        val state = _uiState.value
        val clip = state.clip ?: return
        val attempt = state.activeAttempt ?: return
        val existing = attempt.transplantedFilePath
        if (existing != null) {
            if (state.playingTag == "golden") audioGateway.stopPlayback()
            else audioGateway.play(viewModelScope, existing, "golden", state.speed, false)
            return
        }
        _uiState.update { it.copy(status = PracticeStatus.TRANSPLANTING) }
        viewModelScope.launch {
            runCatching {
                val outPath = withContext(dispatchers.default) {
                    val refBuf = audioGateway.readAudio(clip.filePath)
                    val userBuf = audioGateway.readAudio(attempt.userFilePath)
                    val morphed = TdPsolaEngine.transplantMelody(refBuf, userBuf)
                    audioGateway.saveTransplanted(morphed)
                }
                attemptRepository.updateTransplantedPath(attempt.id, outPath)
                audioGateway.play(viewModelScope, outPath, "golden", _uiState.value.speed, false)
            }
            _uiState.update { it.copy(status = PracticeStatus.IDLE) }
        }
    }

    private fun startTakeRecording() {
        val state = _uiState.value
        val clip = state.clip ?: return
        audioGateway.stopPlayback()
        val started = audioGateway.startRecording(viewModelScope)
        if (!started) {
            _uiState.update { it.copy(status = PracticeStatus.PERMISSION_DENIED) }
            return
        }
        _uiState.update { it.copy(status = PracticeStatus.RECORDING) }
        if (state.shadowMode == ShadowMode.CHORUS || state.shadowMode == ShadowMode.SHADOW) {
            audioGateway.play(viewModelScope, clip.filePath, "ref_guide", state.speed, false)
        }
    }

    private fun stopAndAnalyzeTake() {
        val clip = _uiState.value.clip ?: return
        audioGateway.stopPlayback()
        _uiState.update { it.copy(status = PracticeStatus.ANALYZING) }
        viewModelScope.launch {
            val userBuf = audioGateway.stopRecording()
            if (userBuf.durationMs < 400L) {
                _uiState.update { it.copy(status = PracticeStatus.TOO_SHORT) }
                return@launch
            }
            runCatching {
                val (userPath, comparison) = withContext(dispatchers.default) {
                    val refBuf = audioGateway.readAudio(clip.filePath)
                    val comp = AccentComparator.compare(refBuf, userBuf)
                    val path = audioGateway.saveUserTake(userBuf)
                    path to comp
                }
                val newAttempt = Attempt(
                    id = 0L, clipId = clip.id, userFilePath = userPath, transplantedFilePath = null,
                    melodyScore = comparison.melodyScore, rhythmScore = comparison.rhythmScore,
                    soundScore = comparison.soundScore, comparisonJson = ComparisonSerializer.encodeComparison(comparison)
                )
                val insertedId = attemptRepository.saveAttempt(newAttempt)
                _uiState.update {
                    it.copy(
                        activeAttempt = newAttempt.copy(id = insertedId),
                        activeComparison = comparison,
                        status = PracticeStatus.IDLE
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(status = PracticeStatus.IDLE) }
            }
        }
    }

    override fun onCleared() {
        audioGateway.release()
    }
}
