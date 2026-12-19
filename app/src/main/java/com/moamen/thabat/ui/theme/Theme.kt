package com.moamen.thabat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Palette: #330072 · #8C0DCE · #EC5F0A · #F3B33E. */
object Th {
    val Primary = Color(0xFF330072)
    val PrimaryDark = Color(0xFF240052)
    val Purple = Color(0xFF8C0DCE)
    val Orange = Color(0xFFEC5F0A)
    val Amber = Color(0xFFF3B33E)

    val Ground = Color(0xFFF7F5FA)
    val CardBg = Color.White
    val Line = Color(0xFFE3DDEB)
    val LineSoft = Color(0xFFF0ECF5)
    val Border = Color(0xFFCFC5DC)
    val Ink = Color(0xFF1A1030)
    val Muted = Color(0xFF5A5068)
    val Tint = Color(0xFFEFE6F8)
    val Pale = Color(0xFFE6D8F3)
    val LightPurple = Color(0xFFC38BE8)
    val OnPrimarySoft = Color(0xFF4B1F8F)

    val LateBg = Color(0xFFFBEFD9)
    val LateFg = Color(0xFF7A4E00)
    val QadaBg = Color(0xFFE6ECF7)
    val QadaFg = Color(0xFF2C4A7A)
    val MissBg = Color(0xFFF9E3E1)
    val MissFg = Color(0xFF8A2A20)
}

@Composable
fun ThabatTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Th.Primary,
        onPrimary = Color.White,
        primaryContainer = Th.Tint,
        onPrimaryContainer = Th.Primary,
        secondary = Th.Purple,
        tertiary = Th.Orange,
        background = Th.Ground,
        onBackground = Th.Ink,
        surface = Color.White,
        onSurface = Th.Ink,
        surfaceVariant = Th.Tint,
        onSurfaceVariant = Th.Muted,
        outline = Th.Border,
        secondaryContainer = Th.Tint,
        onSecondaryContainer = Th.Primary,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            content()
        }
    }
}
