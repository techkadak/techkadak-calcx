package com.calcx.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** App theme that adapts to the selected accent + dark/light mode. */
@Composable
fun CalcXTheme(
    darkTheme: Boolean = true,
    accent: Accent = Accents.Indigo,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent.primary,
            secondary = accent.secondary,
            tertiary = accent.secondary,
            background = CalcColors.DarkBg,
            surface = CalcColors.DarkSurface,
            surfaceVariant = CalcColors.DarkSurfaceHigh,
            onPrimary = androidx.compose.ui.graphics.Color.White,
            onBackground = androidx.compose.ui.graphics.Color.White,
            onSurface = androidx.compose.ui.graphics.Color.White,
            onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB9C0CF)
        )
    } else {
        lightColorScheme(
            primary = accent.primary,
            secondary = accent.secondary,
            tertiary = accent.secondary,
            background = CalcColors.LightBg,
            surface = CalcColors.LightSurface,
            surfaceVariant = CalcColors.LightSurfaceHigh,
            onPrimary = androidx.compose.ui.graphics.Color.White,
            onBackground = androidx.compose.ui.graphics.Color(0xFF181B21),
            onSurface = androidx.compose.ui.graphics.Color(0xFF181B21),
            onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF5A6070)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        content = content
    )
}
