package com.example.toastytraveltools.view.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.ColorBlindMode

private val LightColorScheme = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Sage,
    onPrimaryContainer = Forest,
    inversePrimary = ForestLight,
    secondary = Clay,
    onSecondary = Color.White,
    secondaryContainer = Sand,
    onSecondaryContainer = Clay,
    tertiary = DeepForest,
    onTertiary = Color.White,
    tertiaryContainer = Sage,
    onTertiaryContainer = DeepForest,
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Sage,
    onSurfaceVariant = Moss,
    surfaceTint = Forest,
    inverseSurface = Ink,
    inverseOnSurface = Cream,
    error = Brick,
    onError = Color.White,
    errorContainer = BrickContainer,
    onErrorContainer = Brick,
    outline = Hairline,
    outlineVariant = Sage,
    surfaceBright = Paper,
    surfaceDim = Sage,
    surfaceContainerLowest = Paper,
    surfaceContainerLow = Paper,
    surfaceContainer = Paper,
    surfaceContainerHigh = Paper,
    surfaceContainerHighest = Paper,
)

private val DarkColorScheme = darkColorScheme(
    primary = ForestLight,
    onPrimary = ForestOn,
    primaryContainer = Forest,
    onPrimaryContainer = Sage,
    inversePrimary = Forest,
    secondary = ClayLight,
    onSecondary = ClayOn,
    secondaryContainer = SandDark,
    onSecondaryContainer = Sand,
    tertiary = DeepForestLight,
    onTertiary = ForestOn,
    tertiaryContainer = SageDark,
    onTertiaryContainer = DeepForestLight,
    background = NightBackground,
    onBackground = NightInk,
    surface = NightBackground,
    onSurface = NightInk,
    surfaceVariant = SageDark,
    onSurfaceVariant = NightMoss,
    surfaceTint = ForestLight,
    inverseSurface = NightInk,
    inverseOnSurface = NightBackground,
    error = BrickLight,
    onError = BrickOn,
    errorContainer = BrickContainerDark,
    onErrorContainer = BrickOnContainerDark,
    outline = NightHairline,
    outlineVariant = SageDark,
    surfaceBright = NightContainerHighest,
    surfaceDim = NightBackground,
    surfaceContainerLowest = NightContainerLowest,
    surfaceContainerLow = NightContainerLow,
    surfaceContainer = NightContainer,
    surfaceContainerHigh = NightContainerHigh,
    surfaceContainerHighest = NightContainerHighest,
)

// Red-green safe: blue replaces the forest-green primary/tertiary, orange replaces the brick error,
// and slate replaces the clay secondary (clay and orange look alike without red-green vision).
private val LightRedGreenColorScheme = LightColorScheme.copy(
    primary = CbBlue,
    primaryContainer = CbBlueContainer,
    onPrimaryContainer = CbBlue,
    inversePrimary = CbBlueLight,
    tertiary = CbNavy,
    tertiaryContainer = CbBlueContainer,
    onTertiaryContainer = CbNavy,
    surfaceTint = CbBlue,
    secondary = CbSlate,
    secondaryContainer = CbSlateContainer,
    onSecondaryContainer = CbSlate,
    error = CbOrange,
    errorContainer = CbOrangeContainer,
    onErrorContainer = CbOrangeDeep,
)

private val DarkRedGreenColorScheme = DarkColorScheme.copy(
    primary = CbBlueLight,
    onPrimary = CbBlueOn,
    primaryContainer = CbBlue,
    onPrimaryContainer = CbBlueContainer,
    inversePrimary = CbBlue,
    tertiary = CbNavyLight,
    onTertiary = CbBlueOn,
    tertiaryContainer = CbNavyContainerDark,
    onTertiaryContainer = CbNavyLight,
    surfaceTint = CbBlueLight,
    secondary = CbSlateLight,
    onSecondary = CbSlateOn,
    secondaryContainer = CbSlateContainerDark,
    onSecondaryContainer = CbSlateOnContainerDark,
    error = CbOrangeLight,
    onError = CbOrangeOn,
    errorContainer = CbOrangeDeep,
    onErrorContainer = CbOrangeOnContainerDark,
)

// Blue-yellow safe: slate replaces the clay/sand secondary so it can't be mistaken for the red error.
private val LightBlueYellowColorScheme = LightColorScheme.copy(
    secondary = CbSlate,
    secondaryContainer = CbSlateContainer,
    onSecondaryContainer = CbSlate,
)

private val DarkBlueYellowColorScheme = DarkColorScheme.copy(
    secondary = CbSlateLight,
    onSecondary = CbSlateOn,
    secondaryContainer = CbSlateContainerDark,
    onSecondaryContainer = CbSlateOnContainerDark,
)

/** The colour scheme for light/dark [darkTheme] and the given colour-blind [mode]. */
fun toastyColorScheme(darkTheme: Boolean, mode: ColorBlindMode): ColorScheme = when (mode) {
    ColorBlindMode.Off -> if (darkTheme) DarkColorScheme else LightColorScheme
    ColorBlindMode.RedGreen -> if (darkTheme) DarkRedGreenColorScheme else LightRedGreenColorScheme
    ColorBlindMode.BlueYellow -> if (darkTheme) DarkBlueYellowColorScheme else LightBlueYellowColorScheme
}

/**
 * The app theme: Toasty colours, Lato type and shapes, adjusted by the user's [accessibility]
 * settings (colour-blind palette, font scale, and the button/component sizes in [LocalToastySizes]).
 */
@Composable
fun ToastyTravelToolsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accessibility: AccessibilitySettings = AccessibilitySettings(),
    // Dynamic color stays off: the app uses the palette from the Figma design.
    content: @Composable () -> Unit
) {
    val typography = remember(accessibility.fontScale) { Typography.scaled(accessibility.fontScale) }
    val sizes = remember(accessibility.buttonScale, accessibility.componentScale) {
        ToastySizes(button = accessibility.buttonScale, component = accessibility.componentScale)
    }
    MaterialTheme(
        colorScheme = toastyColorScheme(darkTheme, accessibility.colorBlindMode),
        typography = typography,
        shapes = Shapes,
    ) {
        CompositionLocalProvider(
            LocalToastySizes provides sizes,
            // never shrink touch targets below the 48dp Material minimum
            LocalMinimumInteractiveComponentSize provides 48.dp * maxOf(1f, accessibility.componentScale),
            content = content
        )
    }
}
