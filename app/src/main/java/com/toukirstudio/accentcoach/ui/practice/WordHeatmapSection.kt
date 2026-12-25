package com.toukirstudio.accentcoach.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.WordFeedback
import com.toukirstudio.accentcoach.domain.model.WordRating
import com.toukirstudio.accentcoach.ui.common.ScoreBadge
import com.toukirstudio.accentcoach.ui.common.weakAreaLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordHeatmapSection(
    wordFeedback: List<WordFeedback>,
    modifier: Modifier = Modifier
) {
    val defaultIndex = remember(wordFeedback) {
        wordFeedback.indexOfFirst { it.rating == WordRating.WEAK }
            .takeIf { it >= 0 }
            ?: wordFeedback.indexOfFirst { it.rating == WordRating.CLOSE }
    }
    var selectedIdx by remember(wordFeedback) { mutableIntStateOf(defaultIndex) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.word_heatmap_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            wordFeedback.forEachIndexed { idx, wf ->
                WordHeatmapChip(
                    feedback = wf,
                    selected = idx == selectedIdx,
                    onClick = { selectedIdx = idx }
                )
            }
        }
        wordFeedback.getOrNull(selectedIdx)?.let { chosen ->
            WordDetailBanner(feedback = chosen)
        }
    }
}

@Composable
private fun WordHeatmapChip(
    feedback: WordFeedback,
    selected: Boolean,
    onClick: () -> Unit
) {
    val (bg, fg, borderColor) = when (feedback.rating) {
        WordRating.GOOD -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary
        )
        WordRating.CLOSE -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        WordRating.WEAK -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )
    }
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) borderColor else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = feedback.word,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected || feedback.rating == WordRating.WEAK) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun WordDetailBanner(feedback: WordFeedback) {
    val ratingText = stringResource(
        when (feedback.rating) {
            WordRating.GOOD -> R.string.word_rating_good
            WordRating.CLOSE -> R.string.word_rating_close
            WordRating.WEAK -> R.string.word_rating_weak
        }
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(feedback.word, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                ScoreBadge(
                    text = ratingText,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                feedback.weakArea?.let { area ->
                    ScoreBadge(
                        text = weakAreaLabel(area),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            if (feedback.heardAs.isNotBlank() && feedback.americanTarget.isNotBlank()) {
                Text(
                    text = stringResource(R.string.word_heard_target_format, feedback.heardAs, feedback.americanTarget),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else if (feedback.rating == WordRating.GOOD) {
                Text(
                    text = stringResource(R.string.word_good_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (feedback.mouthTip.isNotBlank()) {
                Text(
                    text = stringResource(R.string.word_mouth_tip_label, feedback.mouthTip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
