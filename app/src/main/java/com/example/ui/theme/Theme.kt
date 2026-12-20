package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class ConsejoStatusColors(
    val accepted: Color,
    val acceptedContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val rejected: Color,
    val rejectedContainer: Color,
    val goldAccent: Color,
    val heroOverlayDeep: Color
)

val LightStatusColors = ConsejoStatusColors(
    accepted = StatusAcceptedLight,
    acceptedContainer = StatusAcceptedBgLight,
    pending = StatusPendingLight,
    pendingContainer = StatusPendingBgLight,
    rejected = StatusRejectedLight,
    rejectedContainer = StatusRejectedBgLight,
    goldAccent = GoldAccent,
    heroOverlayDeep = BurgundyDeep
)

val DarkStatusColors = ConsejoStatusColors(
    accepted = StatusAcceptedDark,
    acceptedContainer = StatusAcceptedBgDark,
    pending = StatusPendingDark,
    pendingContainer = StatusPendingBgDark,
    rejected = StatusRejectedDark,
    rejectedContainer = StatusRejectedBgDark,
    goldAccent = DarkGoldSecondary,
    heroOverlayDeep = Color(0xFF1D070C)
)

val LocalConsejoStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = BurgundyPrimary,
    onPrimary = Color.White,
    primaryContainer = BurgundyContainer,
    onPrimaryContainer = OnBurgundyContainer,
    secondary = GoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = IndigoTertiary,
    onTertiary = Color.White,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = OnIndigoContainer,
    background = ParchmentBackground,
    onBackground = InkPrimary,
    surface = ParchmentSurface,
    onSurface = InkPrimary,
    surfaceVariant = ParchmentVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ParchmentSurface,
    surfaceContainerLow = ParchmentBackground,
    surfaceContainer = ParchmentVariant,
    surfaceContainerHigh = ParchmentHigh,
    surfaceContainerHighest = ParchmentHighest,
    outline = OutlineWarm,
    outlineVariant = OutlineSoft,
    error = StatusRejectedLight,
    onError = Color.White,
    errorContainer = StatusRejectedBgLight,
    onErrorContainer = Color(0xFF5A0A19)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkBurgundyPrimary,
    onPrimary = DarkOnBurgundy,
    primaryContainer = DarkBurgundyContainer,
    onPrimaryContainer = DarkOnBurgundyContainer,
    secondary = DarkGoldSecondary,
    onSecondary = DarkOnGold,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkOnGoldContainer,
    tertiary = DarkIndigoTertiary,
    onTertiary = Color(0xFF0E1B3A),
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = DarkOnIndigoContainer,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = Color(0xFF100B0D),
    surfaceContainerLow = DarkBackground,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = Color(0xFF3A2D31),
    error = StatusRejectedDark,
    onError = Color(0xFF5B0819),
    errorContainer = StatusRejectedBgDark,
    onErrorContainer = Color(0xFFFFD9E0)
)

val ConsejoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ConsejoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalConsejoStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ConsejoTypography,
            shapes = ConsejoShapes,
            content = content
        )
    }
}

object ConsejoThemeExtras {
    val statusColors: ConsejoStatusColors
        @Composable get() = LocalConsejoStatusColors.current
}
