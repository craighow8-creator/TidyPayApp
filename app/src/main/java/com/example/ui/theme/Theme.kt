package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TidyPayLightColorScheme = lightColorScheme(
    primary = TidyCobalt,
    onPrimary = Color.White,
    primaryContainer = LightTidyColors.blueLight,
    onPrimaryContainer = LightTidyColors.navyDeepText,
    secondary = TidyEmerald,
    onSecondary = Color.White,
    secondaryContainer = LightTidyColors.emeraldContainer,
    onSecondaryContainer = LightTidyColors.emeraldOnContainer,
    tertiary = LightTidyColors.goldText,
    onTertiary = Color.White,
    tertiaryContainer = LightTidyColors.statusAmberContainer,
    onTertiaryContainer = LightTidyColors.statusAmberText,
    background = LightTidyColors.canvas,
    onBackground = LightTidyColors.textPrimary,
    surface = LightTidyColors.cardSurface,
    onSurface = LightTidyColors.textPrimary,
    surfaceVariant = LightTidyColors.surfaceSubtle,
    onSurfaceVariant = LightTidyColors.textSecondary,
    outline = LightTidyColors.outlineSubtle,
    outlineVariant = LightTidyColors.hairlineDivider,
    error = LightTidyColors.statusCoralText,
    onError = Color.White,
    errorContainer = LightTidyColors.statusCoralContainer,
    onErrorContainer = LightTidyColors.statusCoralText
)

private val TidyPayDarkColorScheme = darkColorScheme(
    primary = TidyCobaltDark,
    onPrimary = Color(0xFF17143A),
    primaryContainer = DarkTidyColors.blueLight,
    onPrimaryContainer = DarkTidyColors.textPrimary,
    secondary = TidyEmeraldBright,
    onSecondary = Color(0xFF062917),
    secondaryContainer = DarkTidyColors.emeraldContainer,
    onSecondaryContainer = DarkTidyColors.emeraldOnContainer,
    tertiary = DarkTidyColors.statusAmberText,
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = DarkTidyColors.statusAmberContainer,
    onTertiaryContainer = DarkTidyColors.statusAmberText,
    background = DarkTidyColors.canvas,
    onBackground = DarkTidyColors.textPrimary,
    surface = DarkTidyColors.cardSurface,
    onSurface = DarkTidyColors.textPrimary,
    surfaceVariant = DarkTidyColors.surfaceSubtle,
    onSurfaceVariant = DarkTidyColors.textSecondary,
    outline = DarkTidyColors.outlineSubtle,
    outlineVariant = DarkTidyColors.hairlineDivider,
    error = DarkTidyColors.statusCoralText,
    onError = Color(0xFF4A0C08),
    errorContainer = DarkTidyColors.statusCoralContainer,
    onErrorContainer = DarkTidyColors.statusCoralText
)

val TidyPayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TidyPayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TidyPayDarkColorScheme else TidyPayLightColorScheme
    val adaptiveColors = if (darkTheme) DarkTidyColors else LightTidyColors

    CompositionLocalProvider(LocalTidyColors provides adaptiveColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TidyPayTypography,
            shapes = TidyPayShapes,
            content = content
        )
    }
}
