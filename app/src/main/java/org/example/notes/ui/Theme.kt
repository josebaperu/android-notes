package org.example.notes.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class NotesPalette(
    val bg: Color,
    val sidebar: Color,
    val selected: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val yellow: Color,
    val yellowRow: Color,
    val search: Color,
    val onYellow: Color,
    val dark: Boolean
)

private val LightPalette = NotesPalette(
    bg = Color.White,
    sidebar = Color(0xFFF2F2F7),
    selected = Color(0xFFDCDCE1),
    line = Color(0xFFE5E5EA),
    text = Color(0xFF1D1D1F),
    muted = Color(0xFF86868B),
    yellow = Color(0xFFFFCC00),
    yellowRow = Color(0xFFFFE56B),
    search = Color(0xFFE8E8ED),
    onYellow = Color(0xFF5C5C5C),
    dark = false
)

private val DarkPalette = NotesPalette(
    bg = Color(0xFF1C1C1E),
    sidebar = Color(0xFF2C2C2E),
    selected = Color(0xFF3A3A3C),
    line = Color(0xFF3A3A3C),
    text = Color(0xFFF5F5F7),
    muted = Color(0xFF98989D),
    yellow = Color(0xFFFFD60A),
    yellowRow = Color(0xFF6B5A12),
    search = Color(0xFF3A3A3C),
    onYellow = Color(0xFFE6E0C0),
    dark = true
)

val LocalNotesPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun NotesTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            background = palette.bg,
            surface = palette.bg,
            primary = palette.yellow,
            onPrimary = Color(0xFF1D1D1F),
            onBackground = palette.text,
            onSurface = palette.text
        )
    } else {
        lightColorScheme(
            background = palette.bg,
            surface = palette.bg,
            primary = palette.yellow,
            onPrimary = Color(0xFF1D1D1F),
            onBackground = palette.text,
            onSurface = palette.text
        )
    }
    val type = Typography(
        headlineLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            letterSpacing = (-0.6).sp,
            color = palette.text
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = palette.text
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 15.sp,
            color = palette.text
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
            color = palette.muted
        )
    )
    CompositionLocalProvider(LocalNotesPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
