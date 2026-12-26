package xyz.zenyomi.desktop.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class DesktopAppTheme(val displayName: String) {
    DEFAULT("Default"),
    MIDNIGHT_DUSK("Midnight Dusk"),
    GREEN_APPLE("Green Apple"),
    LAVENDER("Lavender"),
    NORD("Nord"),
    TIDAL_WAVE("Tidal Wave"),
    MONOCHROME("Monochrome"),
}

internal fun resolveDesktopColorScheme(
    theme: DesktopAppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
): ColorScheme {
    val base = when (theme) {
        DesktopAppTheme.DEFAULT -> if (isDark) DefaultDark else DefaultLight
        DesktopAppTheme.MIDNIGHT_DUSK -> if (isDark) MidnightDuskDark else MidnightDuskLight
        DesktopAppTheme.GREEN_APPLE -> if (isDark) GreenAppleDark else GreenAppleLight
        DesktopAppTheme.LAVENDER -> if (isDark) LavenderDark else LavenderLight
        DesktopAppTheme.NORD -> if (isDark) NordDark else NordLight
        DesktopAppTheme.TIDAL_WAVE -> if (isDark) TidalWaveDark else TidalWaveLight
        DesktopAppTheme.MONOCHROME -> if (isDark) MonochromeDark else MonochromeLight
    }
    if (!isDark || !isAmoled) return base

    val surfaceContainer = Color(0xFF0C0C0C)
    val surfaceContainerHigh = Color(0xFF131313)
    val surfaceContainerHighest = Color(0xFF1B1B1B)
    return base.copy(
        background = Color.Black,
        onBackground = Color.White,
        surface = Color.Black,
        onSurface = Color.White,
        surfaceVariant = surfaceContainer,
        surfaceContainerLowest = surfaceContainer,
        surfaceContainerLow = surfaceContainer,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

@Composable
fun ZenYomiDesktopTheme(
    theme: DesktopAppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = resolveDesktopColorScheme(theme, isDark, isAmoled),
        content = content,
    )
}

private val DefaultDark = darkColorScheme(
    primary = Color(0xFFB0C6FF),
    onPrimary = Color(0xFF002D6E),
    primaryContainer = Color(0xFF00429B),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFB0C6FF),
    onSecondary = Color(0xFF002D6E),
    secondaryContainer = Color(0xFF00429B),
    onSecondaryContainer = Color(0xFFD9E2FF),
    tertiary = Color(0xFF7ADC77),
    onTertiary = Color(0xFF003909),
    background = Color(0xFF1B1B1F),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF1B1B1F),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF211F26),
    onSurfaceVariant = Color(0xFFC5C6D0),
    surfaceContainerLowest = Color(0xFF1A181D),
    surfaceContainerLow = Color(0xFF1E1C22),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF292730),
    surfaceContainerHighest = Color(0xFF302E38),
)

private val DefaultLight = lightColorScheme(
    primary = Color(0xFF0058CA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001945),
    secondary = Color(0xFF0058CA),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E2FF),
    onSecondaryContainer = Color(0xFF001945),
    tertiary = Color(0xFF006E1B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFEFBFF),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFFEFBFF),
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFF3EDF7),
    onSurfaceVariant = Color(0xFF44464F),
    surfaceContainer = Color(0xFFF3EDF7),
)

private val MidnightDuskDark = darkColorScheme(
    primary = Color(0xFFF02475),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBD1C5C),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFF02475),
    onSecondary = Color(0xFF16151D),
    secondaryContainer = Color(0xFF66183C),
    onSecondaryContainer = Color(0xFFF02475),
    tertiary = Color(0xFF55971C),
    onTertiary = Color(0xFF16151D),
    background = Color(0xFF16151D),
    onBackground = Color(0xFFE5E1E5),
    surface = Color(0xFF16151D),
    onSurface = Color(0xFFE5E1E5),
    surfaceVariant = Color(0xFF281624),
    onSurfaceVariant = Color(0xFFD6C1C4),
    surfaceContainerLowest = Color(0xFF221320),
    surfaceContainerLow = Color(0xFF251522),
    surfaceContainer = Color(0xFF281624),
    surfaceContainerHigh = Color(0xFF2D1C2A),
    surfaceContainerHighest = Color(0xFF2F1F2C),
)

private val MidnightDuskLight = lightColorScheme(
    primary = Color(0xFFBB0054),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E1),
    onPrimaryContainer = Color(0xFF3F0017),
    secondary = Color(0xFFBB0054),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFBAD4),
    onSecondaryContainer = Color(0xFFD1377C),
    tertiary = Color(0xFF006638),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFBFF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF9E6F1),
    surfaceContainer = Color(0xFFF9E6F1),
)

