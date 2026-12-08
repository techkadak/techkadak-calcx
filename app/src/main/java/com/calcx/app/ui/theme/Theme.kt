package com.calcx.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Accent palettes the user can switch between. */
object Accents {
    val Indigo = Accent("Indigo", Color(0xFF635BFF), Color(0xFF8A86FF))
    val Violet = Accent("Violet", Color(0xFF8E24AA), Color(0xFFBA68C8))
    val Teal = Accent("Teal", Color(0xFF00838F), Color(0xFF26C6DA))
    val Emerald = Accent("Emerald", Color(0xFF00897B), Color(0xFF4DB6AC))
    val Sunset = Accent("Sunset", Color(0xFFF4511E), Color(0xFFFFAB91))
    val Rose = Accent("Rose", Color(0xFFD81B60), Color(0xFFF06292))
    val Solar = Accent("Solar", Color(0xFFF9A825), Color(0xFFFFE082))
    val Blue = Accent("Ocean", Color(0xFF1565C0), Color(0xFF64B5F6))

    val all = listOf(Indigo, Violet, Teal, Emerald, Sunset, Rose, Solar, Blue)
}

data class Accent(val name: String, val primary: Color, val secondary: Color)

object CalcColors {
    val DarkBg = Color(0xFF0E1116)
    val DarkSurface = Color(0xFF161B24)
    val DarkSurfaceHigh = Color(0xFF1E2530)
    val LightBg = Color(0xFFF5F6FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceHigh = Color(0xFFECEEF4)

    val LiquidGlassTop = Color(0x66FFFFFF)
    val LiquidGlassBottom = Color(0x1AFFFFFF)
    val LiquidGlassBorder = Color(0x4DFFFFFF)
}
