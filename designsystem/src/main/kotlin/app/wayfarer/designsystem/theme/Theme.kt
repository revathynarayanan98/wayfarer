package app.wayfarer.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Spacing scale so every screen lines up on the same 4dp grid. */
@Immutable
data class Spacing(val xs: Dp = 4.dp, val sm: Dp = 8.dp, val md: Dp = 16.dp, val lg: Dp = 24.dp, val xl: Dp = 32.dp)

/** Colours Material 3 has no role for: money in, money out, warnings. */
@Immutable
data class StatusColors(val positive: Color, val negative: Color, val warning: Color, val track: Color)

val LocalSpacing = staticCompositionLocalOf { Spacing() }
val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(Palette.Emerald, Palette.Coral, Palette.Amber, Color(0x1F14161F))
}

private val LightColors = lightColorScheme(
    primary = Palette.Teal, onPrimary = Palette.Paper,
    secondary = Palette.Emerald, background = Palette.Mist, onBackground = Palette.Ink,
    surface = Palette.Paper, onSurface = Palette.Ink, onSurfaceVariant = Palette.Slate,
    surfaceVariant = Color(0xFFE9EBF3), error = Palette.Coral,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF66D9E8), onPrimary = Palette.Night,
    secondary = Palette.EmeraldDark, background = Palette.Night, onBackground = Color(0xFFE9EBF3),
    surface = Palette.NightCard, onSurface = Color(0xFFE9EBF3), onSurfaceVariant = Color(0xFFA5A9BC),
    surfaceVariant = Color(0xFF252938), error = Color(0xFFFF8787),
)

private val WayfarerTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.4.sp),
)

private val WayfarerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun WayfarerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val status = if (darkTheme) {
        StatusColors(Palette.EmeraldDark, Color(0xFFFF8787), Palette.Amber, Color(0x26FFFFFF))
    } else {
        StatusColors(Palette.Emerald, Palette.Coral, Color(0xFFE8A400), Color(0x1F14161F))
    }
    CompositionLocalProvider(LocalSpacing provides Spacing(), LocalStatusColors provides status) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = WayfarerTypography,
            shapes = WayfarerShapes,
            content = content,
        )
    }
}

object WayfarerTheme {
    val spacing: Spacing @Composable get() = LocalSpacing.current
    val status: StatusColors @Composable get() = LocalStatusColors.current
}
