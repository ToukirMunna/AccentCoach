package com.toukirstudio.accentcoach.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.R
import com.toukirstudio.accentcoach.domain.model.ComparisonResult
import com.toukirstudio.accentcoach.domain.model.MismatchSegment

enum class ChartMode {
    PITCH,
    ENERGY
}

@Composable
fun ComparisonChartCard(
    comparison: ComparisonResult,
    onSegmentTapped: (MismatchSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(ChartMode.PITCH) }
    val titleRes = if (mode == ChartMode.PITCH) R.string.chart_title_pitch else R.string.chart_title_energy

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            ChartHeaderRow(titleRes = titleRes, mode = mode, onModeSelected = { mode = it })
            Spacer(modifier = Modifier.height(10.dp))
            ChartCanvas(
                comparison = comparison,
                mode = mode,
                onSegmentTapped = onSegmentTapped
            )
            Spacer(modifier = Modifier.height(10.dp))
            ChartLegendAndHint()
        }
    }
}

@Composable
private fun ChartHeaderRow(
    titleRes: Int,
    mode: ChartMode,
    onModeSelected: (ChartMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == ChartMode.PITCH,
                onClick = { onModeSelected(ChartMode.PITCH) },
                label = { Text(stringResource(R.string.chart_tab_pitch)) }
            )
            FilterChip(
                selected = mode == ChartMode.ENERGY,
                onClick = { onModeSelected(ChartMode.ENERGY) },
                label = { Text(stringResource(R.string.chart_tab_energy)) }
            )
        }
    }
}

@Composable
private fun ChartCanvas(
    comparison: ComparisonResult,
    mode: ChartMode,
    onSegmentTapped: (MismatchSegment) -> Unit
) {
    val refColor = MaterialTheme.colorScheme.primary
    val userColor = MaterialTheme.colorScheme.secondary
    val mismatchFill = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .pointerInput(comparison.mismatches) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val hit = comparison.mismatches.firstOrNull {
                        frac in it.refStartFrac..it.refEndFrac
                    }
                    if (hit != null) onSegmentTapped(hit)
                }
            }
    ) {
        drawGridAndMismatches(comparison.mismatches, gridColor, mismatchFill)
        if (mode == ChartMode.PITCH) {
            drawNullableCurve(comparison.refPitchCurve, refColor, strokeDp = 3f)
            drawNullableCurve(comparison.userPitchCurveAligned, userColor, strokeDp = 2.6f)
        } else {
            drawEnergyCurve(comparison.refEnergyCurve, refColor, strokeDp = 3f)
            drawEnergyCurve(comparison.userEnergyCurveAligned, userColor, strokeDp = 2.6f)
        }
    }
}

@Composable
private fun ChartLegendAndHint() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(color = MaterialTheme.colorScheme.primary, label = stringResource(R.string.chart_legend_ref))
            LegendDot(color = MaterialTheme.colorScheme.secondary, label = stringResource(R.string.chart_legend_user))
        }
        Text(
            text = stringResource(R.string.chart_tap_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun DrawScope.drawGridAndMismatches(
    mismatches: List<MismatchSegment>,
    gridColor: Color,
    mismatchFill: Color
) {
    val midY = size.height / 2f
    drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)
    drawLine(gridColor, Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), strokeWidth = 1f)
    drawLine(gridColor, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.75f), strokeWidth = 1f)

    mismatches.forEach { seg ->
        val left = (seg.refStartFrac * size.width).coerceIn(0f, size.width)
        val right = (seg.refEndFrac * size.width).coerceIn(left, size.width)
        drawRect(
            color = mismatchFill,
            topLeft = Offset(left, 0f),
            size = Size(right - left, size.height)
        )
    }
}

private fun DrawScope.drawNullableCurve(values: List<Float?>, color: Color, strokeDp: Float) {
    if (values.size < 2) return
    val padY = 16.dp.toPx()
    val usableH = (size.height - padY * 2f).coerceAtLeast(10f)
    val path = Path()
    var drawing = false
    val lastIdx = (values.size - 1).coerceAtLeast(1)

    values.forEachIndexed { idx, v ->
        if (v == null) {
            drawing = false
        } else {
            val x = (idx.toFloat() / lastIdx) * size.width
            val norm = ((v.coerceIn(-2.5f, 2.5f) + 2.5f) / 5f)
            val y = padY + (1f - norm) * usableH
            if (!drawing) {
                path.moveTo(x, y)
                drawing = true
            } else {
                path.lineTo(x, y)
            }
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawEnergyCurve(values: List<Float>, color: Color, strokeDp: Float) {
    if (values.size < 2) return
    val padY = 14.dp.toPx()
    val usableH = (size.height - padY * 2f).coerceAtLeast(10f)
    val path = Path()
    val lastIdx = (values.size - 1).coerceAtLeast(1)

    values.forEachIndexed { idx, v ->
        val x = (idx.toFloat() / lastIdx) * size.width
        val y = padY + (1f - v.coerceIn(0f, 1f)) * usableH
        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
