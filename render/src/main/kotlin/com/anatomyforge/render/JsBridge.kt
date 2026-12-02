package com.anatomyforge.render

/** 白名单消息桥；禁用 addJavascriptInterface 裸暴露
 *  DICOM 切片同步、经络取穴、AI Function Calling 共用本协议 */
object JsBridge {
    const val CHANNEL = "__bridge"
    val ALLOWED_TYPES = setOf("slice", "tap", "ready", "fps", "focus", "quiz")
    fun encode(type: String, payload: String): String = "{\"type\":\"$type\",\"payload\":$payload}"
}
