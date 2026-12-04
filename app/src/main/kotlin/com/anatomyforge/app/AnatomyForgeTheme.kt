package com.anatomyforge.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 纸书色板，双套语义色跟随系统明暗，App 内不提供外观开关。
 *
 * 浅色：米白 #F7F4EC 作纸、#FFFDF8 作卡片，石青钴蓝 #0E4C92 同时承担
 * 正文与全部主操作（暖白上 7.74:1、纯白上 8.51:1，双底过 AAA）；
 * #5A616B 写次要文字（5.69:1），赭橙 #CE7518 只点选中环、进度与图标角标，
 * #9E2B23 给删除，#1F5E3D 给「正常」这类状态。
 * 暗色：#12151C 作纸、#1B202A 作卡片，#4F93E8 作主操作（6.06:1），
 * 暖白 #F7F4EC 作正文，#F5A94E 作提示，#FF9C90 给删除，#57C48C 给状态。
 *
 * 色相锁在钴蓝 212° 与赭橙 28° 两段：蓝晒印刷与解剖图谱铜版墨的调子，
 * 屏幕靛紫、刷手衣蓝绿都不在这两段里。一个颜色只表达一件事。
 */
private val LightSurface = Color(0xFFF7F4EC)
private val LightOnSurface = Color(0xFF0E4C92)
private val LightSurfaceVariant = Color(0xFFEDE8DC)
private val LightOnSurfaceVariant = Color(0xFF5A616B)
private val LightAccent = Color(0xFF0E4C92)
private val LightOnAccent = Color(0xFFFFFFFF)
private val LightStructure = Color(0xFF1F5FA8)
private val LightSignal = Color(0xFFCE7518)
private val LightDanger = Color(0xFF9E2B23)

private val DarkSurface = Color(0xFF12151C)
private val DarkOnSurface = Color(0xFFF7F4EC)
private val DarkSurfaceVariant = Color(0xFF1B202A)
private val DarkOnSurfaceVariant = Color(0xFF98A3B3)
private val DarkAccent = Color(0xFF4F93E8)
private val DarkOnAccent = Color(0xFF08101C)
private val DarkSignal = Color(0xFFF5A94E)
private val DarkDanger = Color(0xFFFF9C90)

private val LightColors = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightOnSurface,
    secondary = LightStructure,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4ECF7),
    onSecondaryContainer = LightOnSurface,
    tertiary = LightSignal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7E6D2),
    onTertiaryContainer = Color(0xFF3D2408),
    background = LightSurface,
    onBackground = LightOnSurface,
    surface = Color(0xFFFFFDF8),
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOnSurfaceVariant,
    outlineVariant = Color(0xFFD6D0C4),
    error = LightDanger,
    onError = Color.White,
    errorContainer = Color(0xFFF6E0DC),
    onErrorContainer = Color(0xFF3B1210),
)

private val DarkColors = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkOnSurface,
    secondary = Color(0xFF8FB6E8),
    onSecondary = DarkSurface,
    secondaryContainer = Color(0xFF243A56),
    onSecondaryContainer = DarkOnSurface,
    tertiary = DarkSignal,
    onTertiary = DarkSurface,
    tertiaryContainer = Color(0xFF3A2A16),
    onTertiaryContainer = DarkSignal,
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurfaceVariant,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOnSurfaceVariant,
    outlineVariant = Color(0xFF3A4557),
    error = DarkDanger,
    onError = DarkSurface,
    errorContainer = Color(0xFF4A2320),
    onErrorContainer = DarkDanger,
)

/** Apple 字阶翻成 sp：34/28/22/20/17/13/12/11，字重只用 400/600/700。 */
private val AnatomyTypography = Typography(
    displayLarge = TextStyle(fontSize = DesignTokens.LargeTitle, lineHeight = 41.sp, fontWeight = FontWeight.Bold),
    displayMedium = TextStyle(fontSize = DesignTokens.Title1, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = DesignTokens.Title1, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = DesignTokens.Title2, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = DesignTokens.Title3, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = DesignTokens.Title2, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = DesignTokens.Title3, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = DesignTokens.Headline, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = DesignTokens.Body, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = DesignTokens.Body, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = DesignTokens.Headline, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = DesignTokens.Footnote, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = DesignTokens.Caption1, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

private val AnatomyShapes = Shapes(
    small = RoundedCornerShape(DesignTokens.RadiusSmall),
    medium = RoundedCornerShape(DesignTokens.RadiusMedium),
    large = RoundedCornerShape(DesignTokens.RadiusLarge),
)

@Composable
fun AnatomyForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AnatomyTypography,
        shapes = AnatomyShapes,
        content = content,
    )
}
