package com.toukirstudio.accentcoach.ui.library

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.di.appContainer
import com.toukirstudio.accentcoach.di.appViewModelFactory
import com.toukirstudio.accentcoach.domain.model.Clip
import com.toukirstudio.accentcoach.domain.model.WeakPointStat

@Composable
fun LibraryScreen(
    onOpenClip: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(
        factory = appViewModelFactory {
            LibraryViewModel(
                appContainer.clipRepository,
                appContainer.attemptRepository,
                appContainer.clipImporter,
                appContainer.practiceAudioGateway,
                appContainer.ttsClipGenerator,
                appContainer.weakPointDrillGateway,
                appContainer.themePreferences
            )
        }
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fallbackTitle = stringResource(R.string.library_fallback_title)
    val refTitleFormat = stringResource(R.string.library_ref_title_format)
    val micSourceLabel = stringResource(R.string.library_ref_source_mic)
    val ttsSourceLabel = stringResource(R.string.library_tts_source_label)
    val drillSourceLabel = stringResource(R.string.library_drill_source_label)

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importAudio(it.toString(), fallbackTitle) }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.toggleRecordReference(refTitleFormat, micSourceLabel) else viewModel.onPermissionDenied()
    }

    LibraryContent(
        state = state,
        onOpenClip = onOpenClip,
        onOpenSettings = onOpenSettings,
        onGenerateClick = viewModel::openGenerateDialog,
        onDrillWeakPoint = { stat -> viewModel.drillWeakPoint(stat, drillSourceLabel, onOpenClip) },
        onImportClick = { importLauncher.launch(arrayOf("audio/*")) },
        onRecordClick = {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted || state.isRecordingRef) viewModel.toggleRecordReference(refTitleFormat, micSourceLabel)
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        onDismissBanner = viewModel::dismissBanner,
        onRequestRename = viewModel::requestRename,
        onCancelRename = viewModel::cancelRename,
        onConfirmRename = viewModel::confirmRename,
        onRequestDelete = viewModel::requestDelete,
        onCancelDelete = viewModel::cancelDelete,
        onConfirmDelete = viewModel::confirmDelete,
        modifier = modifier
    )
    if (state.showGenerateDialog) {
        GenerateAudioDialog(
            defaultVoiceName = state.defaultGeminiVoice,
            onDismiss = viewModel::closeGenerateDialog,
            onGenerate = { text, voice, style ->
                viewModel.generateTtsClip(text, voice, style, ttsSourceLabel, onOpenClip)
            }
        )
    }
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    onOpenClip: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onGenerateClick: () -> Unit,
    onDrillWeakPoint: (WeakPointStat) -> Unit,
    onImportClick: () -> Unit,
    onRecordClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onRequestRename: (Clip) -> Unit,
    onCancelRename: () -> Unit,
    onConfirmRename: (String) -> Unit,
    onRequestDelete: (Clip) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.library_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.library_subtitle), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LibraryList(
            state = state,
            padding = padding,
            onOpenClip = onOpenClip,
            onGenerateClick = onGenerateClick,
            onDrillWeakPoint = onDrillWeakPoint,
            onImportClick = onImportClick,
            onRecordClick = onRecordClick,
            onDismissBanner = onDismissBanner,
            onRequestRename = onRequestRename,
            onRequestDelete = onRequestDelete
        )
    }
    state.renameTarget?.let { RenameClipDialog(clip = it, onCancel = onCancelRename, onConfirm = onConfirmRename) }
    state.deleteTarget?.let { DeleteClipDialog(clip = it, onCancel = onCancelDelete, onConfirm = onConfirmDelete) }
}

@Composable
private fun LibraryList(
    state: LibraryUiState,
    padding: PaddingValues,
    onOpenClip: (Long) -> Unit,
    onGenerateClick: () -> Unit,
    onDrillWeakPoint: (WeakPointStat) -> Unit,
    onImportClick: () -> Unit,
    onRecordClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onRequestRename: (Clip) -> Unit,
    onRequestDelete: (Clip) -> Unit
) {
    val busy = state.isImporting || state.isGeneratingTts || state.isGeneratingDrill
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hero_actions") {
            LibraryHeroActions(
                isImporting = state.isImporting,
                isGeneratingTts = state.isGeneratingTts,
                isRecording = state.isRecordingRef,
                micAmplitude = state.micAmplitude,
                onGenerateClick = onGenerateClick,
                onImportClick = onImportClick,
                onRecordClick = onRecordClick
            )
        }
        if (state.weakPoints.isNotEmpty()) {
            item(key = "weak_points") {
                WeakPointsCard(
                    weakPoints = state.weakPoints,
                    isBusy = busy || state.isRecordingRef,
                    isGeneratingDrill = state.isGeneratingDrill,
                    onDrillClick = onDrillWeakPoint
                )
            }
        }
        state.banner?.let { banner ->
            item(key = "banner") { LibraryBannerCard(banner = banner, onDismiss = onDismissBanner) }
        }
        if (state.clips.isEmpty()) {
            item(key = "empty_card") { LibraryEmptyCard() }
        } else {
            items(items = state.clips, key = { it.id }) { clip ->
                ClipCard(
                    clip = clip,
                    onOpen = { onOpenClip(clip.id) },
                    onRename = { onRequestRename(clip) },
                    onDelete = { onRequestDelete(clip) }
                )
            }
        }
    }
}
