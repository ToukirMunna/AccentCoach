package com.toukirstudio.accentcoach.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.repository.AiCritiqueSerializer
import com.toukirstudio.accentcoach.data.repository.ComparisonSerializer
import com.toukirstudio.accentcoach.di.DispatcherProvider
import com.toukirstudio.accentcoach.domain.engine.AccentComparator
import com.toukirstudio.accentcoach.domain.engine.TdPsolaEngine
import com.toukirstudio.accentcoach.domain.model.AcousticTelemetry
import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import com.toukirstudio.accentcoach.domain.model.ShadowMode
import com.toukirstudio.accentcoach.domain.repository.AccentCritiqueGateway
import com.toukirstudio.accentcoach.domain.repository.AttemptRepository
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.PracticeAudioGateway
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PracticeViewModel(
    private val clipId: Long,
    private val clipRepository: ClipRepository,
    private val attemptRepository: AttemptRepository,
    private val audioGateway: PracticeAudioGateway,
    private val critiqueGateway: AccentCritiqueGateway,
    private val themePreferences: ThemePreferences,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()
    private var timerJob: Job? = null

    init {
        viewModelScope.launch { _uiState.update { it.copy(speed = themePreferences.defaultPlaybackSpeed.first()) } }
        viewModelScope.launch { clipRepository.observeClip(clipId).collect { clip -> _uiState.update { it.copy(clip = clip) } } }
        viewModelScope.launch {
            attemptRepository.observeAttemptsForClip(clipId).collect { attempts ->
                _uiState.update { cur ->
                    val chosen = attempts.firstOrNull { it.id == cur.activeAttempt?.id } ?: attempts.firstOrNull()
                    val comp = chosen?.let { ComparisonSerializer.decodeComparison(it.comparisonJson) }
                    val persisted = AiCritiqueSerializer.decode(chosen?.aiCritiqueJson)
                    val same = chosen?.id == cur.activeAttempt?.id
                    cur.copy(attempts = attempts, activeAttempt = chosen, activeComparison = comp, aiCritique = persisted ?: if (same) cur.aiCritique else null)
                }
            }
        }
        viewModelScope.launch { audioGateway.playingTag.collect { tag -> _uiState.update { it.copy(playingTag = tag) } } }
        viewModelScope.launch { audioGateway.playbackProgress.collect { p -> _uiState.update { it.copy(playbackProgress = p) } } }
        viewModelScope.launch {
            audioGateway.micAmplitude.collect { amp ->
                _uiState.update { st ->
                    val hist = if (st.status == PracticeStatus.RECORDING) (st.micHistory + amp).takeLast(28) else st.micHistory
                    st.copy(micAmplitude = amp, micHistory = hist)
                }
            }
        }
    }

    fun setShadowMode(mode: ShadowMode) = _uiState.update { it.copy(shadowMode = mode) }
    fun setSpeed(speed: Float) = _uiState.update { it.copy(speed = speed) }
    fun toggleLoop() = _uiState.update { it.copy(loopEnabled = !it.loopEnabled) }
    fun onPermissionDenied() = _uiState.update { it.copy(status = PracticeStatus.PERMISSION_DENIED) }
    fun openScriptDialog() = _uiState.update { it.copy(showScriptDialog = true) }
    fun closeScriptDialog() = _uiState.update { it.copy(showScriptDialog = false) }

    fun saveTranscript(transcript: String) {
        val clip = _uiState.value.clip ?: return
        _uiState.update { it.copy(showScriptDialog = false) }
        viewModelScope.launch { clipRepository.updateTranscript(clip.id, transcript) }
    }

    fun selectAttempt(attempt: Attempt) {
        val comp = ComparisonSerializer.decodeComparison(attempt.comparisonJson)
        val persisted = AiCritiqueSerializer.decode(attempt.aiCritiqueJson)
        _uiState.update { it.copy(activeAttempt = attempt, activeComparison = comp, aiCritique = persisted, critiqueError = null) }
    }

    fun requestAiCritique() {
        val state = _uiState.value
        val clip = state.clip ?: return
        val attempt = state.activeAttempt ?: return
        if (state.isCritiquing) return
        val telemetry = state.activeComparison?.toTelemetry()
        _uiState.update { it.copy(isCritiquing = true, critiqueError = null) }
        viewModelScope.launch {
            runCatching {
                val res = critiqueGateway.critique(clip.filePath, attempt.userFilePath, clip.transcript, telemetry)
                attemptRepository.updateAiCritiqueJson(attempt.id, AiCritiqueSerializer.encode(res))
                res
            }
                .onSuccess { res -> _uiState.update { it.copy(isCritiquing = false, aiCritique = res) } }
                .onFailure { err -> _uiState.update { it.copy(isCritiquing = false, critiqueError = err.message ?: "error") } }
        }
    }

    fun deleteActiveAttempt() {
        val attempt = _uiState.value.activeAttempt ?: return
        audioGateway.stopPlayback()
        viewModelScope.launch { attemptRepository.deleteAttempt(attempt.id) }
    }

    fun togglePlayReference() {
        val state = _uiState.value
        val clip = state.clip ?: return
        if (state.playingTag == "ref") audioGateway.stopPlayback()
        else audioGateway.play(viewModelScope, clip.filePath, "ref", state.speed, state.loopEnabled)
    }

    fun seekAndPlayReference(fraction: Float) {
        val state = _uiState.value
        val clip = state.clip ?: return
        val startMs = (clip.durationMs * fraction.coerceIn(0f, 0.96f)).toLong()
        audioGateway.play(viewModelScope, clip.filePath, "ref", state.speed, state.loopEnabled, startMs = startMs)
    }

    fun togglePlayUser() {
        val state = _uiState.value
        val attempt = state.activeAttempt ?: return
        if (state.playingTag == "user") audioGateway.stopPlayback()
        else audioGateway.play(viewModelScope, attempt.userFilePath, "user", state.speed, false)
    }

    fun playFullAB() {
        val state = _uiState.value
        val clip = state.clip ?: return
        val attempt = state.activeAttempt ?: return
        val userDur = state.activeComparison?.userDurationMs ?: clip.durationMs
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
        val status = _uiState.value.status
        if (status == PracticeStatus.RECORDING) stopAndAnalyzeTake()
        else if (status != PracticeStatus.ANALYZING && status != PracticeStatus.TRANSPLANTING) startTakeRecording()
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
                    audioGateway.saveTransplanted(TdPsolaEngine.transplantMelody(refBuf, userBuf))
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
        if (!audioGateway.startRecording(viewModelScope)) {
            _uiState.update { it.copy(status = PracticeStatus.PERMISSION_DENIED) }
            return
        }
        val startedAt = System.currentTimeMillis()
        _uiState.update { it.copy(status = PracticeStatus.RECORDING, micHistory = emptyList(), recordingElapsedMs = 0L) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(100L)
                _uiState.update { it.copy(recordingElapsedMs = System.currentTimeMillis() - startedAt) }
            }
        }
        if (state.shadowMode == ShadowMode.CHORUS || state.shadowMode == ShadowMode.SHADOW) {
            audioGateway.play(viewModelScope, clip.filePath, "ref_guide", state.speed, false)
        }
    }

    private fun stopAndAnalyzeTake() {
        val clip = _uiState.value.clip ?: return
        timerJob?.cancel(); timerJob = null; audioGateway.stopPlayback()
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
                    audioGateway.saveUserTake(userBuf) to AccentComparator.compare(refBuf, userBuf)
                }
                val newAttempt = Attempt(
                    id = 0L, clipId = clip.id, userFilePath = userPath, transplantedFilePath = null,
                    melodyScore = comparison.melodyScore, rhythmScore = comparison.rhythmScore,
                    soundScore = comparison.soundScore, comparisonJson = ComparisonSerializer.encodeComparison(comparison)
                )
                val insertedId = attemptRepository.saveAttempt(newAttempt)
                _uiState.update {
                    it.copy(
                        activeAttempt = newAttempt.copy(id = insertedId), activeComparison = comparison,
                        aiCritique = null, critiqueError = null, status = PracticeStatus.IDLE
                    )
                }
                if (themePreferences.autoAiCritique.first() && !comparison.isOffTarget) requestAiCritique()
            }.onFailure { _uiState.update { it.copy(status = PracticeStatus.IDLE) } }
        }
    }

    private fun ComparisonResult.toTelemetry(): AcousticTelemetry = AcousticTelemetry(
        melodyScore, rhythmScore, soundScore, rhythm.speechRateRatio,
        rhythm.userNpvi, rhythm.refNpvi, rhythm.userStressContrast, rhythm.refStressContrast, isOffTarget
    )

    override fun onCleared() { timerJob?.cancel(); audioGateway.release() }
}
