package com.fujisu.manager.ui.theme

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PRIMARY,
    secondary = PRIMARY_DARK,
    tertiary = SECONDARY_DARK
)

private val LightColorScheme = lightColorScheme(
    primary = PRIMARY,
    secondary = PRIMARY_LIGHT,
    tertiary = SECONDARY_LIGHT
)

// Concept A named themes
const val THEME_SYSTEM = "system"
const val THEME_FUJI_DAWN = "fuji_dawn"
const val THEME_CRIMSON_SUN = "crimson_sun"
const val THEME_MATCHA_FOREST = "matcha_forest"
const val THEME_AMOLED = "amoled"

val themeEntries = listOf(
    THEME_SYSTEM to com.fujisu.manager.R.string.system_default,
    THEME_FUJI_DAWN to com.fujisu.manager.R.string.theme_fuji_dawn,
    THEME_CRIMSON_SUN to com.fujisu.manager.R.string.theme_crimson_sun,
    THEME_MATCHA_FOREST to com.fujisu.manager.R.string.theme_matcha_forest,
    THEME_AMOLED to com.fujisu.manager.R.string.theme_amoled,
)

// Per-theme hero gradient for the status card — Concept A
data class FujiHeroColors(val start: Color, val mid: Color, val end: Color)

private val FujiDawnHero = FujiHeroColors(Color(0xFF2E4268), Color(0xFF3D5A80), Color(0xFFD64550))
private val CrimsonHero = FujiHeroColors(Color(0xFF7A1F1F), Color(0xFFB3261E), Color(0xFFE8715A))
private val MatchaHero = FujiHeroColors(Color(0xFF2E4A34), Color(0xFF4A6B47), Color(0xFF9CAF88))
private val AmoledHero = FujiHeroColors(Color(0xFF1B2A4A), Color(0xFF263A66), Color(0xFFC2434E))

val LocalFujiHeroColors = staticCompositionLocalOf { FujiDawnHero }

internal fun heroColorsFor(appTheme: String): FujiHeroColors = when (appTheme) {
    THEME_CRIMSON_SUN -> CrimsonHero
    THEME_MATCHA_FOREST -> MatchaHero
    THEME_AMOLED -> AmoledHero
    else -> FujiDawnHero
}

private val FujiDawnLightScheme = lightColorScheme(
    primary = FujiDawnPrimary,
    onPrimary = FujiDawnOnPrimary,
    primaryContainer = FujiDawnPrimaryContainer,
    onPrimaryContainer = FujiDawnOnPrimaryContainer,
    secondary = FujiDawnSecondary,
    onSecondary = FujiDawnOnSecondary,
    secondaryContainer = FujiDawnSecondaryContainer,
    onSecondaryContainer = FujiDawnOnSecondaryContainer,
    tertiary = FujiDawnTertiary,
    onTertiary = FujiDawnOnTertiary,
    background = FujiDawnBackground,
    onBackground = FujiDawnOnBackground,
    surface = FujiDawnSurface,
    onSurface = FujiDawnOnSurface,
    surfaceVariant = FujiDawnSurfaceVariant,
    onSurfaceVariant = FujiDawnOnSurfaceVariant,
    outline = FujiDawnOutline,
    error = FujiDawnError,
)

private val FujiDawnDarkScheme = darkColorScheme(
    primary = FujiDawnPrimaryDark,
    onPrimary = FujiDawnOnPrimaryDark,
    primaryContainer = FujiDawnPrimaryContainerDark,
    onPrimaryContainer = FujiDawnOnPrimaryContainerDark,
    secondary = FujiDawnSecondaryDark,
    onSecondary = FujiDawnOnSecondaryDark,
    secondaryContainer = FujiDawnSecondaryContainerDark,
    onSecondaryContainer = FujiDawnOnSecondaryContainerDark,
    tertiary = FujiDawnTertiaryDark,
    onTertiary = FujiDawnOnTertiaryDark,
    background = FujiDawnBackgroundDark,
    onBackground = FujiDawnOnBackgroundDark,
    surface = FujiDawnSurfaceDark,
    onSurface = FujiDawnOnSurfaceDark,
    surfaceVariant = FujiDawnSurfaceVariantDark,
    onSurfaceVariant = FujiDawnOnSurfaceVariantDark,
    outline = FujiDawnOutlineDark,
    error = FujiDawnErrorDark,
)

private val CrimsonSunLightScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = CrimsonOnPrimary,
    primaryContainer = CrimsonPrimaryContainer,
    onPrimaryContainer = CrimsonOnPrimaryContainer,
    secondary = CrimsonSecondary,
    onSecondary = CrimsonOnSecondary,
    secondaryContainer = CrimsonSecondaryContainer,
    onSecondaryContainer = CrimsonOnSecondaryContainer,
    tertiary = CrimsonTertiary,
    background = CrimsonBackground,
    onBackground = CrimsonOnBackground,
    surface = CrimsonSurface,
    onSurface = CrimsonOnSurface,
    surfaceVariant = CrimsonSurfaceVariant,
    onSurfaceVariant = CrimsonOnSurfaceVariant,
    outline = CrimsonOutline,
    error = CrimsonError,
)

