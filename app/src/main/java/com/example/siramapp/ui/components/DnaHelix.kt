package com.example.siramapp.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sin

@Composable
fun DnaHelix(
    modifier: Modifier = Modifier,
    circleColor: Color = Color(0xFF0F1D33),
    tealColor: Color = Color(0xFF00D1A0)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "dna_anim")
    val phaseShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = modifier
            .size(160.dp)
            .clip(CircleShape)
            .background(circleColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            val width = size.width
            val height = size.height
            val numPairs = 10
            val verticalSpacing = height / (numPairs + 1)
            val amplitude = width * 0.25f
            val frequency = 0.8f

            for (i in 0 until numPairs) {
                val y = verticalSpacing * (i + 1)
                val relativeY = (y / height) * 2 * Math.PI
                val sinValue = sin(relativeY * frequency + phaseShift).toFloat()
                
                val x1 = (width / 2) + amplitude * sinValue
                val x2 = (width / 2) - amplitude * sinValue

                val alpha1 = 0.4f + 0.6f * ((sinValue + 1f) / 2f)
                val alpha2 = 0.4f + 0.6f * ((1f - sinValue) / 2f)
                
                val radius1 = 6.dp.toPx() * (0.6f + 0.4f * ((sinValue + 1f) / 2f))
                val radius2 = 6.dp.toPx() * (0.6f + 0.4f * ((1f - sinValue) / 2f))

                drawLine(
                    color = tealColor.copy(alpha = 0.15f),
                    start = Offset(x1, y),
                    end = Offset(x2, y),
                    strokeWidth = 2.dp.toPx()
                )

                if (sinValue < 0) {
                    drawCircle(
                        color = tealColor.copy(alpha = alpha1),
                        radius = radius1,
                        center = Offset(x1, y)
                    )
                    drawCircle(
                        color = tealColor.copy(alpha = alpha2),
                        radius = radius2,
                        center = Offset(x2, y)
                    )
                } else {
                    drawCircle(
                        color = tealColor.copy(alpha = alpha2),
                        radius = radius2,
                        center = Offset(x2, y)
                    )
                    drawCircle(
                        color = tealColor.copy(alpha = alpha1),
                        radius = radius1,
                        center = Offset(x1, y)
                    )
                }
            }
        }
    }
}
