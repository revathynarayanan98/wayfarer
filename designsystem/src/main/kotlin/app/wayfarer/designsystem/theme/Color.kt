package app.wayfarer.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Raw palette. Screens use the semantic roles in WayfarerTheme, never these directly. */
internal object Palette {
    val Ink = Color(0xFF14161F)
    val Slate = Color(0xFF5B6075)
    val Mist = Color(0xFFF4F5FA)
    val Paper = Color(0xFFFFFFFF)
    val Night = Color(0xFF0E1017)
    val NightCard = Color(0xFF1A1D29)
    val Emerald = Color(0xFF12B886)
    val EmeraldDark = Color(0xFF38D9A9)
    val Coral = Color(0xFFFF6B6B)
    val Amber = Color(0xFFFCC419)
    val Indigo = Color(0xFF5C7CFA)
    val Teal = Color(0xFF0C8599)
}

/** Ten distinct, colour blind friendly hues for chart segments and category chips. */
object ChartColors {
    val series = listOf(
        Color(0xFF5C7CFA), Color(0xFF20C997), Color(0xFFFF922B), Color(0xFFCC5DE8), Color(0xFF339AF0),
        Color(0xFFF06595), Color(0xFF94D82D), Color(0xFFFCC419), Color(0xFF12B886), Color(0xFF868E96),
    )
}
