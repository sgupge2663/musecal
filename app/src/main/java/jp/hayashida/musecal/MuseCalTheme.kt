package jp.hayashida.musecal

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF254F91),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF132F60),
    secondary = Color(0xFF445C76),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE9F6),
    onSecondaryContainer = Color(0xFF223B56),
    background = Color(0xFFFDFEFF),
    onBackground = Color(0xFF191D26),
    surface = Color(0xFFFDFEFF),
    onSurface = Color(0xFF191D26),
    surfaceVariant = Color(0xFFE4EAF4),
    onSurfaceVariant = Color(0xFF424D60),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F5FA),
    surfaceContainer = Color(0xFFEBF0F8),
    surfaceContainerHigh = Color(0xFFE4EAF4),
    outline = Color(0xFF6B7687),
    outlineVariant = Color(0xFFCAD3E1),
    error = Color(0xFF9E2328),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E2),
    onErrorContainer = Color(0xFF701C20),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFADC8FF),
    onPrimary = Color(0xFF102F5F),
    primaryContainer = Color(0xFF234778),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFBACFE9),
    onSecondary = Color(0xFF233C56),
    secondaryContainer = Color(0xFF324A65),
    onSecondaryContainer = Color(0xFFDDE9F6),
    background = Color(0xFF10141C),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF10141C),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF303A4B),
    onSurfaceVariant = Color(0xFFBEC9DA),
    surfaceContainerLowest = Color(0xFF0C1017),
    surfaceContainerLow = Color(0xFF161C26),
    surfaceContainer = Color(0xFF1C2430),
    surfaceContainerHigh = Color(0xFF283242),
    outline = Color(0xFF96A3B7),
    outlineVariant = Color(0xFF3A4659),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF601319),
    errorContainer = Color(0xFF632528),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val DefaultType = Typography()
private val AppType = DefaultType.copy(
    headlineMedium = DefaultType.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = DefaultType.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = DefaultType.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = DefaultType.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    bodyMedium = DefaultType.bodyMedium.copy(lineHeight = 22.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Immutable
internal data class WeekdayColors(val sunday: Color, val saturday: Color) {
    fun forColumn(column: Int, weekday: Color): Color = when (column) {
        0 -> sunday
        6 -> saturday
        else -> weekday
    }
}

private val LightWeekdays = WeekdayColors(Color(0xFF9E2328), Color(0xFF254F91))
private val DarkWeekdays = WeekdayColors(Color(0xFFFFB4AB), Color(0xFFADC8FF))
internal val LocalWeekdayColors = staticCompositionLocalOf { LightWeekdays }

@Composable
internal fun MuseCalTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, typography = AppType, shapes = AppShapes) {
        CompositionLocalProvider(LocalWeekdayColors provides if (dark) DarkWeekdays else LightWeekdays) {
            Surface(Modifier.fillMaxSize(), color = colors.surface, content = content)
        }
    }
}
