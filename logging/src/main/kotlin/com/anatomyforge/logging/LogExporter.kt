package com.anatomyforge.logging

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 把本机 24 小时窗口内的日志合成一份纯文本 .log，供手动上传与零令牌导出共用。 */
class LogExporter(context: Context) {

    private val app = context.applicationContext
    private val dir: File = FileLogTree.localDir(app.filesDir)

    fun files(): List<File> = dir.listFiles()
        ?.filter { it.isFile && it.name.endsWith(".log") }
        ?.sortedBy { it.name }
        .orEmpty()

    fun fullLog(): String = buildString {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
        append("# 层见 · 诊断日志导出\n")
        append("# 时间：").append(fmt.format(Date())).append(" +08:00\n")
        append("# 设备：").append(VaultConfig.deviceLabel()).append("\n")
        append("# 版本：").append(AppLog.versionTag).append("\n")
        append("# 来源：用户主动上传 / 用户主动导出\n\n")
        files().forEach { file ->
            append(file.readText(Charsets.UTF_8))
            if (!endsWith("\n")) append('\n')
        }
    }
}
