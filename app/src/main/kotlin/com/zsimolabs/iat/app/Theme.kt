package com.zsimolabs.iat.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** The colours and sizes of the tokens file, for every screen. */
val LocalTokens = staticCompositionLocalOf<Tokens> { error("no tokens") }

/**
 * Material's own controls in the colours of the tokens file. The colours of
 * the wallpaper (Material's dynamic colour) are not used, so that two phones
 * look alike. Material's red for what deletes is left as it comes: the file
 * has no name for it.
 */
@Composable
fun IatTheme(tokens: Tokens, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTokens provides tokens) {
        MaterialTheme(colorScheme = scheme(tokens, dark), content = content)
    }
}

fun scheme(tokens: Tokens, dark: Boolean): ColorScheme {
    val accent = Color(tokens.accent.of(dark))
    val onAccent = Color(tokens.onAccent.of(dark))
    val page = Color(tokens.page.of(dark))
    val text = Color(tokens.text.of(dark))
    val secondary = Color(tokens.textSecondary.of(dark))
    val border = Color(tokens.border.of(dark))
    // What stands out from the page: a menu, a dialog, a bar that has scrolled.
    val raised = Color(if (dark) tokens.raised.dark else tokens.grouped.light)
    // What is chosen: the accent, thin, over the page.
    val tinted = accent.copy(alpha = 0.15f).compositeOver(page)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = onAccent, primaryContainer = tinted, onPrimaryContainer = text,
        secondary = accent, onSecondary = onAccent, secondaryContainer = tinted, onSecondaryContainer = text,
        tertiary = accent, onTertiary = onAccent, tertiaryContainer = tinted, onTertiaryContainer = text,
        background = page, onBackground = text,
        surface = page, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = secondary,
        surfaceTint = accent,
        surfaceBright = page, surfaceDim = raised,
        surfaceContainerLowest = page, surfaceContainerLow = raised, surfaceContainer = raised,
        surfaceContainerHigh = raised, surfaceContainerHighest = raised,
        outline = border, outlineVariant = border,
    )
}
