package com.toukirstudio.accentcoach.ui.practice

import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.ShadowMode

enum class PracticeStatus {
    IDLE,
    RECORDING,
    ANALYZING,
    TRANSPLANTING,
    TOO_SHORT,
    PERMISSION_DENIED
}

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
    val micAmplitude: Float = 0f,
    val micHistory: List<Float> = emptyList(),
    val recordingElapsedMs: Long = 0L,
    val showScriptDialog: Boolean = false,
    val aiCritique: AiCritique? = null,
    val isCritiquing: Boolean = false,
    val critiqueError: String? = null
) {
    val previousAttemptDelta: Int?
        get() {
            val active = activeAttempt ?: return null
            val idx = attempts.indexOfFirst { it.id == active.id }
            if (idx < 0 || idx + 1 >= attempts.size) return null
            return active.overallScore - attempts[idx + 1].overallScore
        }
}
