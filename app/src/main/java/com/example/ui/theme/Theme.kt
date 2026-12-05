package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = HondaCrimson,
    onPrimary = Color.White,
    primaryContainer = HondaCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFDADC),
    secondary = TelemetryCyan,
    onSecondary = Color(0xFF00242E),
    secondaryContainer = TelemetryCyanContainer,
    onSecondaryContainer = Color(0xFFB3EEFF),
    tertiary = DiagnosticAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = DiagnosticAmberContainer,
    onTertiaryContainer = Color(0xFFFFDFA6),
    background = CarbonBackground,
    onBackground = IceOnSurface,
    surface = SlateSurface,
    onSurface = IceOnSurface,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = MutedOnSurface,
    surfaceContainerHigh = GunmetalSurfaceHigh,
    outline = GunmetalOutline,
    error = HondaCrimson,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = HondaCrimsonDark,
    onPrimary = Color.White,
    primaryContainer = HondaCrimsonLightContainer,
    onPrimaryContainer = Color(0xFF410006),
    secondary = TelemetryCyanDark,
    onSecondary = Color.White,
    secondaryContainer = TelemetryCyanLightContainer,
    onSecondaryContainer = Color(0xFF001F29),
    tertiary = Color(0xFF9A6000),
    onTertiary = Color.White,
    tertiaryContainer = DiagnosticAmberLightContainer,
    onTertiaryContainer = Color(0xFF331D00),
    background = WorkshopBackground,
    onBackground = InkOnSurface,
    surface = WorkshopSurface,
    onSurface = InkOnSurface,
    surfaceVariant = WorkshopSurfaceVariant,
    onSurfaceVariant = SlateOnSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = WorkshopOutline,
    error = HondaCrimsonDark,
    onError = Color.White,
)

val PitLaneShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun HondaScanTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PitLaneShapes,
        content = content,
    )
}
