package com.socialdesk.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MetricsGraph(
    samples: List<Float>,
    max: Float,
    label: String,
    valueText: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(text = valueText, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
            val w = size.width
            val h = size.height
            val pad = 4.dp.toPx()
            val chartH = h - pad * 2
            val chartW = w - pad * 2

            for (i in 0..3) {
                val y = pad + chartH * i / 3f
                drawLine(color = Color(0xFF2A3441), start = Offset(pad, y), end = Offset(w - pad, y), strokeWidth = 1.dp.toPx())
            }

            if (samples.size >= 2) {
                val step = chartW / (samples.size - 1).coerceAtLeast(1)
                val path = Path()
                val fillPath = Path()
                var lastX = pad
                var lastY = h - pad
                samples.forEachIndexed { i, v ->
                    val norm = (v.coerceIn(0f, max) / max)
                    val x = pad + step * i
                    val y = h - pad - chartH * norm
                    if (i == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, h - pad)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    lastX = x
                    lastY = y
                }
                fillPath.lineTo(lastX, h - pad)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.0f)))
                )
                drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx()))
                drawCircle(color = color, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
            }
        }
    }
}