private val CrimsonSunDarkScheme = darkColorScheme(
    primary = CrimsonPrimaryDark,
    onPrimary = CrimsonOnPrimaryDark,
    primaryContainer = CrimsonPrimaryContainerDark,
    onPrimaryContainer = CrimsonOnPrimaryContainerDark,
    secondary = CrimsonSecondaryDark,
    onSecondary = CrimsonOnSecondaryDark,
    secondaryContainer = CrimsonSecondaryContainerDark,
    onSecondaryContainer = CrimsonOnSecondaryContainerDark,
    tertiary = CrimsonTertiaryDark,
    background = CrimsonBackgroundDark,
    onBackground = CrimsonOnBackgroundDark,
    surface = CrimsonSurfaceDark,
    onSurface = CrimsonOnSurfaceDark,
    surfaceVariant = CrimsonSurfaceVariantDark,
    onSurfaceVariant = CrimsonOnSurfaceVariantDark,
    outline = CrimsonOutlineDark,
    error = CrimsonErrorDark,
)

private val MatchaForestLightScheme = lightColorScheme(
    primary = MatchaPrimary,
    onPrimary = MatchaOnPrimary,
    primaryContainer = MatchaPrimaryContainer,
    onPrimaryContainer = MatchaOnPrimaryContainer,
    secondary = MatchaSecondary,
    onSecondary = MatchaOnSecondary,
    secondaryContainer = MatchaSecondaryContainer,
    onSecondaryContainer = MatchaOnSecondaryContainer,
    tertiary = MatchaTertiary,
    background = MatchaBackground,
    onBackground = MatchaOnBackground,
    surface = MatchaSurface,
    onSurface = MatchaOnSurface,
    surfaceVariant = MatchaSurfaceVariant,
    onSurfaceVariant = MatchaOnSurfaceVariant,
    outline = MatchaOutline,
    error = MatchaError,
)

private val MatchaForestDarkScheme = darkColorScheme(
    primary = MatchaPrimaryDark,
    onPrimary = MatchaOnPrimaryDark,
    primaryContainer = MatchaPrimaryContainerDark,
    onPrimaryContainer = MatchaOnPrimaryContainerDark,
    secondary = MatchaSecondaryDark,
    onSecondary = MatchaOnSecondaryDark,
    secondaryContainer = MatchaSecondaryContainerDark,
    onSecondaryContainer = MatchaOnSecondaryContainerDark,
    tertiary = MatchaTertiaryDark,
    background = MatchaBackgroundDark,
    onBackground = MatchaOnBackgroundDark,
    surface = MatchaSurfaceDark,
    onSurface = MatchaOnSurfaceDark,
    surfaceVariant = MatchaSurfaceVariantDark,
    onSurfaceVariant = MatchaOnSurfaceVariantDark,
    outline = MatchaOutlineDark,
    error = MatchaErrorDark,
)

private fun ColorScheme.toAmoled(): ColorScheme {
    val black = AMOLED_BLACK
    val surfaceBlend = DARK_GREY.blend(AMOLED_BLACK, 0.85f)
    return copy(
        background = black,
        surface = black,
        surfaceVariant = surfaceBlend,
        surfaceContainer = surfaceBlend,
        surfaceContainerLow = surfaceBlend,
        surfaceContainerLowest = black,
        surfaceContainerHigh = surfaceBlend,
        surfaceContainerHighest = surfaceBlend,
    )
}

fun Color.blend(other: Color, ratio: Float): Color {
    val inverse = 1f - ratio
    return Color(
        red = red * inverse + other.red * ratio,
        green = green * inverse + other.green * ratio,
        blue = blue * inverse + other.blue * ratio,
        alpha = alpha
    )
}

@Composable
fun FujiSUTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    amoledMode: Boolean = false,
    appTheme: String = THEME_SYSTEM,
    content: @Composable () -> Unit
) {
    val colorScheme = when (appTheme) {
        THEME_FUJI_DAWN -> if (darkTheme) FujiDawnDarkScheme else FujiDawnLightScheme
        THEME_CRIMSON_SUN -> if (darkTheme) CrimsonSunDarkScheme else CrimsonSunLightScheme
        THEME_MATCHA_FOREST -> if (darkTheme) MatchaForestDarkScheme else MatchaForestLightScheme
        // Pure AMOLED is inherently dark — always build on the dark scheme so
        // text stays light even when the system is in light mode.
        THEME_AMOLED -> FujiDawnDarkScheme.toAmoled()
        else -> when {
            amoledMode && darkTheme && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                dynamicDarkColorScheme(context).toAmoled()
            }
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            amoledMode && darkTheme -> DarkColorScheme.toAmoled()
            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
    }

    SystemBarStyle(
        darkMode = darkTheme
    )

    CompositionLocalProvider(LocalFujiHeroColors provides heroColorsFor(appTheme)) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

@Composable
private fun SystemBarStyle(
    darkMode: Boolean,
    statusBarScrim: Color = Color.Transparent,
    navigationBarScrim: Color = Color.Transparent,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity

    SideEffect {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                statusBarScrim.toArgb(),
                statusBarScrim.toArgb(),
            ) { darkMode },
            navigationBarStyle = when {
                darkMode -> SystemBarStyle.dark(
                    navigationBarScrim.toArgb()
                )

                else -> SystemBarStyle.light(
                    navigationBarScrim.toArgb(),
                    navigationBarScrim.toArgb(),
                )
            }
        )
    }
}