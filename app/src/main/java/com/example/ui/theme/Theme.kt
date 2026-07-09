package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Light Colors
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF00C853),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF003300),
    secondary = Color(0xFF2979FF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2E3FC),
    onSecondaryContainer = Color(0xFF001D4A),
    background = Color(0xFFF5F5F7),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1C1E),
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF48484A)
)

// Standard Dark Colors (Elegant Dark Theme - Slate & Cyan)
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF06B6D4), // Cyan 500
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF083344), // Cyan 950
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFF10B981), // Emerald 500
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF1E293B), // Slate 800
    onSecondaryContainer = Color(0xFFF1F5F9), // Slate 100
    background = Color(0xFF050505), // Deep black-slate background #050505
    surface = Color(0xFF0A0A0C), // Dark surface #0A0A0C
    onBackground = Color(0xFFF1F5F9), // Slate 100
    onSurface = Color(0xFFF1F5F9), // Slate 100
    surfaceVariant = Color(0xFF0F1115), // Slate 900 card style
    onSurfaceVariant = Color(0xFF94A3B8) // Slate 400
)

// AMOLED Black Colors
private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF06B6D4), // Cyan 500
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF082E3A),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFF10B981), // Emerald 500
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0F0F11),
    onSecondaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    surface = Color(0xFF070708),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF0C0D10),
    onSurfaceVariant = Color(0xFFCCCCCC)
)

// Premium Blue Theme Colors
private val BlueColorScheme = darkColorScheme(
    primary = Color(0xFF00D2FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF003540),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFF3F51B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1A237E),
    onSecondaryContainer = Color(0xFFC5CAE9),
    background = Color(0xFF0A0E1A),
    surface = Color(0xFF121A30),
    onBackground = Color(0xFFE3F2FD),
    onSurface = Color(0xFFE3F2FD),
    surfaceVariant = Color(0xFF1C2D54),
    onSurfaceVariant = Color(0xFF90CAF9)
)

@Composable
fun MyApplicationTheme(
    isDark: Boolean = true,
    isAmoled: Boolean = false,
    isBlue: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        isAmoled -> AmoledColorScheme
        isBlue -> BlueColorScheme
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
