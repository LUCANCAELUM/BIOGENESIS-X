package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val BgForestNight = Color(0xFF07110C)
val PanelDark = Color(0xFF0E1F16)
val LineBorder = Color(0xFF1D3A2A)
val TextPrimary = Color(0xFFF4FAF6)
val TextMuted = Color(0xFF8FB09D)
val EmeraldAccent = Color(0xFF2EE59D)
val EmeraldOnAction = Color(0xFF04150D)
val AmberWarning = Color(0xFFF0B429)
val CoralDanger = Color(0xFFFF6B6B)
val InferredBlue = Color(0xFF7AA7FF)
val TwinCanvasBg = Color(0xFF050D09)
val TwinSkyBg = Color(0xFF0A1A12)
val TwinStemGreen = Color(0xFF4AA36A)

val LoraFontFamily = FontFamily(
    Font(R.font.lora, FontWeight.Normal)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

private val BiogenesisColorScheme = darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = EmeraldOnAction,
    primaryContainer = PanelDark,
    onPrimaryContainer = TextPrimary,
    secondary = InferredBlue,
    onSecondary = EmeraldOnAction,
    tertiary = AmberWarning,
    onTertiary = EmeraldOnAction,
    background = BgForestNight,
    onBackground = TextPrimary,
    surface = PanelDark,
    onSurface = TextPrimary,
    surfaceVariant = BgForestNight,
    onSurfaceVariant = TextMuted,
    outline = LineBorder,
    error = CoralDanger,
    onError = EmeraldOnAction
)

val BiogenesisTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = LoraFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = LoraFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

fun scoreColor(score: Int): Color = when {
    score > 66 -> EmeraldAccent
    score > 40 -> AmberWarning
    else -> CoralDanger
}

@Composable
fun BiogenesisXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BiogenesisColorScheme,
        typography = BiogenesisTypography,
        content = content
    )
}
