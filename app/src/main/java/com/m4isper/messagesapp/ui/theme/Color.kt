package com.m4isper.messagesapp.ui.theme

import androidx.compose.ui.graphics.Color
import com.m4isper.messagesapp.domain.model.AccentColor

// Фирменная палитра экосистемы «Контактов»: глубокий teal + тёплый янтарный акцент.
// На Android 12+ приоритет у системного dynamic color; эта схема — фолбэк и бренд.
val TealPrimaryLight = Color(0xFF00696B)
val TealOnPrimaryLight = Color(0xFFFFFFFF)
val TealPrimaryContainerLight = Color(0xFFA6F1E4)
val TealOnPrimaryContainerLight = Color(0xFF00201D)
val TealSecondaryLight = Color(0xFF4A6360)
val TealSecondaryContainerLight = Color(0xFFCDE8E2)
val TealOnSecondaryContainerLight = Color(0xFF0A201C)
val AmberTertiaryLight = Color(0xFF7E5700)
val AmberOnTertiaryLight = Color(0xFFFFFFFF)
val AmberTertiaryContainerLight = Color(0xFFFFDDA7)
val AmberOnTertiaryContainerLight = Color(0xFF281900)

val SurfaceLight = Color(0xFFF4FBF8)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFEEF5F2)
val SurfaceContainerLight = Color(0xFFE8EFEC)
val SurfaceContainerHighLight = Color(0xFFE2E9E6)
val SurfaceContainerHighestLight = Color(0xFFDCE4E1)
val OnSurfaceLight = Color(0xFF161D1C)
val OnSurfaceVariantLight = Color(0xFF3F4947)
val OutlineLight = Color(0xFF6F7977)
val OutlineVariantLight = Color(0xFFBFC8C5)

val ErrorLight = Color(0xFFB3261E)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFF9DEDC)
val OnErrorContainerLight = Color(0xFF410E0B)

val InverseSurfaceLight = Color(0xFF2F3130)
val InverseOnSurfaceLight = Color(0xFFF0F1EC)
val InversePrimaryLight = Color(0xFF80D5C6)
val SurfaceDimLight = Color(0xFFD9E0DD)
val SurfaceBrightLight = Color(0xFFF4FBF8)
val ScrimLight = Color(0xFF000000)

val TealPrimaryDark = Color(0xFF80D5C6)
val TealOnPrimaryDark = Color(0xFF003735)
val TealPrimaryContainerDark = Color(0xFF00504A)
val TealOnPrimaryContainerDark = Color(0xFFA6F1E4)
val TealSecondaryDark = Color(0xFFB0CCC6)
val TealSecondaryContainerDark = Color(0xFF334B48)
val TealOnSecondaryContainerDark = Color(0xFFCDE8E2)
val AmberTertiaryDark = Color(0xFFFFBE2E)
val AmberOnTertiaryDark = Color(0xFF423000)
val AmberTertiaryContainerDark = Color(0xFF5F4300)
val AmberOnTertiaryContainerDark = Color(0xFFFFDDA7)

val SurfaceDark = Color(0xFF0D1514)
val SurfaceContainerLowestDark = Color(0xFF080E0D)
val SurfaceContainerLowDark = Color(0xFF111918)
val SurfaceContainerDark = Color(0xFF151D1C)
val SurfaceContainerHighDark = Color(0xFF1F2826)
val SurfaceContainerHighestDark = Color(0xFF2A3432)
val OnSurfaceDark = Color(0xFFDCE4E1)
val OnSurfaceVariantDark = Color(0xFFBEC9C6)
val OutlineDark = Color(0xFF88938F)
val OutlineVariantDark = Color(0xFF3F4947)

val ErrorDark = Color(0xFFF2B8B5)
val OnErrorDark = Color(0xFF601410)
val ErrorContainerDark = Color(0xFF8C1D18)
val OnErrorContainerDark = Color(0xFFF9DEDC)

val InverseSurfaceDark = Color(0xFFE2E4E0)
val InverseOnSurfaceDark = Color(0xFF191C1B)
val InversePrimaryDark = Color(0xFF00696B)
val SurfaceDimDark = Color(0xFF0D1514)
val SurfaceBrightDark = Color(0xFF1E2725)
val ScrimDark = Color(0xFF000000)

// AMOLED-тёмная тема: чистый чёрный фон без teal-подсветки, контейнеры — нейтральные тёмно-серые.
val AmoledBackground = Color(0xFF000000)
val AmoledSurfaceLow = Color(0xFF0A0A0A)
val AmoledSurface = Color(0xFF111111)
val AmoledSurfaceHigh = Color(0xFF171717)
val AmoledSurfaceHighest = Color(0xFF1F1F1F)
val AmoledSurfaceBright = Color(0xFF2A2A2A)

