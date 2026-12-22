package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = OceanPrimaryLight,
    onPrimary = OnOceanPrimaryLight,
    primaryContainer = OceanPrimaryContainerLight,
    onPrimaryContainer = OnOceanPrimaryContainerLight,
    secondary = CoralSecondaryLight,
    onSecondary = OnCoralSecondaryLight,
    secondaryContainer = CoralSecondaryContainerLight,
    onSecondaryContainer = OnCoralSecondaryContainerLight,
    tertiary = LagoonTertiaryLight,
    onTertiary = OnLagoonTertiaryLight,
    tertiaryContainer = LagoonTertiaryContainerLight,
    onTertiaryContainer = OnLagoonTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorRed
)

private val DarkColorScheme = darkColorScheme(
    primary = OceanPrimaryDark,
    onPrimary = OnOceanPrimaryDark,
    primaryContainer = OceanPrimaryContainerDark,
    onPrimaryContainer = OnOceanPrimaryContainerDark,
    secondary = CoralSecondaryDark,
    onSecondary = OnCoralSecondaryDark,
    secondaryContainer = CoralSecondaryContainerDark,
    onSecondaryContainer = OnCoralSecondaryContainerDark,
    tertiary = LagoonTertiaryDark,
    onTertiary = OnLagoonTertiaryDark,
    tertiaryContainer = LagoonTertiaryContainerDark,
    onTertiaryContainer = OnLagoonTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorRedDark
)

val TripMateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TripMateTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDarkStatusBarIcons: Boolean? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val lightIcons = forceDarkStatusBarIcons ?: !useDarkTheme
            controller.isAppearanceLightStatusBars = lightIcons
            controller.isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = TripMateShapes,
        content = content
    )
}
