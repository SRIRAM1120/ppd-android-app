package com.example.siramapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun HomeIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.45f)
            lineTo(w * 0.5f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.45f)
            lineTo(w * 0.85f, h * 0.85f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx()))
        drawRect(
            color = color,
            topLeft = Offset(w * 0.4f, h * 0.55f),
            size = Size(w * 0.2f, h * 0.3f),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
fun CloudIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.3f, h * 0.75f)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.1f, h * 0.45f, w * 0.4f, h * 0.75f),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.25f, h * 0.25f, w * 0.65f, h * 0.65f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.55f, h * 0.4f, w * 0.85f, h * 0.75f),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun DocumentScanIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(32.dp)) {
        val w = size.width
        val h = size.height
        
        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.75f)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.05f, h * 0.45f, w * 0.35f, h * 0.75f),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.2f, h * 0.2f, w * 0.65f, h * 0.6f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.55f, h * 0.4f, w * 0.90f, h * 0.75f),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx()))

        val arrowHeadY = h * 0.42f
        val arrowTailY = h * 0.75f
        val arrowX = w * 0.46f
        
        drawLine(
            color = color,
            start = Offset(arrowX, arrowHeadY),
            end = Offset(arrowX, arrowTailY),
            strokeWidth = 2.5.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(arrowX, arrowHeadY),
            end = Offset(arrowX - w * 0.1f, arrowHeadY + h * 0.1f),
            strokeWidth = 2.5.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(arrowX, arrowHeadY),
            end = Offset(arrowX + w * 0.1f, arrowHeadY + h * 0.1f),
            strokeWidth = 2.5.dp.toPx()
        )
    }
}

@Composable
fun BarChartIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val bw = w * 0.16f
        val gap = w * 0.08f
        val startX = w * 0.15f
        
        drawRoundRect(
            color = color,
            topLeft = Offset(startX, h * 0.5f),
            size = Size(bw, h * 0.35f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(startX + bw + gap, h * 0.3f),
            size = Size(bw, h * 0.55f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(startX + (bw + gap) * 2, h * 0.4f),
            size = Size(bw, h * 0.45f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
fun BarChartStatsIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val bw = w * 0.16f
        val gap = w * 0.08f
        val startX = w * 0.15f
        
        drawRoundRect(
            color = color,
            topLeft = Offset(startX, h * 0.3f),
            size = Size(bw, h * 0.55f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(startX + bw + gap, h * 0.45f),
            size = Size(bw, h * 0.4f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(startX + (bw + gap) * 2, h * 0.2f),
            size = Size(bw, h * 0.65f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
fun ProfileIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.35f
        val r = w * 0.2f
        
        drawCircle(
            color = color,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        
        val shoulderPath = Path().apply {
            moveTo(w * 0.15f, h * 0.85f)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.15f, h * 0.55f, w * 0.85f, h * 0.95f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
        }
        drawPath(path = shoulderPath, color = color, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun BellIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        
        val bellPath = Path().apply {
            moveTo(w * 0.2f, h * 0.7f)
            lineTo(w * 0.2f, h * 0.45f)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(w * 0.2f, h * 0.2f, w * 0.8f, h * 0.6f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(w * 0.8f, h * 0.7f)
            close()
        }
        drawPath(path = bellPath, color = color, style = Stroke(width = 2.dp.toPx()))
        
        drawLine(
            color = color,
            start = Offset(w * 0.15f, h * 0.7f),
            end = Offset(w * 0.85f, h * 0.7f),
            strokeWidth = 2.dp.toPx()
        )
        
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.1f, h * 0.7f),
            size = Size(w * 0.2f, h * 0.15f),
            style = Fill
        )
    }
}

@Composable
fun GoogleIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.4f
        
        drawArc(
            color = color,
            startAngle = 30f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = 2.dp.toPx())
        )
        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(cx + r * 0.9f, cy),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
fun AppleIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.35f
        
        drawCircle(
            color = color,
            radius = r * 0.85f,
            center = Offset(cx - r * 0.3f, cy + r * 0.1f),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = color,
            radius = r * 0.85f,
            center = Offset(cx + r * 0.3f, cy + r * 0.1f),
            style = Stroke(width = 2.dp.toPx())
        )
        val path = Path().apply {
            moveTo(cx, cy - r * 0.8f)
            quadraticTo(cx + r * 0.3f, cy - r * 1.2f, cx + r * 0.5f, cy - r * 1.3f)
            quadraticTo(cx + r * 0.2f, cy - r * 0.9f, cx, cy - r * 0.8f)
        }
        drawPath(path = path, color = color, style = Fill)
    }
}
