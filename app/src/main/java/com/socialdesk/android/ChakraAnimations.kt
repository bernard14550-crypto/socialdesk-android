package com.socialdesk.android

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

@Composable
fun PulsingChakra(modifier: Modifier = Modifier, color: Color = ChakraBlue, size: Int = 60) {
    val tr = rememberInfiniteTransition(label = "chakra_pulse")
    val scale by tr.animateFloat(
        initialValue = 0.97f, targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )
    val alpha by tr.animateFloat(
        initialValue = 0.28f, targetValue = 0.58f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "alpha"
    )
    Canvas(modifier = modifier.size(size.dp)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f * scale
        drawCircle(color = color.copy(alpha = alpha * 0.3f), radius = r, center = center)
        drawCircle(color = color.copy(alpha = alpha), radius = r * 0.75f, center = center, style = Stroke(width = 3.dp.toPx()))
        drawCircle(color = color, radius = r * 0.35f, center = center)
    }
}

@Composable
fun SpinningSharingan(modifier: Modifier = Modifier, size: Int = 32) {
    val tr = rememberInfiniteTransition(label = "sharingan")
    val rot by tr.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "rotation"
    )
    Canvas(modifier = modifier.size(size.dp)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f
        rotate(rot, pivot = center) {
            drawCircle(AkatsukiRed, radius = r * 0.92f, center = center)
            drawCircle(Color.Black, radius = r * 0.85f, center = center)
            drawCircle(AkatsukiRed, radius = r * 0.35f, center = center)
            for (i in 0..2) {
                val angle = Math.toRadians(i * 120.0)
                val cx = center.x + r * 0.55f * Math.cos(angle).toFloat()
                val cy = center.y + r * 0.55f * Math.sin(angle).toFloat()
                drawCircle(AkatsukiRed, radius = r * 0.18f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
fun AnimatedGradientBackground(content: @Composable () -> Unit) {
    val tr = rememberInfiniteTransition(label = "bg_shift")
    val shift by tr.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(60000, easing = LinearEasing), RepeatMode.Restart),
        label = "shift"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.linearGradient(
                colors = listOf(NightSky, Color(0xFF17151D), Color(0xFF11121A), NightSky),
                start = Offset(shift, shift),
                end = Offset(shift + 220f, shift + 220f)
            )
        )
    ) { content() }
}
