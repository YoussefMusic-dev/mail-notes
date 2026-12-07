package com.registry.mail.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.registry.mail.R

val Navy = Color(0xFF0B1F3A)
val NavyMid = Color(0xFF14315A)
val NavySoft = Color(0xFF1D3F6F)
val Gold = Color(0xFFC9A227)
val GoldSoft = Color(0xFFE8D18A)
val Bg = Color(0xFFF5F6F8)
val CardWhite = Color(0xFFFFFFFF)
val TextDark = Color(0xFF12203A)
val TextMuted = Color(0xFF6B7A90)
val LineColor = Color(0xFFE2E6EC)
val Danger = Color(0xFFB3261E)
val Ok = Color(0xFF1E7B4F)

val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold)
)

private fun typo(): Typography {
    val base = Typography()
    fun s(t: TextStyle, size: Int, weight: FontWeight, line: Int = size + 8) =
        t.copy(fontFamily = Cairo, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)
    return Typography(
        displayLarge = s(base.displayLarge, 40, FontWeight.Bold),
        displayMedium = s(base.displayMedium, 34, FontWeight.Bold),
        displaySmall = s(base.displaySmall, 28, FontWeight.Bold),
        headlineLarge = s(base.headlineLarge, 26, FontWeight.Bold),
        headlineMedium = s(base.headlineMedium, 23, FontWeight.Bold),
        headlineSmall = s(base.headlineSmall, 20, FontWeight.SemiBold),
        titleLarge = s(base.titleLarge, 19, FontWeight.SemiBold),
        titleMedium = s(base.titleMedium, 17, FontWeight.SemiBold),
        titleSmall = s(base.titleSmall, 15, FontWeight.SemiBold),
        bodyLarge = s(base.bodyLarge, 16, FontWeight.Normal, 26),
        bodyMedium = s(base.bodyMedium, 14, FontWeight.Normal, 23),
        bodySmall = s(base.bodySmall, 12, FontWeight.Normal, 20),
        labelLarge = s(base.labelLarge, 14, FontWeight.SemiBold),
        labelMedium = s(base.labelMedium, 12, FontWeight.SemiBold),
        labelSmall = s(base.labelSmall, 11, FontWeight.Normal)
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AppTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = Gold,
            onPrimary = Navy,
            secondary = GoldSoft,
            onSecondary = Navy,
            background = Color(0xFF0A1729),
            onBackground = Color(0xFFE9EDF3),
            surface = Color(0xFF122238),
            onSurface = Color(0xFFE9EDF3),
            surfaceVariant = Color(0xFF1A2C46),
            onSurfaceVariant = Color(0xFFC3CCD8),
            outline = Color(0xFF3A4C68)
        )
    } else {
        lightColorScheme(
            primary = Navy,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE7ECF4),
            onPrimaryContainer = Navy,
            secondary = Gold,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFBF1D6),
            onSecondaryContainer = Color(0xFF5A4708),
            background = Bg,
            onBackground = TextDark,
            surface = CardWhite,
            onSurface = TextDark,
            surfaceVariant = Color(0xFFEEF1F5),
            onSurfaceVariant = TextMuted,
            outline = LineColor,
            error = Danger
        )
    }
    MaterialTheme(colorScheme = scheme, typography = typo(), shapes = shapes, content = content)
}
