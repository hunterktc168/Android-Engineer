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
data class GateStatusColors(
    val pass: Color,
    val passContainer: Color,
    val review: Color,
    val reviewContainer: Color,
    val blocked: Color,
    val blockedContainer: Color
)

val LocalGateStatusColors = staticCompositionLocalOf {
    GateStatusColors(
        pass = EmeraldPassLight,
        passContainer = EmeraldContainerLight,
        review = AmberReviewLight,
        reviewContainer = AmberContainerLight,
        blocked = CrimsonBlockedLight,
        blockedContainer = CrimsonContainerLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CobaltPrimaryContainerLight,
    onPrimaryContainer = OnCobaltContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = LightOnBackground,
    tertiary = EmeraldPassLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CrimsonBlockedLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = CobaltPrimaryContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = DarkOnBackground,
    tertiary = EmeraldPassDark,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = CrimsonBlockedDark,
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFEE2E2)
)

private val GateLineShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GateLineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) {
        GateStatusColors(
            pass = EmeraldPassDark,
            passContainer = EmeraldContainerDark,
            review = AmberReviewDark,
            reviewContainer = AmberContainerDark,
            blocked = CrimsonBlockedDark,
            blockedContainer = CrimsonContainerDark
        )
    } else {
        GateStatusColors(
            pass = EmeraldPassLight,
            passContainer = EmeraldContainerLight,
            review = AmberReviewLight,
            reviewContainer = AmberContainerLight,
            blocked = CrimsonBlockedLight,
            blockedContainer = CrimsonContainerLight
        )
    }

    CompositionLocalProvider(LocalGateStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = GateLineShapes,
            content = content
        )
    }
}
