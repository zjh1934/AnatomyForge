package com.anatomyforge.render

/** WebView 兜底域：DICOM / 经络 / 离线页
 *  同一时刻只允许一个后端可见；鸿蒙 WebGL 降级时切图片序列模式；后台 pauseTimers() */
interface WebBackendContract {
    fun loadOfflinePage(assetPath: String)
    fun pauseTimers()
    fun resumeTimers()
}
