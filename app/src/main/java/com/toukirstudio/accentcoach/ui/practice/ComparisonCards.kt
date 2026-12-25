package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.Attempt
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.MismatchSegment
import com.toukirstudio.accentcoach.domain.model.RhythmSummary
import com.toukirstudio.accentcoach.ui.common.ScoreBadge
import com.toukirstudio.accentcoach.ui.common.issueLabel
import java.util.Locale

@Composable
fun ScoreSummaryRow(comparison: ComparisonResult, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricTile(stringResource(R.string.metric_melody), comparison.melodyScore, Modifier.weight(1f))
        MetricTile(stringResource(R.string.metric_rhythm), comparison.rhythmScore, Modifier.weight(1f))
        MetricTile(stringResource(R.string.metric_sound), comparison.soundScore, Modifier.weight(1f))
    }
}

@Composable
private fun MetricTile(label: String, score: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.score_percent_format, score),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RhythmContrastCard(rhythm: RhythmSummary, modifier: Modifier = Modifier) {
    val isEven = rhythm.refNpvi > 10f && rhythm.userNpvi < rhythm.refNpvi * 0.72f
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.rhythm_card_title), style = MaterialTheme.typography.titleSmall)
            RhythmMetricBar(
                label = stringResource(R.string.rhythm_npvi_label),
                userVal = rhythm.userNpvi,
                refVal = rhythm.refNpvi,
                maxScale = 120f,
                userText = String.format(Locale.US, "%.0f", rhythm.userNpvi),
                refText = String.format(Locale.US, "%.0f", rhythm.refNpvi)
            )
            RhythmMetricBar(
                label = stringResource(R.string.rhythm_contrast_label),
                userVal = rhythm.userStressContrast,
                refVal = rhythm.refStressContrast,
                maxScale = 1f,
                userText = String.format(Locale.US, "%.2f", rhythm.userStressContrast),
                refText = String.format(Locale.US, "%.2f", rhythm.refStressContrast)
            )
            Text(
                text = stringResource(R.string.rhythm_rate_label) + ": " +
                    stringResource(R.string.rhythm_rate_format, rhythm.speechRateRatio),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(if (isEven) R.string.rhythm_tip_even else R.string.rhythm_tip_good),
                style = MaterialTheme.typography.bodySmall,
                color = if (isEven) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun RhythmMetricBar(
    label: String,
    userVal: Float,
    refVal: Float,
    maxScale: Float,
    userText: String,
    refText: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(R.string.rhythm_pair_format, userText, refText),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { (userVal / maxScale).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = MaterialTheme.colorScheme.secondary
        )
        LinearProgressIndicator(
            progress = { (refVal / maxScale).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun MismatchListSection(
    mismatches: List<MismatchSegment>,
    onMismatchTap: (MismatchSegment) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.mismatches_title), style = MaterialTheme.typography.titleSmall)
        if (mismatches.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = stringResource(R.string.mismatches_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items = mismatches, key = { it.index }) { seg ->
                    MismatchChipCard(seg = seg, onClick = { onMismatchTap(seg) })
                }
            }
        }
    }
}

@Composable
private fun MismatchChipCard(seg: MismatchSegment, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(148.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ScoreBadge(
                text = issueLabel(seg.issueType),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = stringResource(R.string.mismatch_range_format, seg.refStartMs / 1000f, seg.refEndMs / 1000f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AttemptHistorySection(
    attempts: List<Attempt>,
    activeAttemptId: Long?,
    onSelectAttempt: (Attempt) -> Unit,
    onDeleteActive: () -> Unit
) {
    if (attempts.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = onDeleteActive) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete_take), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(items = attempts, key = { _, a -> a.id }) { idx, attempt ->
                val number = attempts.size - idx
                FilterChip(
                    selected = attempt.id == activeAttemptId,
                    onClick = { onSelectAttempt(attempt) },
                    label = {
                        Text(
                            stringResource(R.string.history_take_format, number) +
                                " · " + stringResource(R.string.score_percent_format, attempt.overallScore)
                        )
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
