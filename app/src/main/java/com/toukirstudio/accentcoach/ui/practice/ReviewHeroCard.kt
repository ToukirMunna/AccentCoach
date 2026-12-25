package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.ui.common.ScoreBadge

@Composable
fun ReviewHeroCard(
    comparison: ComparisonResult,
    previousDelta: Int?,
    modifier: Modifier = Modifier
) {
    val verdictRes = when {
        comparison.overallScore >= 82 -> R.string.review_verdict_great
        comparison.melodyScore <= comparison.rhythmScore && comparison.melodyScore <= comparison.soundScore ->
            R.string.review_verdict_melody
        comparison.rhythmScore <= comparison.soundScore -> R.string.review_verdict_rhythm
        else -> R.string.review_verdict_sound
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OverallScoreRing(score = comparison.overallScore)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.review_overall_title), style = MaterialTheme.typography.titleMedium)
                        previousDelta?.let { DeltaBadge(it) }
                    }
                    Text(
                        text = stringResource(verdictRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillarBar(stringResource(R.string.metric_melody), comparison.melodyScore, MaterialTheme.colorScheme.primary)
                PillarBar(stringResource(R.string.metric_rhythm), comparison.rhythmScore, MaterialTheme.colorScheme.secondary)
                PillarBar(stringResource(R.string.metric_sound), comparison.soundScore, MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun OverallScoreRing(score: Int) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(76.dp)) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            drawArc(activeColor, startAngle = -90f, sweepAngle = (score.coerceIn(0, 100) / 100f) * 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(
            text = stringResource(R.string.score_percent_format, score),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DeltaBadge(delta: Int) {
    val (text, bg, fg) = when {
        delta > 0 -> Triple(stringResource(R.string.review_delta_up, delta), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        delta < 0 -> Triple(stringResource(R.string.review_delta_down, delta), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        else -> Triple(stringResource(R.string.review_delta_same), MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ScoreBadge(text = text, containerColor = bg, contentColor = fg)
}

@Composable
private fun PillarBar(label: String, score: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.32f))
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.weight(0.52f).height(7.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(
            stringResource(R.string.score_percent_format, score),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.16f)
        )
    }
}
