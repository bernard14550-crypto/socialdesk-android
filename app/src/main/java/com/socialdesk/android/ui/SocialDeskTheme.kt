package com.socialdesk.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SocialDeskColors = darkColorScheme(
    primary = Color(0xFF72E0BE),
    onPrimary = Color(0xFF06251D),
    secondary = Color(0xFFFFC36B),
    onSecondary = Color(0xFF30200A),
    background = Color(0xFF0B1013),
    onBackground = Color(0xFFE8F0ED),
    surface = Color(0xFF12181C),
    onSurface = Color(0xFFE8F0ED),
    surfaceVariant = Color(0xFF202A2F),
    onSurfaceVariant = Color(0xFFB3C1BC),
    outline = Color(0xFF34423F),
    error = Color(0xFFFF8A80)
)

@Composable
fun SocialDeskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SocialDeskColors,
        content = content
    )
}
