package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.model.ShadowMode
import com.toukirstudio.accentcoach.ui.common.MiniWaveform

@Composable
fun ShadowLadderCard(
    mode: ShadowMode,
    onModeSelected: (ShadowMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val hintRes = when (mode) {
        ShadowMode.REPEAT -> R.string.mode_repeat_hint
        ShadowMode.CHORUS -> R.string.mode_chorus_hint
        ShadowMode.SHADOW -> R.string.mode_shadow_hint
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == ShadowMode.REPEAT, onClick = { onModeSelected(ShadowMode.REPEAT) }, label = { Text(stringResource(R.string.mode_repeat)) })
                FilterChip(selected = mode == ShadowMode.CHORUS, onClick = { onModeSelected(ShadowMode.CHORUS) }, label = { Text(stringResource(R.string.mode_chorus)) })
                FilterChip(selected = mode == ShadowMode.SHADOW, onClick = { onModeSelected(ShadowMode.SHADOW) }, label = { Text(stringResource(R.string.mode_shadow)) })
            }
            Text(stringResource(hintRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ReferenceTransportCard(
    clip: Clip,
    speed: Float,
    loopEnabled: Boolean,
    playingTag: String?,
    progress: Float,
    onPlayRef: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleLoop: () -> Unit,
    onSpeedSelected: (Float) -> Unit
) {
    val refActive = playingTag == "ref" || playingTag == "ref_guide"
    val curProg = if (refActive) progress else 0f
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    val shownProg = if (dragging) dragPos else curProg
    val totalSec = clip.durationMs / 1000f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniWaveform(peaks = clip.waveformPeaks, progress = shownProg, modifier = Modifier.fillMaxWidth().height(38.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Slider(
                    value = shownProg,
                    onValueChange = { dragging = true; dragPos = it },
                    onValueChangeFinished = { dragging = false; onSeek(dragPos) },
                    modifier = Modifier.weight(1f).height(24.dp),
                    valueRange = 0f..1f
                )
                Text(stringResource(R.string.playback_time_format, totalSec * shownProg, totalSec), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TransportButtonRow(playingTag == "ref", loopEnabled, onPlayRef, onToggleLoop)
            SpeedChipsRow(speed, onSpeedSelected)
        }
    }
}

@Composable
private fun TransportButtonRow(
    isPlayingRef: Boolean,
    loopEnabled: Boolean,
    onPlayRef: () -> Unit,
    onToggleLoop: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onPlayRef, modifier = Modifier.weight(1f)) {
            Icon(if (isPlayingRef) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(stringResource(if (isPlayingRef) R.string.action_stop else R.string.action_play_ref))
        }
        FilterChip(
            selected = loopEnabled,
            onClick = onToggleLoop,
            leadingIcon = { Icon(Icons.Default.Loop, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(stringResource(R.string.action_loop)) }
        )
    }
}

@Composable
private fun SpeedChipsRow(speed: Float, onSpeedSelected: (Float) -> Unit) {
    val speeds = listOf(0.75f, 0.90f, 1.00f, 1.15f)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        speeds.forEach { spd ->
            FilterChip(
                selected = kotlin.math.abs(speed - spd) < 0.02f,
                onClick = { onSpeedSelected(spd) },
                label = { Text(stringResource(R.string.speed_chip_format, spd)) }
            )
        }
    }
}

@Composable
fun RecordActionCard(
    status: PracticeStatus,
    micHistory: List<Float>,
    recordingElapsedMs: Long,
    hasAttempt: Boolean,
    hasTransplanted: Boolean,
    playingTag: String?,
    onRecordToggle: () -> Unit,
    onPlayUser: () -> Unit,
    onPlayAB: () -> Unit,
    onTransplant: () -> Unit
) {
    val isRecording = status == PracticeStatus.RECORDING
    val isBusy = status == PracticeStatus.ANALYZING || status == PracticeStatus.TRANSPLANTING
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onRecordToggle,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(if (isRecording) R.string.action_stop_take else R.string.action_record))
            }
            StatusFeedbackRow(status, micHistory, recordingElapsedMs)
            if (hasAttempt && !isRecording) {
                PlaybackComparisonButtons(hasTransplanted, isBusy, playingTag, onPlayUser, onPlayAB, onTransplant)
            }
        }
    }
}

@Composable
private fun StatusFeedbackRow(status: PracticeStatus, micHistory: List<Float>, elapsedMs: Long) {
    when (status) {
        PracticeStatus.RECORDING -> {
            MiniWaveform(
                peaks = if (micHistory.isEmpty()) List(28) { 0.08f } else micHistory,
                modifier = Modifier.fillMaxWidth().height(34.dp),
                inactiveColor = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
            )
            Text(stringResource(R.string.recording_elapsed_format, elapsedMs / 1000f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
        PracticeStatus.ANALYZING -> {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.status_analyzing), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PracticeStatus.TRANSPLANTING -> {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.status_transplanting), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PracticeStatus.TOO_SHORT -> Text(stringResource(R.string.status_take_too_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        PracticeStatus.PERMISSION_DENIED -> Text(stringResource(R.string.permission_record_denied), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        PracticeStatus.IDLE -> Unit
    }
}

@Composable
private fun PlaybackComparisonButtons(
    hasTransplanted: Boolean,
    isBusy: Boolean,
    playingTag: String?,
    onPlayUser: () -> Unit,
    onPlayAB: () -> Unit,
    onTransplant: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPlayUser, modifier = Modifier.weight(1f)) {
            Icon(if (playingTag == "user") Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text(stringResource(R.string.action_play_user))
        }
        OutlinedButton(onClick = onPlayAB, modifier = Modifier.weight(1f)) {
            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text(stringResource(R.string.action_play_ab))
        }
    }
    OutlinedButton(onClick = onTransplant, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text(stringResource(if (hasTransplanted) R.string.action_play_transplanted else R.string.action_transplant))
    }
}
