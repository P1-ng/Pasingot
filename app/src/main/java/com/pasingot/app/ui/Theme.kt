package com.pasingot.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * Two temperatures run through the app: heat (primary) means work, cool (secondary) means rest
 * and water. The workout player fills the screen with whichever one you're in.
 */
private val Light = lightColorScheme(
    primary = Color(0xFFCF3812), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1D6), onPrimaryContainer = Color(0xFF5E1604),
    secondary = Color(0xFF11629E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E9F7), onSecondaryContainer = Color(0xFF073554),
    tertiary = Color(0xFF11629E), onTertiary = Color.White,
    background = Color(0xFFEEF3F6), onBackground = Color(0xFF10222F),
    surface = Color(0xFFEEF3F6), onSurface = Color(0xFF10222F),
    surfaceVariant = Color(0xFFDDE7ED), onSurfaceVariant = Color(0xFF4A5C68),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF7FAFB), surfaceContainerHighest = Color(0xFFDDE7ED),
    outline = Color(0xFF72848F), outlineVariant = Color(0xFFC6D2DA),
    error = Color(0xFFB3261E), onError = Color.White,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF7D58), onPrimary = Color(0xFF330D02),
    primaryContainer = Color(0xFF512213), onPrimaryContainer = Color(0xFFFFD9CB),
    secondary = Color(0xFF7DC3F0), onSecondary = Color(0xFF04263D),
    secondaryContainer = Color(0xFF123B57), onSecondaryContainer = Color(0xFFD2EAFA),
    tertiary = Color(0xFF7DC3F0), onTertiary = Color(0xFF04263D),
    background = Color(0xFF0B1721), onBackground = Color(0xFFE8F0F4),
    surface = Color(0xFF0B1721), onSurface = Color(0xFFE8F0F4),
    surfaceVariant = Color(0xFF213646), onSurfaceVariant = Color(0xFFA9BBC6),
    surfaceContainerLowest = Color(0xFF0B1721), surfaceContainerLow = Color(0xFF142632),
    surfaceContainer = Color(0xFF142632), surfaceContainerHigh = Color(0xFF1A2F3D), surfaceContainerHighest = Color(0xFF213646),
    outline = Color(0xFF8397A3), outlineVariant = Color(0xFF2E4555),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
)

/** Android's condensed face, for titles and numbers. Falls back to the default where it's missing. */
val Condensed = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Medium),
)

private fun title(size: Int, line: Int) =
    TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.01).em)

private val Type = Typography().let { d ->
    d.copy(
        displayLarge = title(88, 88), displayMedium = title(52, 54), displaySmall = title(38, 42),
        headlineLarge = title(32, 36), headlineMedium = title(28, 32), headlineSmall = title(24, 28),
        titleLarge = title(21, 26), titleMedium = d.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = d.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        bodyLarge = d.bodyLarge.copy(letterSpacing = 0.sp), bodyMedium = d.bodyMedium.copy(letterSpacing = 0.sp),
    )
}

@Composable
fun PasingotTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) Dark else Light
    MaterialTheme(
        colorScheme = colors,
        typography = Type,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp),
        ),
    ) {
        // Text placed straight on the background needs this; surfaces set their own.
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}
