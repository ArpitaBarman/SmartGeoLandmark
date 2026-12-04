package edu.bracu.cse489.smartlandmarks.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NightScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC),
    onPrimary = Color(0xFF082F49),
    secondary = Color(0xFFA7F3D0),
    background = Color(0xFF07111F),
    surface = Color(0xFF0D1B2A),
    surfaceVariant = Color(0xFF17263A),
    onBackground = Color(0xFFE5EEF8),
    onSurface = Color(0xFFE5EEF8),
)

private val DayScheme = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color.White,
    secondary = Color(0xFF047857),
    background = Color(0xFFF5F8FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE7EEF6),
    onBackground = Color(0xFF102235),
    onSurface = Color(0xFF102235),
)

@Composable
fun SmartLandmarksTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NightScheme else DayScheme,
        content = content,
    )
}
