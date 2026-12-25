package com.toukirstudio.accentcoach.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.GeminiTtsVoice
import com.toukirstudio.accentcoach.domain.model.TtsSpeakingStyle

@Composable
fun GenerateAudioDialog(
    defaultVoiceName: String,
    onDismiss: () -> Unit,
    onGenerate: (text: String, voiceName: String, style: TtsSpeakingStyle) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var selectedVoice by remember(defaultVoiceName) { mutableStateOf(defaultVoiceName) }
    var selectedStyle by remember { mutableStateOf(TtsSpeakingStyle.NATURAL) }
    var showEmptyError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tts_dialog_title)) },
        text = {
            GenerateDialogBody(
                text = text,
                showEmptyError = showEmptyError,
                selectedVoice = selectedVoice,
                selectedStyle = selectedStyle,
                onTextChange = {
                    text = it
                    if (showEmptyError && it.isNotBlank()) showEmptyError = false
                },
                onVoiceSelected = { selectedVoice = it },
                onStyleSelected = { selectedStyle = it }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank()) showEmptyError = true else onGenerate(text, selectedVoice, selectedStyle)
            }) { Text(stringResource(R.string.tts_action_generate)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun GenerateDialogBody(
    text: String,
    showEmptyError: Boolean,
    selectedVoice: String,
    selectedStyle: TtsSpeakingStyle,
    onTextChange: (String) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onStyleSelected: (TtsSpeakingStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text(stringResource(R.string.tts_text_hint)) },
            placeholder = { Text(stringResource(R.string.tts_sample_prompt)) },
            minLines = 3,
            maxLines = 5,
            isError = showEmptyError,
            supportingText = if (showEmptyError) {
                { Text(stringResource(R.string.tts_error_empty)) }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(R.string.tts_voice_label), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items = GeminiTtsVoice.entries, key = { it.name }) { voice ->
                FilterChip(
                    selected = selectedVoice.equals(voice.voiceName, ignoreCase = true),
                    onClick = { onVoiceSelected(voice.voiceName) },
                    label = { Text(voice.voiceName) }
                )
            }
        }
        Text(stringResource(R.string.tts_style_label), style = MaterialTheme.typography.labelLarge)
        StyleChipRow(selectedStyle = selectedStyle, onStyleSelected = onStyleSelected)
    }
}

@Composable
private fun StyleChipRow(
    selectedStyle: TtsSpeakingStyle,
    onStyleSelected: (TtsSpeakingStyle) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item(key = "natural") {
            FilterChip(
                selected = selectedStyle == TtsSpeakingStyle.NATURAL,
                onClick = { onStyleSelected(TtsSpeakingStyle.NATURAL) },
                label = { Text(stringResource(R.string.tts_style_natural)) }
            )
        }
        item(key = "slow") {
            FilterChip(
                selected = selectedStyle == TtsSpeakingStyle.SLOW_CLEAR,
                onClick = { onStyleSelected(TtsSpeakingStyle.SLOW_CLEAR) },
                label = { Text(stringResource(R.string.tts_style_slow)) }
            )
        }
        item(key = "expressive") {
            FilterChip(
                selected = selectedStyle == TtsSpeakingStyle.EXPRESSIVE,
                onClick = { onStyleSelected(TtsSpeakingStyle.EXPRESSIVE) },
                label = { Text(stringResource(R.string.tts_style_expressive)) }
            )
        }
    }
}
