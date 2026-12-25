package com.toukirstudio.accentcoach.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.IssueType

@Composable
fun MiniWaveform(
    peaks: List<Float>,
    modifier: Modifier = Modifier,
    progress: Float = 0f,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.outline
) {
    Canvas(modifier = modifier) {
        if (peaks.isEmpty()) return@Canvas
        val barCount = peaks.size
        val step = size.width / barCount
        val barWidth = (step * 0.58f).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val maxHalf = (size.height * 0.45f).coerceAtLeast(2f)

        peaks.forEachIndexed { idx, peak ->
            val x = idx * step + (step - barWidth) / 2f
            val h = (peak.coerceIn(0.08f, 1f) * maxHalf * 2f)
            val top = centerY - h / 2f
            val barFrac = (idx + 0.5f) / barCount
            val color = if (progress > 0f && barFrac <= progress) activeColor else inactiveColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ScoreBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        modifier = modifier
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun issueLabel(issueType: IssueType): String = when (issueType) {
    IssueType.FLAT_PITCH -> stringResource(R.string.issue_flat_pitch)
    IssueType.WRONG_CONTOUR -> stringResource(R.string.issue_wrong_contour)
    IssueType.EVEN_TIMING -> stringResource(R.string.issue_even_timing)
    IssueType.SOUND_DRIFT -> stringResource(R.string.issue_sound_drift)
}
