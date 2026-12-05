package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RpBoyLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = SlateSecondary,
    onSecondary = PureWhite,
    secondaryContainer = RoseNeutralContainer,
    onSecondaryContainer = OnRoseNeutralContainer,
    tertiary = TealTertiary,
    onTertiary = PureWhite,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = Color(0xFF042F2E),
    background = WarmWhiteBg,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = SurfaceTinted,
    onSurfaceVariant = InkMuted,
    outline = SurfaceCardBorder,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF450A0A),
)

private val RpBoyDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF6B73),
    onPrimary = Color(0xFF5A000A),
    primaryContainer = Color(0xFF930014),
    onPrimaryContainer = Color(0xFFFFDAD8),
    secondary = Color(0xFFE2BDC0),
    onSecondary = Color(0xFF3E2426),
    secondaryContainer = Color(0xFF563A3C),
    onSecondaryContainer = Color(0xFFFFE5E6),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF003731),
    background = Color(0xFF141112),
    onBackground = Color(0xFFF3ECEC),
    surface = Color(0xFF1D1819),
    onSurface = Color(0xFFF3ECEC),
    surfaceVariant = Color(0xFF2B2223),
    onSurfaceVariant = Color(0xFFD5C2C3),
    outline = Color(0xFF4F3E40),
)

val RpBoyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RpBoyAdminTheme(
    useBengaliFont: Boolean = false,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RpBoyDarkColorScheme else RpBoyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = createAppTypography(useBengaliFont),
        shapes = RpBoyShapes,
        content = content
    )
}
