package com.logitnotes.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// Same palette as LogitNotes for Android
val FolderAmber = Color(0xFFF59E0B)
val EmeraldSecurity = Color(0xFF059669)
private val Ink = Color(0xFF1E1E1E)
private val Paper = Color(0xFFF7F5F0)
private val Night = Color(0xFF161514)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF92400E),
    secondary = EmeraldSecurity,
    onSecondary = Color.White,
    tertiary = Color(0xFF0369A1),
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF2EFE8),
    onSurfaceVariant = Color(0xFF6B665F),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFFD4CDC0),
    outlineVariant = Color(0xFFE5E0D8),
    error = Color(0xFFDC2626)
)

private val Dark = darkColorScheme(
    primary = Paper,
    onPrimary = Night,
    primaryContainer = Color(0xFF3A2F1A),
    onPrimaryContainer = FolderAmber,
    secondary = Color(0xFF34D399),
    onSecondary = Night,
    tertiary = Color(0xFF38BDF8),
    background = Night,
    onBackground = Paper,
    surface = Color(0xFF22201E),
    onSurface = Paper,
    surfaceVariant = Color(0xFF2A2825),
    onSurfaceVariant = Color(0xFFA39E96),
    surfaceContainer = Color(0xFF2A2825),
    surfaceContainerHigh = Color(0xFF2A2825),
    outline = Color(0xFF4A453E),
    outlineVariant = Color(0xFF33302C),
    error = Color(0xFFF87171)
)

private val Type = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    )
}

@Composable
fun LogitTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
