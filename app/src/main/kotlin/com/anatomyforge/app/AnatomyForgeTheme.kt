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
 * 语义色双套，跟随系统明暗，App 内不提供外观开关。
 * 浅色：近白 #F2F7FB 作底，青 #097A71 只做主操作（白字压上去 5.21:1），
 * 深蓝 #0F2742 作内容，橙 #A8540A 作提示（4.95:1），#C8372C 专门给删除。
 * 暗色：青 #35C4B5 在 #141C26 上 7.94:1，橙 #F5A25D 在 #1E2A38 上 7.07:1。
 * 一个颜色只表达一件事；品牌原色留给暗色结构层与图形，不做浅底文字。
 */
private val LightSurface = Color(0xFFF2F7FB)
private val LightOnSurface = Color(0xFF16324F)
private val LightSurfaceVariant = Color(0xFFE7ECF1)
private val LightOnSurfaceVariant = Color(0xFF5A6B7D)
private val LightAccent = Color(0xFF097A71)
private val LightOnAccent = Color(0xFFFFFFFF)
private val LightStructure = Color(0xFF0F2742)
private val LightSignal = Color(0xFFA8540A)
private val LightDanger = Color(0xFFC8372C)

private val DarkSurface = Color(0xFF141C26)
private val DarkOnSurface = Color(0xFFF2F7FB)
private val DarkSurfaceVariant = Color(0xFF1E2A38)
private val DarkOnSurfaceVariant = Color(0xFFB9C7D4)
private val DarkAccent = Color(0xFF35C4B5)
private val DarkOnAccent = Color(0xFF0F2742)
private val DarkSignal = Color(0xFFF5A25D)
private val DarkDanger = Color(0xFFFF8A7A)

private val LightColors = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightOnSurface,
    secondary = LightStructure,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E8F2),
    onSecondaryContainer = LightOnSurface,
    tertiary = LightSignal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE4CF),
    onTertiaryContainer = Color(0xFF3D1E08),
    background = LightSurface,
    onBackground = LightOnSurface,
    surface = Color(0xFFFFFFFF),
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOnSurfaceVariant,
    outlineVariant = Color(0xFFC4CFD9),
    error = LightDanger,
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkOnSurface,
    secondary = Color(0xFF8FB6D4),
    onSecondary = DarkSurface,
    secondaryContainer = Color(0xFF24384A),
    onSecondaryContainer = DarkOnSurface,
    tertiary = DarkSignal,
    onTertiary = DarkSurface,
    tertiaryContainer = Color(0xFF3A2A18),
    onTertiaryContainer = DarkSignal,
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurfaceVariant,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOnSurfaceVariant,
    outlineVariant = Color(0xFF46586A),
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
