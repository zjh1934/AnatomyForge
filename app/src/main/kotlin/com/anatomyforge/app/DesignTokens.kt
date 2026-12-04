package com.anatomyforge.app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 层见设计令牌。数值取自 apple-design-skill 的 HIG 落地参数：
 * 8pt 栅格、48dp 默认触控 / 28dp 硬下限、字号阶梯 34→11sp、圆角只留 10/14/16/50。
 * Android-only 工程取八原则与五项基础（无障碍、颜色、字阶、布局、文案），
 * 平台组件仍用 NavigationBar / ModalBottomSheet，只换度量与 token。
 */
object DesignTokens {
    // 8pt 栅格
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 24.dp
    val Space6 = 32.dp

    // 连续曲率的四档圆角
    val RadiusSmall = 10.dp
    val RadiusMedium = 14.dp
    val RadiusLarge = 16.dp
    val RadiusPill = 50.dp

    // 触控与行高
    val TouchMin = 48.dp
    val TouchFloor = 28.dp
    val RowMin = 56.dp

    // 字号阶梯，sp 随系统 fontScale 放大
    val LargeTitle = 34.sp
    val Title1 = 28.sp
    val Title2 = 22.sp
    val Title3 = 20.sp
    val Headline = 17.sp
    val Body = 17.sp
    val Footnote = 13.sp
    val Caption1 = 12.sp
    val Caption2 = 11.sp
}
