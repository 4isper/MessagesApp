package com.m4isper.messagesapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import com.m4isper.messagesapp.domain.model.AccentColor

private val DarkColorScheme =
    darkColorScheme(
        primary = TealPrimaryDark,
        onPrimary = TealOnPrimaryDark,
        primaryContainer = TealPrimaryContainerDark,
        onPrimaryContainer = TealOnPrimaryContainerDark,
        secondary = TealSecondaryDark,
        onSecondary = TealOnPrimaryContainerDark,
        secondaryContainer = TealSecondaryContainerDark,
        onSecondaryContainer = TealOnSecondaryContainerDark,
        tertiary = AmberTertiaryDark,
        onTertiary = AmberOnTertiaryDark,
        tertiaryContainer = AmberTertiaryContainerDark,
        onTertiaryContainer = AmberOnTertiaryContainerDark,
        error = ErrorDark,
        onError = OnErrorDark,
        errorContainer = ErrorContainerDark,
        onErrorContainer = OnErrorContainerDark,
        background = SurfaceDark,
        onBackground = OnSurfaceDark,
        surface = SurfaceDark,
        onSurface = OnSurfaceDark,
        surfaceVariant = SurfaceContainerHighestDark,
        onSurfaceVariant = OnSurfaceVariantDark,
        surfaceTint = TealPrimaryDark,
        inverseSurface = InverseSurfaceDark,
        inverseOnSurface = InverseOnSurfaceDark,
        inversePrimary = InversePrimaryDark,
        surfaceDim = SurfaceDimDark,
        surfaceBright = SurfaceBrightDark,
        surfaceContainerLowest = SurfaceContainerLowestDark,
        surfaceContainerLow = SurfaceContainerLowDark,
        surfaceContainer = SurfaceContainerDark,
        surfaceContainerHigh = SurfaceContainerHighDark,
        surfaceContainerHighest = SurfaceContainerHighestDark,
        outline = OutlineDark,
        outlineVariant = OutlineVariantDark,
        scrim = ScrimDark,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = TealPrimaryLight,
        onPrimary = TealOnPrimaryLight,
        primaryContainer = TealPrimaryContainerLight,
        onPrimaryContainer = TealOnPrimaryContainerLight,
        secondary = TealSecondaryLight,
        onSecondary = TealOnPrimaryContainerLight,
        secondaryContainer = TealSecondaryContainerLight,
        onSecondaryContainer = TealOnSecondaryContainerLight,
        tertiary = AmberTertiaryLight,
        onTertiary = AmberOnTertiaryLight,
        tertiaryContainer = AmberTertiaryContainerLight,
        onTertiaryContainer = AmberOnTertiaryContainerLight,
        error = ErrorLight,
        onError = OnErrorLight,
        errorContainer = ErrorContainerLight,
        onErrorContainer = OnErrorContainerLight,
        background = SurfaceLight,
        onBackground = OnSurfaceLight,
        surface = SurfaceLight,
        onSurface = OnSurfaceLight,
        surfaceVariant = SurfaceContainerHighestLight,
        onSurfaceVariant = OnSurfaceVariantLight,
        surfaceTint = TealPrimaryLight,
        inverseSurface = InverseSurfaceLight,
        inverseOnSurface = InverseOnSurfaceLight,
        inversePrimary = InversePrimaryLight,
        surfaceDim = SurfaceDimLight,
        surfaceBright = SurfaceBrightLight,
        surfaceContainerLowest = SurfaceContainerLowestLight,
        surfaceContainerLow = SurfaceContainerLowLight,
        surfaceContainer = SurfaceContainerLight,
        surfaceContainerHigh = SurfaceContainerHighLight,
        surfaceContainerHighest = SurfaceContainerHighestLight,
        outline = OutlineLight,
        outlineVariant = OutlineVariantLight,
        scrim = ScrimLight,
    )

/** Заменяет фоны тёмной схемы на чистый чёрный: экономит батарею на AMOLED и убирает подсветку. */
private fun ColorScheme.amoledBlack(): ColorScheme =
    copy(
        background = AmoledBackground,
        surface = AmoledBackground,
        surfaceDim = AmoledBackground,
        surfaceContainerLowest = AmoledBackground,
        surfaceContainerLow = AmoledSurfaceLow,
        surfaceContainer = AmoledSurface,
        surfaceContainerHigh = AmoledSurfaceHigh,
        surfaceContainerHighest = AmoledSurfaceHighest,
        surfaceBright = AmoledSurfaceBright,
    )

/** Перекрашивает акцентные роли брендовой схемы под выбранную палитру. */
private fun ColorScheme.withAccent(
    accent: AccentColor,
    dark: Boolean,
): ColorScheme {
    if (accent == AccentColor.TEAL) return this
    val palette = accentPalette(accent, dark)
    return copy(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryContainer,
        onPrimaryContainer = palette.onPrimaryContainer,
        secondary = palette.secondary,
        onSecondary = palette.onSecondary,
        secondaryContainer = palette.secondaryContainer,
        onSecondaryContainer = palette.onSecondaryContainer,
        surfaceTint = palette.primary,
    )
}

@Composable
fun MessagesAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    amoledBlack: Boolean = false,
    accentColor: AccentColor = AccentColor.TEAL,
    content: @Composable () -> Unit,
) {
    val baseScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
    val accentScheme = if (dynamicColor) baseScheme else baseScheme.withAccent(accentColor, darkTheme)
    val colorScheme = if (darkTheme && amoledBlack) accentScheme.amoledBlack() else accentScheme

    CompositionLocalProvider(LocalSpacing provides Spacing()) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = AppShapes,
            typography = Typography,
            content = content,
        )
    }
}
