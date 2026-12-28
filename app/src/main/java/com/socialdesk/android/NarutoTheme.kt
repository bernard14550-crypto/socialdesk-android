package com.socialdesk.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NarutoOrange = Color(0xFFFF6B1A)
val NarutoOrangeDeep = Color(0xFFE55100)
val ChakraBlue = Color(0xFF00C2FF)
val ChakraBlueDeep = Color(0xFF0288D1)
val ChakraYellow = Color(0xFFFFD700)
val AkatsukiRed = Color(0xFFE63946)
val AkatsukiRedDeep = Color(0xFFB71C1C)
val NightSky = Color(0xFF0B0E14)
val NightSurface = Color(0xFF141A24)
val NightSurfaceVariant = Color(0xFF1E2633)
val TextPrimary = Color(0xFFF5F5F5)
val TextSecondary = Color(0xFFB0BEC5)
val ChakraGreen = Color(0xFF00E676)

val NarutoDarkScheme = darkColorScheme(
    primary = NarutoOrange,
    onPrimary = Color.White,
    primaryContainer = NarutoOrangeDeep,
    onPrimaryContainer = Color.White,
    secondary = ChakraBlue,
    onSecondary = Color.Black,
    secondaryContainer = ChakraBlueDeep,
    onSecondaryContainer = Color.White,
    tertiary = ChakraYellow,
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF8B6914),
    onTertiaryContainer = Color.White,
    background = NightSky,
    onBackground = TextPrimary,
    surface = NightSurface,
    onSurface = TextPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = AkatsukiRed,
    onError = Color.White,
    outline = Color(0xFF3A4556)
)

val ChakraGradient = Brush.linearGradient(listOf(ChakraBlue, NarutoOrange))
val AkatsukiGradient = Brush.linearGradient(listOf(AkatsukiRed, AkatsukiRedDeep))
val KonohaGradient = Brush.linearGradient(listOf(NarutoOrange, ChakraYellow))
val NightGradient = Brush.verticalGradient(listOf(NightSky, Color(0xFF1A1F2E)))

val NinjaShape: Shape = RoundedCornerShape(18.dp)
val ScrollShape: Shape = RoundedCornerShape(6.dp)

@Composable
fun KonohaBadge(modifier: Modifier = Modifier, size: Int = 40) {
    Box(
        modifier = modifier.size(size.dp).clip(CircleShape).background(KonohaGradient),
        contentAlignment = Alignment.Center
    ) {
        Text("🍥", fontSize = (size * 0.55).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AkatsukiCloud(modifier: Modifier = Modifier, size: Int = 28) {
    Canvas(modifier = modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        val red = AkatsukiRed
        drawCircle(red, radius = w * 0.28f, center = Offset(w * 0.30f, h * 0.55f))
        drawCircle(red, radius = w * 0.28f, center = Offset(w * 0.70f, h * 0.55f))
        drawCircle(red, radius = w * 0.26f, center = Offset(w * 0.50f, h * 0.42f))
        drawCircle(red, radius = w * 0.20f, center = Offset(w * 0.28f, h * 0.34f))
        drawCircle(red, radius = w * 0.20f, center = Offset(w * 0.72f, h * 0.34f))
    }
}

@Composable
fun ChakraBar(progress: Float, modifier: Modifier = Modifier, height: Int = 6) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF1F2630))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ChakraGradient)
        )
    }
}
