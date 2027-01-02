package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

private val NepaliVaultLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonSoft,
    onPrimaryContainer = CrimsonDeep,
    secondary = CrimsonBright,
    onSecondary = PureWhite,
    secondaryContainer = CrimsonMist,
    onSecondaryContainer = CrimsonDeep,
    tertiary = StatusValid,
    onTertiary = PureWhite,
    tertiaryContainer = StatusValidBg,
    onTertiaryContainer = StatusValid,
    background = PearlBackground,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = ColorSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = GlassBorderSubtle,
    error = StatusExpired,
    onError = PureWhite,
    errorContainer = StatusExpiredBg,
    onErrorContainer = CrimsonDeep
)

private val ColorSurfaceVariant get() = androidx.compose.ui.graphics.Color(0xFFF6EFEF)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NepaliFamilyDocsTheme(
    isNepali: Boolean = false,
    content: @Composable () -> Unit
) {
    val typography = remember(isNepali) { buildAppTypography(isNepali) }
    MaterialTheme(
        colorScheme = NepaliVaultLightColorScheme,
        typography = typography,
        shapes = AppShapes,
        content = content
    )
}
