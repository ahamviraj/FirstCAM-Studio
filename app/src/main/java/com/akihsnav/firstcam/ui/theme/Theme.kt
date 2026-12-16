package com.akihsnav.firstcam.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = FirstCamColors.Light,
    onPrimary = FirstCamColors.Ink,
    background = FirstCamColors.Ink,
    onBackground = FirstCamColors.Paper,
    surface = FirstCamColors.Graphite,
    onSurface = FirstCamColors.Paper,
    outline = FirstCamColors.Mist,
    error = FirstCamColors.Rec
)

@Composable
fun FirstCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = FirstCamTypography,
        content = content
    )
}
