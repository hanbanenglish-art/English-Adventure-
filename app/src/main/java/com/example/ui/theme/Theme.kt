package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CompassTeal,
    onPrimary = Color.White,
    primaryContainer = CompassTealContainer,
    onPrimaryContainer = OnCompassTealContainer,
    secondary = SunlitAmber,
    onSecondary = Color.White,
    secondaryContainer = SunlitAmberContainer,
    onSecondaryContainer = OnSunlitAmberContainer,
    tertiary = BotanicalSage,
    onTertiary = Color.White,
    tertiaryContainer = BotanicalSageContainer,
    onTertiaryContainer = OnBotanicalSageContainer,
    error = Terracotta,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = OnTerracottaContainer,
    background = IvoryBackground,
    onBackground = InkText,
    surface = CrispCardSurface,
    onSurface = InkText,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = MutedInk,
    outline = SoftOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousTeal,
    onPrimary = CompassTealDark,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = CompassTealContainer,
    secondary = DarkAmber,
    onSecondary = OnSunlitAmberContainer,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = SunlitAmberContainer,
    tertiary = DarkSage,
    onTertiary = OnBotanicalSageContainer,
    tertiaryContainer = DarkSageContainer,
    onTertiaryContainer = BotanicalSageContainer,
    error = DarkTerracotta,
    onError = OnTerracottaContainer,
    errorContainer = DarkTerracottaContainer,
    onErrorContainer = TerracottaContainer,
    background = MidnightBackground,
    onBackground = WarmSandText,
    surface = MidnightCard,
    onSurface = WarmSandText,
    surfaceVariant = MidnightSurface,
    onSurfaceVariant = DarkMutedInk,
    outline = DarkOutline
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun EnglishAdventureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
