package com.example.siramapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun FingerprintIcon(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF00D1A0)
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val width = size.width
        val height = size.height
        val cx = width / 2f
        val cy = height / 2f
        val strokeWidth = 2.dp.toPx()

        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - 4.dp.toPx(), cy - 4.dp.toPx()),
            size = Size(8.dp.toPx(), 8.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )
        drawArc(
            color = color,
            startAngle = 160f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(cx - 8.dp.toPx(), cy - 8.dp.toPx()),
            size = Size(16.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )
        drawArc(
            color = color,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(cx - 12.dp.toPx(), cy - 12.dp.toPx()),
            size = Size(24.dp.toPx(), 24.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )
        drawArc(
            color = color,
            startAngle = 170f,
            sweepAngle = 200f,
            useCenter = false,
            topLeft = Offset(cx - 16.dp.toPx(), cy - 16.dp.toPx()),
            size = Size(32.dp.toPx(), 32.dp.toPx()),
            style = Stroke(width = strokeWidth)
        )

        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(cx, cy + 12.dp.toPx()),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = color,
            start = Offset(cx - 4.dp.toPx(), cy + 2.dp.toPx()),
            end = Offset(cx - 4.dp.toPx(), cy + 10.dp.toPx()),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = color,
            start = Offset(cx + 4.dp.toPx(), cy + 2.dp.toPx()),
            end = Offset(cx + 4.dp.toPx(), cy + 10.dp.toPx()),
            strokeWidth = strokeWidth
        )
    }
}
