package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.ThemeMode

private val EsportsDarkColorScheme = darkColorScheme(
    primary = NexusAccent,
    onPrimary = NexusOnAccent,
    // Every container below is a step from the owner's palette, not a hue of its own:
    // the OLED theme has one colour family and two signals, and a Material container in
    // teal or purple would be a third identity nobody chose.
    primaryContainer = NexusSurfaceRaised,
    onPrimaryContainer = NexusTextPrimary,
    secondary = NexusTextPrimary,
    onSecondary = NexusOnAccent,
    secondaryContainer = NexusSurfaceRaised,
    onSecondaryContainer = NexusTextPrimary,
    tertiary = NexusFollow,
    onTertiary = NexusOnAccent,
    tertiaryContainer = NexusSurfaceRaised,
    onTertiaryContainer = NexusTextPrimary,
    background = NexusBackground,
    onBackground = NexusTextPrimary,
    surface = NexusSurface,
    onSurface = NexusTextPrimary,
    surfaceVariant = NexusSurfaceRaised,
    onSurfaceVariant = NexusTextSecondary,
    outline = NexusHairline,
    error = NexusLive,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // One theme, the owner's. There is no light scheme and no dynamic scheme: he named a
    // dark palette, and a second palette - mine - standing in for his choice is the thing
    // this rebuild exists to remove. A light mode, if he ever wants one, is a new
    // decision with its own tokens.
    val colorScheme = EsportsDarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        // The app's own scale, not the framework defaults: every Material component
        // that reads typography has to land on the same roles as the screens.
        typography = NexusTypography,
        shapes = NexusShapes,
        content = content
    )
}

/**
 * Turns the stored preference into the boolean MaterialTheme takes. SYSTEM is
 * resolved here because only the platform knows what the device is set to now.
 */
@Composable
fun resolveDarkTheme(mode: ThemeMode): Boolean {
    // Every stored value resolves to the one theme. The parameter stays because the
    // preference is still stored and a light mode may be a future decision; today it
    // cannot put anyone on a palette the owner did not choose.
    return true
}
