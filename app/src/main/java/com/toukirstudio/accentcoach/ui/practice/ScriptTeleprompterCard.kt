package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.WordFeedback

@Composable
fun ScriptTeleprompterCard(
    transcript: String,
    highlightProgress: Float,
    isActiveSpeech: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
    wordFeedback: List<WordFeedback> = emptyList()
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActiveSpeech) 1.5.dp else 1.dp,
            color = if (isActiveSpeech) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Subject, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.script_card_title), style = MaterialTheme.typography.titleSmall)
                }
                IconButton(onClick = onEditClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.script_action_edit), modifier = Modifier.size(18.dp))
                }
            }
            when {
                !isActiveSpeech && wordFeedback.isNotEmpty() -> WordHeatmapSection(wordFeedback = wordFeedback)
                transcript.isBlank() -> Text(
                    text = stringResource(R.string.script_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> HighlightedScriptText(transcript = transcript, progress = highlightProgress, active = isActiveSpeech)
            }
        }
    }
}

@Composable
private fun HighlightedScriptText(transcript: String, progress: Float, active: Boolean) {
    val words = remember(transcript) { transcript.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val activeIdx = if (active && progress > 0f && words.isNotEmpty()) {
        (progress * words.size).toInt().coerceIn(0, words.lastIndex)
    } else {
        -1
    }
    val hiBg = MaterialTheme.colorScheme.primaryContainer
    val hiFg = MaterialTheme.colorScheme.onPrimaryContainer
    val pastFg = MaterialTheme.colorScheme.onSurface
    val futureFg = MaterialTheme.colorScheme.onSurfaceVariant

    val annotated = buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            val style = when {
                activeIdx < 0 -> SpanStyle(color = pastFg)
                idx < activeIdx -> SpanStyle(color = pastFg, fontWeight = FontWeight.Medium)
                idx == activeIdx -> SpanStyle(color = hiFg, background = hiBg, fontWeight = FontWeight.SemiBold)
                else -> SpanStyle(color = futureFg)
            }
            withStyle(style) { append(word) }
            if (idx < words.lastIndex) append(" ")
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
        color = pastFg
    )
}

@Composable
fun EditScriptDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.script_dialog_title)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text(stringResource(R.string.script_dialog_hint)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onSave(draft) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
