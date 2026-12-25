package com.toukirstudio.accentcoach.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.GeminiTtsModel
import com.toukirstudio.accentcoach.domain.model.GeminiTtsVoice

@Composable
fun GeminiSettingsCard(
    selectedModelId: String,
    selectedVoiceName: String,
    autoAiCritique: Boolean,
    apiKeyOverride: String,
    apiKeySavedNotice: Boolean,
    onModelSelected: (String) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onAutoAiCritiqueToggled: (Boolean) -> Unit,
    onApiKeySaved: (String) -> Unit,
    onApiKeyEdited: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.gemini_settings_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.gemini_model_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GeminiTtsModel.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedModelId == preset.modelId,
                        onClick = { onModelSelected(preset.modelId) },
                        label = { Text(preset.displayName) }
                    )
                }
            }
            Text(stringResource(R.string.gemini_voice_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items = GeminiTtsVoice.entries, key = { it.name }) { voice ->
                    FilterChip(
                        selected = selectedVoiceName.equals(voice.voiceName, ignoreCase = true),
                        onClick = { onVoiceSelected(voice.voiceName) },
                        label = { Text(voice.voiceName) }
                    )
                }
            }
            AutoCritiqueToggleRow(autoAiCritique, onAutoAiCritiqueToggled)
            ApiKeyOverrideRow(apiKeyOverride, apiKeySavedNotice, onApiKeySaved, onApiKeyEdited)
        }
    }
}

@Composable
private fun AutoCritiqueToggleRow(enabled: Boolean, onToggled: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.gemini_auto_critique_title), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.gemini_auto_critique_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = enabled, onCheckedChange = onToggled)
    }
}

@Composable
private fun ApiKeyOverrideRow(
    currentKey: String,
    savedNotice: Boolean,
    onSave: (String) -> Unit,
    onEdited: () -> Unit
) {
    var draft by remember(currentKey) { mutableStateOf(currentKey) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it; onEdited() },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = { Text(stringResource(R.string.gemini_api_key_label)) },
            placeholder = { Text(stringResource(R.string.gemini_api_key_hint)) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (savedNotice) stringResource(R.string.gemini_api_key_saved) else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Button(onClick = { onSave(draft) }) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}