/** Восемь акцентных ролей схемы: primary/secondary и их контейнеры. */
data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
)

private val AccentTealLight =
    AccentPalette(
        TealPrimaryLight,
        TealOnPrimaryLight,
        TealPrimaryContainerLight,
        TealOnPrimaryContainerLight,
        TealSecondaryLight,
        TealOnPrimaryLight,
        TealSecondaryContainerLight,
        TealOnSecondaryContainerLight,
    )
private val AccentTealDark =
    AccentPalette(
        TealPrimaryDark,
        TealOnPrimaryDark,
        TealPrimaryContainerDark,
        TealOnPrimaryContainerDark,
        TealSecondaryDark,
        TealOnPrimaryContainerDark,
        TealSecondaryContainerDark,
        TealOnSecondaryContainerDark,
    )
private val AccentBlueLight =
    AccentPalette(
        Color(0xFF0B57D0),
        Color(0xFFFFFFFF),
        Color(0xFFD6E3FF),
        Color(0xFF001B3E),
        Color(0xFF565E71),
        Color(0xFFFFFFFF),
        Color(0xFFDAE2F9),
        Color(0xFF131C2B),
    )
private val AccentBlueDark =
    AccentPalette(
        Color(0xFFA9C7FF),
        Color(0xFF003063),
        Color(0xFF00468B),
        Color(0xFFD6E3FF),
        Color(0xFFBEC6DC),
        Color(0xFF283141),
        Color(0xFF3E4759),
        Color(0xFFDAE2F9),
    )
private val AccentGreenLight =
    AccentPalette(
        Color(0xFF146C2E),
        Color(0xFFFFFFFF),
        Color(0xFFA6F5B4),
        Color(0xFF00210A),
        Color(0xFF506351),
        Color(0xFFFFFFFF),
        Color(0xFFD3E8D2),
        Color(0xFF0E1F11),
    )
private val AccentGreenDark =
    AccentPalette(
        Color(0xFF8BD89A),
        Color(0xFF003914),
        Color(0xFF005220),
        Color(0xFFA6F5B4),
        Color(0xFFB7CCB6),
        Color(0xFF223523),
        Color(0xFF384C39),
        Color(0xFFD3E8D2),
    )
private val AccentVioletLight =
    AccentPalette(
        Color(0xFF6750A4),
        Color(0xFFFFFFFF),
        Color(0xFFEADDFF),
        Color(0xFF21005D),
        Color(0xFF625B71),
        Color(0xFFFFFFFF),
        Color(0xFFE8DEF8),
        Color(0xFF1D192B),
    )
private val AccentVioletDark =
    AccentPalette(
        Color(0xFFD0BCFF),
        Color(0xFF381E72),
        Color(0xFF4F378B),
        Color(0xFFEADDFF),
        Color(0xFFCCC2DC),
        Color(0xFF332D41),
        Color(0xFF4A4458),
        Color(0xFFE8DEF8),
    )
private val AccentRoseLight =
    AccentPalette(
        Color(0xFF9A4053),
        Color(0xFFFFFFFF),
        Color(0xFFFFD9DE),
        Color(0xFF3F0016),
        Color(0xFF75565B),
        Color(0xFFFFFFFF),
        Color(0xFFFCDCE0),
        Color(0xFF2C1519),
    )
private val AccentRoseDark =
    AccentPalette(
        Color(0xFFFFB1BF),
        Color(0xFF5F1124),
        Color(0xFF7D293C),
        Color(0xFFFFD9DE),
        Color(0xFFE4BEC3),
        Color(0xFF432A2E),
        Color(0xFF5B3F44),
        Color(0xFFFFD9DE),
    )

/** Палитра выбранного акцента для светлой или тёмной темы. */
fun accentPalette(
    accent: AccentColor,
    dark: Boolean,
): AccentPalette =
    when (accent) {
        AccentColor.TEAL -> if (dark) AccentTealDark else AccentTealLight
        AccentColor.BLUE -> if (dark) AccentBlueDark else AccentBlueLight
        AccentColor.GREEN -> if (dark) AccentGreenDark else AccentGreenLight
        AccentColor.VIOLET -> if (dark) AccentVioletDark else AccentVioletLight
        AccentColor.ROSE -> if (dark) AccentRoseDark else AccentRoseLight
    }