private val GreenAppleDark = darkColorScheme(
    primary = Color(0xFF7ADB8F),
    onPrimary = Color(0xFF003917),
    primaryContainer = Color(0xFF005224),
    onPrimaryContainer = Color(0xFF96F8A9),
    secondary = Color(0xFF7ADB8F),
    onSecondary = Color(0xFF003917),
    secondaryContainer = Color(0xFF005224),
    onSecondaryContainer = Color(0xFF96F8A9),
    tertiary = Color(0xFFFFB3AC),
    onTertiary = Color(0xFF680008),
    background = Color(0xFF0F1510),
    onBackground = Color(0xFFDEE4DC),
    surface = Color(0xFF0F1510),
    onSurface = Color(0xFFDEE4DC),
    surfaceVariant = Color(0xFF1B211C),
    surfaceContainer = Color(0xFF1B211C),
    surfaceContainerHigh = Color(0xFF252B26),
)

private val GreenAppleLight = lightColorScheme(
    primary = Color(0xFF188140),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF96F8A9),
    onPrimaryContainer = Color(0xFF00210A),
    secondary = Color(0xFF188140),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2F5CC),
    onSecondaryContainer = Color(0xFF00210A),
    tertiary = Color(0xFFD33131),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6FBF3),
    surface = Color(0xFFF6FBF3),
    surfaceContainer = Color(0xFFEAEFE8),
)

private val LavenderDark = darkColorScheme(
    primary = Color(0xFFA177FF),
    onPrimary = Color(0xFF22005D),
    primaryContainer = Color(0xFF5333A6),
    onPrimaryContainer = Color(0xFFE8DDFF),
    secondary = Color(0xFFA177FF),
    onSecondary = Color(0xFF22005D),
    secondaryContainer = Color(0xFF422782),
    onSecondaryContainer = Color(0xFFE8DDFF),
    tertiary = Color(0xFF81D5A7),
    onTertiary = Color(0xFF003820),
    background = Color(0xFF14121B),
    onBackground = Color(0xFFE6E1ED),
    surface = Color(0xFF14121B),
    onSurface = Color(0xFFE6E1ED),
    surfaceVariant = Color(0xFF1F1C2A),
    surfaceContainer = Color(0xFF1F1C2A),
)

private val LavenderLight = lightColorScheme(
    primary = Color(0xFF6B3FD8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8DDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFF6B3FD8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DDFF),
    onSecondaryContainer = Color(0xFF22005D),
    background = Color(0xFFFCF8FF),
    surface = Color(0xFFFCF8FF),
    surfaceContainer = Color(0xFFF1ECF9),
)

private val NordDark = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF2E3440),
    primaryContainer = Color(0xFF4C566A),
    onPrimaryContainer = Color(0xFFECEFF4),
    secondary = Color(0xFF81A1C1),
    onSecondary = Color(0xFF2E3440),
    secondaryContainer = Color(0xFF434C5E),
    onSecondaryContainer = Color(0xFFECEFF4),
    tertiary = Color(0xFFA3BE8C),
    onTertiary = Color(0xFF2E3440),
    background = Color(0xFF2E3440),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF2E3440),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF3B4252),
    surfaceContainer = Color(0xFF3B4252),
    surfaceContainerHigh = Color(0xFF434C5E),
)

private val NordLight = lightColorScheme(
    primary = Color(0xFF5E81AC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8DEE9),
    onPrimaryContainer = Color(0xFF2E3440),
    secondary = Color(0xFF5E81AC),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8DEE9),
    onSecondaryContainer = Color(0xFF2E3440),
    background = Color(0xFFECEFF4),
    onBackground = Color(0xFF2E3440),
    surface = Color(0xFFECEFF4),
    onSurface = Color(0xFF2E3440),
    surfaceContainer = Color(0xFFE5E9F0),
)

private val TidalWaveDark = darkColorScheme(
    primary = Color(0xFF5ED4FC),
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF004D62),
    onPrimaryContainer = Color(0xFFB8EAFF),
    secondary = Color(0xFF5ED4FC),
    onSecondary = Color(0xFF003544),
    secondaryContainer = Color(0xFF004D62),
    onSecondaryContainer = Color(0xFFB8EAFF),
    tertiary = Color(0xFF92F7BC),
    onTertiary = Color(0xFF003822),
    background = Color(0xFF001C3B),
    onBackground = Color(0xFFD5E3FF),
    surface = Color(0xFF001C3B),
    onSurface = Color(0xFFD5E3FF),
    surfaceVariant = Color(0xFF082B4B),
    surfaceContainer = Color(0xFF082B4B),
)

private val TidalWaveLight = lightColorScheme(
    primary = Color(0xFF006780),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8EAFF),
    onPrimaryContainer = Color(0xFF001F29),
    secondary = Color(0xFF006780),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB8EAFF),
    onSecondaryContainer = Color(0xFF001F29),
    background = Color(0xFFFDFBFF),
    surface = Color(0xFFFDFBFF),
    surfaceContainer = Color(0xFFEDF4FA),
)

private val MonochromeDark = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF424242),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD0D0D0),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF333333),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFA8A8A8),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF121212),
    onBackground = Color(0xFFEEEEEE),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFEEEEEE),
    surfaceVariant = Color(0xFF1E1E1E),
    surfaceContainer = Color(0xFF1E1E1E),
)

private val MonochromeLight = lightColorScheme(
    primary = Color(0xFF1F1F1F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E0E0),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF3A3A3A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5E5E5),
    onSecondaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceContainer = Color(0xFFF4F4F4),
)
