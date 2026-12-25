package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.AiCritique
import com.toukirstudio.accentcoach.ui.common.ScoreBadge
import com.toukirstudio.accentcoach.ui.common.weakAreaLabel

@Composable
fun AiCritiqueCard(
    critique: AiCritique?,
    isLoading: Boolean,
    errorText: String?,
    onAnalyzeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.critique_card_title), style = MaterialTheme.typography.titleSmall)
            }
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.critique_loading), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                critique?.let { CritiqueDetails(it) } ?: Text(
                    stringResource(R.string.critique_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                errorText?.let {
                    Text(stringResource(R.string.critique_error_format, it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = onAnalyzeClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(if (critique == null) R.string.critique_button_analyze else R.string.critique_button_reanalyze))
                }
            }
        }
    }
}

@Composable
private fun CritiqueDetails(critique: AiCritique) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CritiqueScoreHeader(critique)
        if (critique.wordsMatched) {
            CritiqueSubScoreBars(critique)
        }
        if (critique.heardTranscript.isNotBlank() && !critique.wordsMatched) {
            Text(
                text = stringResource(R.string.critique_heard_label, critique.heardTranscript),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!critique.wordsMatched && critique.detectedIssue.isNotBlank()) {
            Text(critique.detectedIssue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (critique.summary.isNotBlank()) {
            Text(critique.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        CritiqueWeakAreasRow(critique)
        CritiqueBulletSection(R.string.critique_fixes_title, critique.fixes)
        CritiqueBulletSection(R.string.critique_drills_title, critique.physicalDrills)
    }
}

@Composable
private fun CritiqueScoreHeader(critique: AiCritique) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScoreBadge(
            text = stringResource(if (critique.wordsMatched) R.string.critique_words_matched else R.string.critique_words_mismatch),
            containerColor = if (critique.wordsMatched) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (critique.wordsMatched) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
        )
        ScoreBadge(
            text = "${stringResource(R.string.critique_accent_label)} ${stringResource(R.string.score_percent_format, critique.accentScore)}",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
private fun CritiqueSubScoreBars(critique: AiCritique) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniPillar(stringResource(R.string.critique_sub_intonation), critique.intonationScore, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        MiniPillar(stringResource(R.string.critique_sub_rhythm), critique.rhythmScore, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        MiniPillar(stringResource(R.string.critique_sub_sound), critique.soundScore, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
    }
}

@Composable
private fun MiniPillar(label: String, score: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.score_percent_format, score), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CritiqueWeakAreasRow(critique: AiCritique) {
    if (critique.weakAreas.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.critique_weak_areas_title), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            critique.weakAreas.forEach { area ->
                ScoreBadge(
                    text = weakAreaLabel(area),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun CritiqueBulletSection(titleRes: Int, items: List<String>) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        items.forEach { item ->
            Text("• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun OffTargetWarningCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.review_off_target_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(stringResource(R.string.review_off_target_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}
