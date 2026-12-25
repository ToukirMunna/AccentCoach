package com.toukirstudio.accentcoach.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.toukirstudio.accentcoach.domain.model.MismatchSegment

internal fun DrawScope.drawGridAndMismatches(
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

internal fun DrawScope.drawNullableCurve(values: List<Float?>, color: Color, strokeDp: Float) {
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

internal fun DrawScope.drawEnergyCurve(values: List<Float>, color: Color, strokeDp: Float) {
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
