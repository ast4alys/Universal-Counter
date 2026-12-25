package com.ast4alys.universalcounter.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CounterPalette(
    val background: Color,
    val surface: Color,
    val track: Color,
    val bodyText: Color,
    val supportingText: Color,
    val action: Color,
    val onAction: Color,
    val hero: Color,
    val onHero: Color,
    val destructive: Color,
    val onDestructive: Color,
    val chartMutedBar: Color,
)

private val DarkCounterPalette = CounterPalette(
    background = DarkBackground,
    surface = DarkSurface,
    track = DarkTrack,
    bodyText = DarkBodyText,
    supportingText = DarkSupportingText,
    action = DarkAction,
    onAction = DarkOnAction,
    hero = HeroForest,
    onHero = HeroOnForest,
    destructive = DarkDestructive,
    onDestructive = DarkOnDestructive,
    chartMutedBar = DarkSupportingText,
)

private val LightCounterPalette = CounterPalette(
    background = LightBackground,
    surface = LightSurface,
    track = LightTrack,
    bodyText = LightBodyText,
    supportingText = LightSupportingText,
    action = LightAction,
    onAction = LightOnAction,
    hero = HeroForest,
    onHero = HeroOnForest,
    destructive = LightDestructive,
    onDestructive = LightOnDestructive,
    chartMutedBar = LightSupportingText,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAction,
    onPrimary = DarkOnAction,
    secondary = DarkTrack,
    onSecondary = DarkBodyText,
    background = DarkBackground,
    onBackground = DarkBodyText,
    surface = DarkSurface,
    onSurface = DarkBodyText,
    surfaceVariant = DarkTrack,
    onSurfaceVariant = DarkSupportingText,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkTrack,
    error = DarkDestructive,
    onError = DarkOnDestructive,
)

private val LightColorScheme = lightColorScheme(
    primary = LightAction,
    onPrimary = LightOnAction,
    secondary = LightTrack,
    onSecondary = LightBodyText,
    background = LightBackground,
    onBackground = LightBodyText,
    surface = LightSurface,
    onSurface = LightBodyText,
    surfaceVariant = LightTrack,
    onSurfaceVariant = LightSupportingText,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightTrack,
    error = LightDestructive,
    onError = LightOnDestructive,
)

val LocalCounterPalette = staticCompositionLocalOf { LightCounterPalette }

object CounterTheme {
    val palette: CounterPalette
        @Composable get() = LocalCounterPalette.current
}

/** Applies the reference palette independently of device wallpaper dynamic colors. */
@Composable
fun UniversalCounterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkCounterPalette else LightCounterPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalCounterPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
