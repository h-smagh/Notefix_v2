package com.notefix.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NoteFixExtraColors(
    val headerSurface: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val mathBlockBg: Color,
    val codeBg: Color,
    val borderSubtle: Color,
    val segmentActive: Color,
    val textBody: Color,
    val textMuted: Color,
    val danger: Color,
    val dangerContainer: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val success: Color,
    val successContainer: Color,
)

private val LightExtraColors = NoteFixExtraColors(
    headerSurface = LightSurfaceHeader,
    bgTop = LightBg,
    bgBottom = LightBgGradientBottom,
    mathBlockBg = LightMathBlockBg,
    codeBg = LightMathBlockBg,
    borderSubtle = LightBorderSubtle,
    segmentActive = LightSurface,
    textBody = LightTextBody,
    textMuted = LightTextMuted,
    danger = LightDanger,
    dangerContainer = LightDangerContainer,
    accent = LightAccent,
    accentContainer = LightAccentContainer,
    onAccentContainer = LightOnAccentContainer,
    success = LightSuccess,
    successContainer = LightSuccessContainer,
)

private val DarkExtraColors = NoteFixExtraColors(
    headerSurface = DarkSurfaceHeader,
    bgTop = DarkBgGradientTop,
    bgBottom = DarkBg,
    mathBlockBg = DarkSurfaceElevated,
    codeBg = DarkSurfaceElevated,
    borderSubtle = DarkBorderSubtle,
    segmentActive = DarkSegmentActive,
    textBody = DarkTextBody,
    textMuted = DarkTextMuted,
    danger = DarkDanger,
    dangerContainer = DarkDangerContainer,
    accent = DarkAccent,
    accentContainer = DarkAccentContainer,
    onAccentContainer = DarkOnAccentContainer,
    success = DarkSuccess,
    successContainer = DarkSuccessContainer,
)

val LocalNoteFixColors = staticCompositionLocalOf { LightExtraColors }

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color(0xFFFAF9F7),
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightOnAccentContainer,
    secondary = Slate600,
    onSecondary = Color(0xFFFAF9F7),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceMuted,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
    error = LightDanger,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkAccentOn,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkBg,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceMuted,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = DarkDanger,
)

private val NoteFixShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
)

@Composable
fun NoteFixTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalNoteFixColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoteFixTypography,
            shapes = NoteFixShapes,
            content = content,
        )
    }
}
