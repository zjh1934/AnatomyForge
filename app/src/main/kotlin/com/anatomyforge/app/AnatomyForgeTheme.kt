package com.anatomyforge.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 品牌配色：深蓝打底，青色做次要强调，橙色留给提示与重点。
 * 按 Android Developers 的 Material3 主题写法，整套语义色一次配齐，
 * 功能界面继续读 MaterialTheme.colorScheme，不在页面里写死色值。
 */
private val Navy = Color(0xFF0F2742)
private val Cyan = Color(0xFF0B8C84)
private val Orange = Color(0xFFB75D1F)

private val AnatomyColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E8F2),
    onPrimaryContainer = Color(0xFF0B2238),
    secondary = Cyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F1EE),
    onSecondaryContainer = Color(0xFF073B38),
    tertiary = Orange,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE4CF),
    onTertiaryContainer = Color(0xFF3D1E08),
    background = Color(0xFFF7FAFC),
    onBackground = Color(0xFF16324F),
    surface = Color(0xFFFDFCFF),
    onSurface = Color(0xFF16324F),
    surfaceVariant = Color(0xFFE7ECF1),
    onSurfaceVariant = Color(0xFF5A7186),
    outline = Color(0xFFC4CFD9),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

@Composable
fun AnatomyForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AnatomyColors, content = content)
}
