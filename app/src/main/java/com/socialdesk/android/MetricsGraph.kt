package com.socialdesk.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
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
            Text(text = label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(text = valueText, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(12.dp))
        ) {
            val w = size.width
            val h = size.height
            val padX = 7.dp.toPx()
            val padY = 8.dp.toPx()
            val chartH = h - padY * 2
            val chartW = w - padX * 2
            val safeMax = max.coerceAtLeast(1f)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(color.copy(alpha = 0.10f), Color(0xFF111522).copy(alpha = 0.2f))
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
            )

            for (i in 0..4) {
                val y = padY + chartH * i / 4f
                drawLine(
                    color = Color.White.copy(alpha = if (i == 4) 0.16f else 0.07f),
                    start = Offset(padX, y),
                    end = Offset(w - padX, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val valid = samples.mapIndexedNotNull { index, value ->
                if (value < 0f || !value.isFinite()) null
                else {
                    val x = if (samples.size <= 1) w - padX else padX + chartW * index / (samples.size - 1).toFloat()
                    val y = h - padY - chartH * (value.coerceIn(0f, safeMax) / safeMax)
                    Offset(x, y)
                }
            }

            if (valid.size >= 2) {
                val line = Path().apply {
                    moveTo(valid.first().x, valid.first().y)
                    valid.drop(1).forEach { lineTo(it.x, it.y) }
                }
                val fill = Path().apply {
                    moveTo(valid.first().x, h - padY)
                    lineTo(valid.first().x, valid.first().y)
                    valid.drop(1).forEach { lineTo(it.x, it.y) }
                    lineTo(valid.last().x, h - padY)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.015f))
                    )
                )
                drawPath(path = line, color = color.copy(alpha = 0.22f), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
                drawPath(path = line, color = color, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(color = color.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = valid.last())
                drawCircle(color = color, radius = 3.4.dp.toPx(), center = valid.last())
            } else if (valid.size == 1) {
                drawCircle(color = color.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = valid.first())
                drawCircle(color = color, radius = 3.4.dp.toPx(), center = valid.first())
            }
        }
    }
}
