package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PrimaryTeal,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryPastelMint,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryBlue,
    onSecondary = OnSecondaryWhite,
    secondaryContainer = SecondaryPastelSky,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiarySage,
    onTertiary = OnPrimaryWhite,
    tertiaryContainer = TertiaryPastel,
    onTertiaryContainer = OnPrimaryContainerDark,
    background = BackgroundIce,
    onBackground = TextPrimarySlate,
    surface = SurfaceWhite,
    onSurface = TextPrimarySlate,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondarySlate,
    outline = BorderStrong,
    outlineVariant = BorderSubtle,
    error = UrgentRed,
    onError = OnPrimaryWhite,
    errorContainer = UrgentRedBg,
    onErrorContainer = UrgentRedText
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryTeal,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = SecondaryPastelSky,
    onSecondary = TextPrimarySlate,
    secondaryContainer = SecondaryBlue,
    onSecondaryContainer = OnSecondaryWhite,
    tertiary = TertiaryPastel,
    onTertiary = TextPrimarySlate,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorderSubtle,
    outlineVariant = DarkBorderSubtle,
    error = UrgentRedBg,
    onError = UrgentRedText,
    errorContainer = UrgentRedText,
    onErrorContainer = UrgentRedBg
)

val VozSeguraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun VozSeguraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VozSeguraTypography,
        shapes = VozSeguraShapes,
        content = content
    )
}
