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
fun MedicalKitIcon(
    modifier: Modifier = Modifier,
    kitColor: Color = Color(0xFF00D1A0),
    bgColor: Color = Color(0xFF070C16)
) {
    Canvas(modifier = modifier.size(64.dp)) {
        val width = size.width
        val height = size.height
        
        val handleWidth = width * 0.35f
        val handleHeight = height * 0.12f
        val handleLeft = (width - handleWidth) / 2f
        val handleTop = height * 0.05f
        
        val handlePath = Path().apply {
            moveTo(handleLeft, handleTop + handleHeight)
            lineTo(handleLeft, handleTop)
            lineTo(handleLeft + handleWidth, handleTop)
            lineTo(handleLeft + handleWidth, handleTop + handleHeight)
        }
        
        drawPath(
            path = handlePath,
            color = kitColor,
            style = Stroke(width = 4.dp.toPx())
        )
        
        val bodyTop = height * 0.22f
        val bodyHeight = height * 0.73f
        val bodyWidth = width * 0.85f
        val bodyLeft = (width - bodyWidth) / 2f
        
        drawRoundRect(
            color = kitColor,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = Fill
        )
        
        val centerY = bodyTop + bodyHeight / 2f
        val centerX = width / 2f
        
        val plusSize = bodyWidth * 0.3f
        val plusThickness = plusSize * 0.3f
        
        drawRoundRect(
            color = bgColor,
            topLeft = Offset(centerX - plusSize / 2f, centerY - plusThickness / 2f),
            size = Size(plusSize, plusThickness),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Fill
        )
        
        drawRoundRect(
            color = bgColor,
            topLeft = Offset(centerX - plusThickness / 2f, centerY - plusSize / 2f),
            size = Size(plusThickness, plusSize),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Fill
        )
    }
}
