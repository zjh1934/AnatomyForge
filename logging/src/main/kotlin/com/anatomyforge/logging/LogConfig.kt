package com.anatomyforge.logging

import android.os.Build

/** 日志与上传的全部可调参数集中在这里，改一处即可。 */
data class LogConfig(
    val localDirName: String = "logs",
    val singleFileMaxBytes: Long = 1_000_000,
    val totalMaxBytes: Long = 5_000_000,
    val githubOwner: String = "zjh1934",
    val githubRepo: String = "AnatomyForge",
    val githubBranch: String = "main",
    /** 端上日志进 logs/app/，云端构建记录进 logs/build/，翻目录时一眼分清。 */
    val remoteLogsPath: String = "logs/app",
    /** Android 周期任务稳定节奏为 15 分钟一轮，省电且日志不丢。 */
    val uploadIntervalMinutes: Long = 15,
) {
    companion object {
        fun deviceLabel(): String =
            "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}"
    }
}
