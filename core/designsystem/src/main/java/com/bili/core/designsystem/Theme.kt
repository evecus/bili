package com.bili.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** PiliNara 风格：中性 Material You 表面色 + B 站粉强调色。 */
private val BiliPink = Color(0xFFFB7299)
private val BiliPinkDark = Color(0xFFFF85A8)

private val LightColors =
    lightColorScheme(
        primary = BiliPink,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCE6),
        onPrimaryContainer = Color(0xFF5C0F28),
        secondary = Color(0xFF61666D),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE3E5E7),
        onSecondaryContainer = Color(0xFF1D1F23),
        tertiary = Color(0xFF00AEEC),
        onTertiary = Color.White,
        surface = Color.White,
        surfaceVariant = Color(0xFFF1F2F3),
        onSurface = Color(0xFF18191C),
        onSurfaceVariant = Color(0xFF61666D),
        surfaceContainer = Color(0xFFF6F7F8),
        surfaceContainerLow = Color(0xFFFAFAFB),
        surfaceContainerLowest = Color.White,
        surfaceContainerHigh = Color(0xFFEBEDEF),
        outline = Color(0xFFC9CCD0),
        outlineVariant = Color(0xFFE3E5E7),
        background = Color(0xFFF6F7F8),
        error = Color(0xFFE94858),
        onError = Color.White,
    )

private val DarkColors =
    darkColorScheme(
        primary = BiliPinkDark,
        onPrimary = Color(0xFF3D0719),
        primaryContainer = Color(0xFF5C0F28),
        onPrimaryContainer = Color(0xFFFFDCE6),
        secondary = Color(0xFFA2A7AE),
        onSecondary = Color(0xFF18191C),
        secondaryContainer = Color(0xFF2F3136),
        onSecondaryContainer = Color(0xFFD5D8DC),
        tertiary = Color(0xFF5CCBF5),
        onTertiary = Color(0xFF003548),
        surface = Color(0xFF17181B),
        surfaceVariant = Color(0xFF23252A),
        onSurface = Color(0xFFE3E5E7),
        onSurfaceVariant = Color(0xFFA2A7AE),
        surfaceContainer = Color(0xFF1C1D21),
        surfaceContainerLow = Color(0xFF1A1B1F),
        surfaceContainerLowest = Color(0xFF121316),
        surfaceContainerHigh = Color(0xFF25272C),
        outline = Color(0xFF494C52),
        outlineVariant = Color(0xFF313338),
        background = Color(0xFF121316),
        error = Color(0xFFFF7A85),
        onError = Color(0xFF3D0719),
    )

private val BiliTypography =
    Typography(
        titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
    )

@Composable
fun BiliTheme(
    darkMode: Int = 0,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (darkMode) {
            1 -> false
            2 -> true
            else -> isSystemInDarkTheme()
        }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = BiliTypography,
        content = content,
    )
}
