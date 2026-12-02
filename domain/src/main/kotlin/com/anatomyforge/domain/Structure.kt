package com.anatomyforge.domain

/** 主键统一 FMA ID；中文名以《人体解剖学名词（第二版）》为准自录 */
data class Structure(
    val fma: String,
    val zhCn: String,
    val en: String,
    val system: String,
    val parentFma: String? = null,
    val meshRef: String? = null,
)
