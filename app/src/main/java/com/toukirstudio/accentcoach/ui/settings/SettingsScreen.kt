package com.toukirstudio.accentcoach.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.data.preferences.ThemeMode
import com.toukirstudio.accentcoach.di.appContainer
import com.toukirstudio.accentcoach.di.appViewModelFactory

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(
        factory = appViewModelFactory { SettingsViewModel(appContainer.themePreferences) }
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        onBack = onBack,
        onThemeSelected = viewModel::onThemeSelected,
        onDynamicToggled = viewModel::onDynamicColorToggled,
        onSpeedSelected = viewModel::onDefaultSpeedSelected,
        onModelSelected = viewModel::onGeminiModelSelected,
        onVoiceSelected = viewModel::onGeminiVoiceSelected,
        onAutoAiCritiqueToggled = viewModel::onAutoAiCritiqueToggled,
        onApiKeySaved = viewModel::onGeminiApiKeySaved,
        onApiKeyEdited = viewModel::clearApiKeySavedNotice,
        modifier = modifier
    )
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onBack: () -> Unit,
    onThemeSelected: (ThemeMode) -> Unit,
    onDynamicToggled: (Boolean) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onModelSelected: (String) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onAutoAiCritiqueToggled: (Boolean) -> Unit,
    onApiKeySaved: (String) -> Unit,
    onApiKeyEdited: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ThemeSettingsCard(
                selectedMode = state.themeMode,
                dynamicEnabled = state.dynamicColor,
                onThemeSelected = onThemeSelected,
                onDynamicToggled = onDynamicToggled
            )
            SpeedSettingsCard(
                selectedSpeed = state.defaultPlaybackSpeed,
                onSpeedSelected = onSpeedSelected
            )
            GeminiSettingsCard(
                selectedModelId = state.geminiModelId,
                selectedVoiceName = state.geminiVoiceName,
                autoAiCritique = state.autoAiCritique,
                apiKeyOverride = state.geminiApiKeyOverride,
                apiKeySavedNotice = state.apiKeySavedNotice,
                onModelSelected = onModelSelected,
                onVoiceSelected = onVoiceSelected,
                onAutoAiCritiqueToggled = onAutoAiCritiqueToggled,
                onApiKeySaved = onApiKeySaved,
                onApiKeyEdited = onApiKeyEdited
            )
            InfoCard(
                icon = Icons.Default.ContentCut,
                title = stringResource(R.string.auto_slice_info_title),
                body = stringResource(R.string.auto_slice_info_body)
            )
            InfoCard(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.offline_privacy_title),
                body = stringResource(R.string.offline_privacy_body)
            )
        }
    }
}

@Composable
private fun ThemeSettingsCard(
    selectedMode: ThemeMode,
    dynamicEnabled: Boolean,
    onThemeSelected: (ThemeMode) -> Unit,
    onDynamicToggled: (Boolean) -> Unit
) {
    val supportsMonet = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.theme_selector_title), style = MaterialTheme.typography.titleSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip(R.string.theme_system, selectedMode == ThemeMode.SYSTEM) {
                    onThemeSelected(ThemeMode.SYSTEM)
                }
                ThemeChip(R.string.theme_light, selectedMode == ThemeMode.LIGHT) {
                    onThemeSelected(ThemeMode.LIGHT)
                }
                ThemeChip(R.string.theme_dark, selectedMode == ThemeMode.DARK) {
                    onThemeSelected(ThemeMode.DARK)
                }
            }
            if (supportsMonet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.dynamic_monet_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.dynamic_monet_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = dynamicEnabled, onCheckedChange = onDynamicToggled)
                }
            }
        }
    }
}

@Composable
private fun ThemeChip(labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun SpeedSettingsCard(selectedSpeed: Float, onSpeedSelected: (Float) -> Unit) {
    val speeds = listOf(0.75f, 0.90f, 1.00f, 1.15f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.default_speed_title), style = MaterialTheme.typography.titleSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                speeds.forEach { spd ->
                    val isSelected = kotlin.math.abs(selectedSpeed - spd) < 0.02f
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSpeedSelected(spd) },
                        label = { Text(stringResource(R.string.speed_chip_format, spd)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
