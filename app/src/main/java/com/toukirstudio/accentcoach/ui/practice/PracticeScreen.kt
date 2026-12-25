package com.toukirstudio.accentcoach.ui.practice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.di.appContainer
import com.toukirstudio.accentcoach.di.appViewModelFactory
import com.toukirstudio.accentcoach.ui.common.ComparisonChartCard

@Composable
fun PracticeScreen(
    clipId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PracticeViewModel = viewModel(
        factory = appViewModelFactory {
            PracticeViewModel(
                clipId = clipId,
                clipRepository = appContainer.clipRepository,
                attemptRepository = appContainer.attemptRepository,
                audioGateway = appContainer.practiceAudioGateway,
                critiqueGateway = appContainer.accentCritiqueGateway,
                themePreferences = appContainer.themePreferences,
                dispatchers = appContainer.dispatchers
            )
        }
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleRecordTake() else viewModel.onPermissionDenied()
    }

    PracticeContent(
        state = state,
        onBack = onBack,
        onRecordToggle = {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted || state.status == PracticeStatus.RECORDING) {
                viewModel.toggleRecordTake()
            } else {
                micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        viewModel = viewModel,
        modifier = modifier
    )
    if (state.showScriptDialog && state.clip != null) {
        EditScriptDialog(
            initialText = state.clip?.transcript.orEmpty(),
            onDismiss = viewModel::closeScriptDialog,
            onSave = viewModel::saveTranscript
        )
    }
}

@Composable
private fun PracticeContent(
    state: PracticeUiState,
    onBack: () -> Unit,
    onRecordToggle: () -> Unit,
    viewModel: PracticeViewModel,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.clip?.title ?: stringResource(R.string.practice_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        if (state.clip == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.practice_not_found), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            PracticeBody(state = state, padding = padding, onRecordToggle = onRecordToggle, viewModel = viewModel)
        }
    }
}

@Composable
private fun PracticeBody(
    state: PracticeUiState,
    padding: PaddingValues,
    onRecordToggle: () -> Unit,
    viewModel: PracticeViewModel
) {
    val clip = state.clip ?: return
    val comparison = state.activeComparison
    val refActive = state.playingTag == "ref" || state.playingTag == "ref_guide"
    val chartCursor = if (state.playingTag == "ref" || state.playingTag == "ab_ref" || state.playingTag == "golden") {
        state.playbackProgress
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "script") {
            ScriptTeleprompterCard(
                transcript = clip.transcript,
                highlightProgress = if (refActive) state.playbackProgress else 0f,
                isActiveSpeech = refActive || state.status == PracticeStatus.RECORDING,
                onEditClick = viewModel::openScriptDialog,
                wordFeedback = state.aiCritique?.wordFeedback.orEmpty()
            )
        }
        item(key = "ladder") {
            ShadowLadderCard(mode = state.shadowMode, onModeSelected = viewModel::setShadowMode)
        }
        item(key = "transport") {
            ReferenceTransportCard(
                clip = clip, speed = state.speed, loopEnabled = state.loopEnabled,
                playingTag = state.playingTag, progress = state.playbackProgress,
                onPlayRef = viewModel::togglePlayReference, onSeek = viewModel::seekAndPlayReference,
                onToggleLoop = viewModel::toggleLoop, onSpeedSelected = viewModel::setSpeed
            )
        }
        item(key = "record") {
            RecordActionCard(
                status = state.status, micHistory = state.micHistory,
                recordingElapsedMs = state.recordingElapsedMs,
                hasAttempt = state.activeAttempt != null,
                hasTransplanted = state.activeAttempt?.transplantedFilePath != null,
                playingTag = state.playingTag, onRecordToggle = onRecordToggle,
                onPlayUser = viewModel::togglePlayUser, onPlayAB = viewModel::playFullAB,
                onTransplant = viewModel::playOrCreateTransplanted
            )
        }
        if (comparison == null) {
            item(key = "prompt") { PromptCard() }
        } else {
            if (comparison.isOffTarget) {
                item(key = "off_target") { OffTargetWarningCard() }
            }
            item(key = "hero_review") { ReviewHeroCard(comparison, state.previousAttemptDelta) }
            item(key = "ai_critique") {
                AiCritiqueCard(
                    critique = state.aiCritique,
                    isLoading = state.isCritiquing,
                    errorText = state.critiqueError,
                    onAnalyzeClick = viewModel::requestAiCritique
                )
            }
            item(key = "chart") {
                ComparisonChartCard(comparison, playbackCursor = chartCursor, onSegmentTapped = viewModel::playMismatchAB)
            }
            item(key = "rhythm") { RhythmContrastCard(comparison.rhythm) }
            item(key = "mismatches") { MismatchListSection(comparison.mismatches, onMismatchTap = viewModel::playMismatchAB) }
            item(key = "history") {
                AttemptHistorySection(
                    state.attempts, state.activeAttempt?.id,
                    onSelectAttempt = viewModel::selectAttempt,
                    onDeleteActive = viewModel::deleteActiveAttempt
                )
            }
        }
    }
}

@Composable
private fun PromptCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            stringResource(R.string.practice_prompt_record),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}
