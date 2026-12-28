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

// Palette Uchiha douce : tons assourdis, contraste lisible et accents moins agressifs.
val NarutoOrange = Color(0xFFD06B72)
val NarutoOrangeDeep = Color(0xFF713640)
val ChakraBlue = Color(0xFF91AFC3)
val ChakraBlueDeep = Color(0xFF4D6C81)
val ChakraYellow = Color(0xFFD6B97F)
val AkatsukiRed = Color(0xFFCF6873)
val AkatsukiRedDeep = Color(0xFF713640)
val NightSky = Color(0xFF0D0C12)
val NightSurface = Color(0xFF191820)
val NightSurfaceVariant = Color(0xFF24222B)
val TextPrimary = Color(0xFFF0EDF0)
val TextSecondary = Color(0xFFB8B1BA)
val ChakraGreen = Color(0xFF70C7A1)
val CardOutline = Color(0xFF39343F)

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
    outline = CardOutline
)

val ChakraGradient = Brush.linearGradient(listOf(ChakraBlue, NarutoOrange))
val AkatsukiGradient = Brush.linearGradient(listOf(AkatsukiRed, AkatsukiRedDeep))
val KonohaGradient = Brush.linearGradient(listOf(NarutoOrange, ChakraYellow))
val NightGradient = Brush.verticalGradient(listOf(NightSky, Color(0xFF191720)))

val NinjaShape: Shape = RoundedCornerShape(20.dp)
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
            .background(Color(0xFF302C36))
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
